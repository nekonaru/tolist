package com.tolist.app.domain

/**
 * What a home screen widget may show while the app is locked behind a PIN.
 * Everything task derived is masked, so a widget never leaks a title or a
 * count on the home screen.
 */
object WidgetMask {
    fun body(pinSet: Boolean, content: String, lockedText: String): String =
        if (pinSet) lockedText else content

    fun count(pinSet: Boolean, value: Int): Int = if (pinSet) 0 else value

    fun counts(pinSet: Boolean, values: List<Int>): List<Int> =
        if (pinSet) values.map { 0 } else values
}
