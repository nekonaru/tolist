package com.tolist.app.ui

/** Maps the stored dark mode onto the system setting. */
fun isDarkTheme(darkMode: String, systemDark: Boolean): Boolean = when (darkMode) {
    "LIGHT" -> false
    "DARK" -> true
    else -> systemDark
}
