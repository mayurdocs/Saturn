package com.music.saturn.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val ABOUT = "about"
    const val UPDATES = "updates"
    const val REPLAY = "replay"
    const val HISTORY = "history"
    const val CATEGORY = "category/{title}/{query}/{colorIndex}"
    const val USER_PLAYLIST = "user_playlist/{id}"
    const val COLLECTION = "collection/{type}/{id}"

    val mainRoutes: Set<String> = setOf(HOME, LIBRARY, SETTINGS, SEARCH)

    fun collection(type: String, id: String): String =
        if (type == "playlist" && id.startsWith("uplay:")) userPlaylist(id)
        else "collection/$type/$id"

    fun userPlaylist(id: String): String = "user_playlist/${android.net.Uri.encode(id)}"

    fun category(title: String, query: String, colorIndex: Int): String =
        "category/${android.net.Uri.encode(title)}/${android.net.Uri.encode(query)}/$colorIndex"
}

/** Tab switching keeps each tab's back stack and scroll state; re-tapping a tab stays single-top. */
fun NavHostController.navigateToMainTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
