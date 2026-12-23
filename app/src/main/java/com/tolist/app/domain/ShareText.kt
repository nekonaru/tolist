package com.tolist.app.domain

/**
 * Turns a payload shared into tolist into the quick add draft. A share often
 * carries "Title\nURL" or just a link: the first non-blank line becomes the
 * draft, and when the payload holds a URL that line does not, the URL is kept
 * too, because it is the part the user cannot retype.
 */
object ShareText {
    const val MAX_DRAFT_LENGTH = 500

    private val URL_PATTERN = Regex("""https?://\S+""")

    /** The first http or https link in [text], or null. */
    fun firstUrl(text: String): String? = URL_PATTERN.find(text)?.value

    fun extract(text: String?): String {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val firstLine = trimmed.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val url = firstUrl(trimmed)
        val draft = when {
            firstLine.isEmpty() -> url.orEmpty()
            url != null && !firstLine.contains(url) -> "$firstLine $url"
            else -> firstLine
        }
        return draft.take(MAX_DRAFT_LENGTH).trim()
    }
}
