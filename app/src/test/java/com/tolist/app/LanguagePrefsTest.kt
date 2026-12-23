package com.tolist.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.LanguagePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The in-app language is applied with createConfigurationContext, which works
 * on every supported API level. MainActivity is a FragmentActivity, so the
 * AppCompat per-app language API is not available and the path below API 33
 * must be the one that works: this runs on API 26.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class LanguagePrefsTest {
    @Test
    fun wrappedContextReadsTheInAppLanguage() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        LanguagePrefs.set(base, "ID")
        val wrapped = LanguagePrefs.wrap(base)
        assertEquals("id", wrapped.resources.configuration.locales[0].language)
        assertEquals("Urungkan", wrapped.getString(R.string.undo_word))

        LanguagePrefs.set(base, "EN")
        assertEquals("Undo", LanguagePrefs.wrap(base).getString(R.string.undo_word))

        LanguagePrefs.set(base, "SYSTEM")
        assertSame(base, LanguagePrefs.wrap(base))
    }
}
