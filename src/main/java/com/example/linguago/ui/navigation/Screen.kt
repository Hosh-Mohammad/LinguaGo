package com.example.linguago.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Home : Screen("home", "Home", Icons.Filled.Home)
    data object Learn : Screen("learn", "Learn", Icons.Filled.School)
    data object Translate : Screen("translate", "Translate", Icons.Filled.Translate)
    data object Profile : Screen("profile", "Profile", Icons.Filled.Person)
}

val bottomNavItems = listOf(Screen.Home, Screen.Learn, Screen.Translate, Screen.Profile)

const val LESSON_ROUTE = "lesson/{lessonId}"
fun lessonRoute(id: String) = "lesson/$id"
