package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.MovieDetail
import com.example.data.model.MovieSummary
import com.example.data.model.WatchlistMovie
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WatchlistRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeWatchlist(userId: String): Flow<List<WatchlistMovie>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch; refusing watchlist listener." }
        val path = "users/$uid/watchlist"
        emitAll(
            db.collection("users").document(uid).collection("watchlist")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistMovie::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addToWatchlist(userId: String, movie: MovieSummary): Result<Unit> {
        val docId = movie.id.toString()
        var docPath = "users/$userId/watchlist/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(movie.id > 0) { "Movie ID must be positive." }
            val safeTitle = movie.title.trim().take(300).ifEmpty { "Untitled" }
            val docRef = db.collection("users").document(uid)
                .collection("watchlist").document(docId)
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("movieId", movie.id.toLong())
                put("title", safeTitle)
                put("overview", movie.overview.take(4000))
                movie.posterUrl?.takeIf { it.isNotBlank() }?.let { put("posterUrl", it.take(500)) }
                movie.backdropUrl?.takeIf { it.isNotBlank() }?.let { put("backdropUrl", it.take(500)) }
                movie.releaseDate?.takeIf { it.isNotBlank() }?.let { put("releaseDate", it.take(40)) }
                put("voteAverage", movie.voteAverage.coerceIn(0.0, 10.0))
                put("voteCount", movie.voteCount.coerceAtLeast(0).toLong())
                put("genreNames", movie.genreNames.take(10))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addDetailToWatchlist(userId: String, movie: MovieDetail): Result<Unit> {
        val summary = MovieSummary(
            id = movie.id,
            title = movie.title,
            overview = movie.overview,
            posterUrl = movie.posterUrl,
            backdropUrl = movie.backdropUrl,
            releaseDate = movie.releaseDate,
            voteAverage = movie.voteAverage,
            voteCount = movie.voteCount,
            genreNames = movie.genres.map { it.name }
        )
        return addToWatchlist(userId, summary)
    }

    suspend fun removeFromWatchlist(userId: String, movieId: Int): Result<Unit> {
        val docId = movieId.toString()
        var docPath = "users/$userId/watchlist/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(movieId > 0) { "Movie ID must be positive." }
            val docRef = db.collection("users").document(uid)
                .collection("watchlist").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
