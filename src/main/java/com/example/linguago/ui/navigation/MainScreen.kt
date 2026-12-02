package com.example.linguago.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.ui.home.HomeScreen
import com.example.linguago.ui.learn.LearnScreen
import com.example.linguago.ui.learn.LessonDetailScreen
import com.example.linguago.ui.profile.ProfileScreen
import com.example.linguago.ui.translate.TranslateScreen

@Composable
fun MainScreen() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val container = rememberContainer()

    // Which tab of the Learn screen is open (0 Lessons, 1 Words, 2 Cards, 3 Quiz).
    var learnTab by rememberSaveable { mutableStateOf(0) }

    // Text-to-speech problems (e.g. missing voice) are shown as a snackbar.
    LaunchedEffect(Unit) {
        container.tts.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showBottomBar = bottomNavItems.any { screen ->
        destination?.hierarchy?.any { it.route == screen.route } == true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { screen ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = { navigateToTab(screen.route) },
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    onOpenTranslator = { navigateToTab(Screen.Translate.route) },
                    onOpenQuiz = {
                        learnTab = 3
                        navigateToTab(Screen.Learn.route)
                    },
                    onOpenLesson = { id -> navController.navigate(lessonRoute(id)) }
                )
            }
            composable(Screen.Learn.route) {
                LearnScreen(
                    selectedTab = learnTab,
                    onTabChange = { learnTab = it },
                    onOpenLesson = { id -> navController.navigate(lessonRoute(id)) }
                )
            }
            composable(Screen.Translate.route) { TranslateScreen() }
            composable(Screen.Profile.route) { ProfileScreen() }
            composable(
                route = LESSON_ROUTE,
                arguments = listOf(navArgument("lessonId") { type = NavType.StringType })
            ) { entry ->
                LessonDetailScreen(
                    lessonId = entry.arguments?.getString("lessonId").orEmpty(),
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
