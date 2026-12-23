package com.tolist.app

import com.tolist.app.domain.ShareText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a text share becomes as the quick add draft. */
class ShareTextTest {
    @Test
    fun blankShareHasNoDraft() {
        assertEquals("", ShareText.extract(null))
        assertEquals("", ShareText.extract(""))
        assertEquals("", ShareText.extract("   \n\t "))
    }

    @Test
    fun plainTextIsKeptWhole() {
        assertEquals("Buy milk", ShareText.extract("Buy milk"))
        assertEquals("Buy milk", ShareText.extract("  Buy milk  "))
    }

    @Test
    fun aSharedLinkIsKept() {
        assertEquals("https://example.com/article", ShareText.extract("https://example.com/article"))
    }

    @Test
    fun titleAndLinkKeepBoth() {
        assertEquals(
            "Great read https://example.com/post",
            ShareText.extract("Great read\nhttps://example.com/post"),
        )
    }

    @Test
    fun aLinkAlreadyInTheLineIsNotRepeated() {
        assertEquals(
            "see https://example.com/x now",
            ShareText.extract("see https://example.com/x now"),
        )
    }

    @Test
    fun multilineShareUsesTheFirstLine() {
        assertEquals("First line", ShareText.extract("First line\nsecond line\nthird"))
        assertEquals("Second", ShareText.extract("\n\nSecond\nthird"))
    }

    @Test
    fun longShareIsCapped() {
        val draft = ShareText.extract("a".repeat(ShareText.MAX_DRAFT_LENGTH + 100))
        assertEquals(ShareText.MAX_DRAFT_LENGTH, draft.length)
    }

    @Test
    fun firstUrlFindsHttpAndHttps() {
        assertEquals("https://a.example/x", ShareText.firstUrl("go https://a.example/x now"))
        assertEquals("http://b.example", ShareText.firstUrl("http://b.example"))
        assertNull(ShareText.firstUrl("no link here"))
    }
}
