package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.repository.WatchlistRepository
import com.example.ui.WatchlistViewModel
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaTextMuted
import com.example.ui.theme.CinePulseTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object MoviesVerseRoutes {
    const val HOME = "home"
    const val WATCHLIST = "watchlist"
    const val MOVIE_DETAIL = "movie_detail/{movieId}"

    fun movieDetail(movieId: Int): String = "movie_detail/$movieId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CinePulseTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedMoviesVerseApp(currentUser = user)
        }
    }
}

@Composable
fun AuthenticatedMoviesVerseApp(
    currentUser: FirebaseUser
) {
    val uid = currentUser.uid
    val watchlistViewModel: WatchlistViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                WatchlistViewModel(
                    repository = WatchlistRepository(db),
                    currentUserId = uid
                )
            }
        }
    )

    val savedMovieIds by watchlistViewModel.savedMovieIds.collectAsStateWithLifecycle()
    val statusMessage by watchlistViewModel.statusMessage.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == MoviesVerseRoutes.HOME || currentRoute == MoviesVerseRoutes.WATCHLIST

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            watchlistViewModel.clearStatusMessage()
        }
    }

    Scaffold(
        containerColor = CinemaBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = CinemaSurface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    val isDiscover = currentRoute == MoviesVerseRoutes.HOME
                    NavigationBarItem(
                        selected = isDiscover,
                        onClick = {
                            navController.navigate(MoviesVerseRoutes.HOME) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isDiscover) Icons.Rounded.Explore else Icons.Outlined.Explore,
                                contentDescription = stringResource(R.string.nav_discover)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_discover)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                            indicatorColor = CinemaCrimson.copy(alpha = 0.25f),
                            unselectedIconColor = CinemaTextMuted,
                            unselectedTextColor = CinemaTextMuted
                        ),
                        modifier = Modifier.testTag("nav_discover_tab")
                    )

                    val isWatchlist = currentRoute == MoviesVerseRoutes.WATCHLIST
                    NavigationBarItem(
                        selected = isWatchlist,
                        onClick = {
                            navController.navigate(MoviesVerseRoutes.WATCHLIST) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (savedMovieIds.isNotEmpty()) {
                                        Badge(containerColor = CinemaCrimson, contentColor = Color.White) {
                                            Text(savedMovieIds.size.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isWatchlist) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = stringResource(R.string.nav_watchlist)
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.nav_watchlist)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                            indicatorColor = CinemaCrimson.copy(alpha = 0.25f),
                            unselectedIconColor = CinemaTextMuted,
                            unselectedTextColor = CinemaTextMuted
                        ),
                        modifier = Modifier.testTag("nav_watchlist_tab")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = MoviesVerseRoutes.HOME
            ) {
                composable(route = MoviesVerseRoutes.HOME) {
                    HomeScreen(
                        savedMovieIds = savedMovieIds,
                        onToggleSave = watchlistViewModel::toggleWatchlist,
                        onMovieClick = { movieId ->
                            navController.navigate(MoviesVerseRoutes.movieDetail(movieId))
                        }
                    )
                }

                composable(route = MoviesVerseRoutes.WATCHLIST) {
                    WatchlistScreen(
                        currentUser = currentUser,
                        watchlistViewModel = watchlistViewModel,
                        onMovieClick = { movieId ->
                            navController.navigate(MoviesVerseRoutes.movieDetail(movieId))
                        },
                        onSignOut = {
                            signOutUser(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        }
                    )
                }

                composable(
                    route = MoviesVerseRoutes.MOVIE_DETAIL,
                    arguments = listOf(
                        navArgument("movieId") { type = NavType.IntType }
                    )
                ) { backStack ->
                    val movieId = backStack.arguments?.getInt("movieId") ?: return@composable
                    MovieDetailScreen(
                        movieId = movieId,
                        savedMovieIds = savedMovieIds,
                        onToggleSaveDetail = watchlistViewModel::toggleWatchlistDetail,
                        onToggleSaveSummary = watchlistViewModel::toggleWatchlist,
                        onBack = { navController.popBackStack() },
                        onMovieClick = { nextMovieId ->
                            navController.navigate(MoviesVerseRoutes.movieDetail(nextMovieId))
                        }
                    )
                }
            }
        }
    }
}
