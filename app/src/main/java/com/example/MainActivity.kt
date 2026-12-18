package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.theme.CinePulseTheme

object CinePulseRoutes {
    const val HOME = "home"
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
                CinePulseApp()
            }
        }
    }
}

@Composable
fun CinePulseApp() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = CinePulseRoutes.HOME
    ) {
        composable(route = CinePulseRoutes.HOME) {
            HomeScreen(
                onMovieClick = { movieId ->
                    navController.navigate(CinePulseRoutes.movieDetail(movieId))
                }
            )
        }

        composable(
            route = CinePulseRoutes.MOVIE_DETAIL,
            arguments = listOf(
                navArgument("movieId") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val movieId = backStackEntry.arguments?.getInt("movieId") ?: return@composable
            MovieDetailScreen(
                movieId = movieId,
                onBack = { navController.popBackStack() },
                onMovieClick = { nextMovieId ->
                    navController.navigate(CinePulseRoutes.movieDetail(nextMovieId))
                }
            )
        }
    }
}
