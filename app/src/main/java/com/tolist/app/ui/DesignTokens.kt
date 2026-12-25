package com.tolist.app.ui

import androidx.compose.ui.unit.dp

/**
 * The shared scale for the Today screen: spacing on a 4 dp grid, the corner
 * radii the list and header use, and the motion durations already defined by
 * [Motion]. Screens use these instead of one-off numbers so the rhythm stays
 * the same from the hero down to a task row.
 */
object AppSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
}

object AppRadii {
    val row = 24.dp
    val card = 24.dp
    val sheet = 32.dp
    val pill = 20.dp
}

object AppDurations {
    const val fast = Motion.Fast
    const val standard = Motion.Medium
    const val slow = Motion.Slow
}
