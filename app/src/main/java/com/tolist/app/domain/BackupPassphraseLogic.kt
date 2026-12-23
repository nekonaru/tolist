package com.tolist.app.domain

/**
 * The minimum rule for a backup passphrase and a small strength estimate for
 * the export dialog. A backup holds everything the app knows, so a short or
 * one-class passphrase is easy to guess offline.
 */
object BackupPassphraseLogic {
    /** Below this length an encrypted export is refused. */
    const val MIN_LENGTH = 8

    enum class Strength { TOO_SHORT, WEAK, FAIR, STRONG }

    /** True when the passphrase may be used for an encrypted export. */
    fun isAcceptable(passphrase: String): Boolean = passphrase.length >= MIN_LENGTH

    /**
     * A rough score from length and character variety. It only guides the
     * user, the hard rule is [MIN_LENGTH].
     */
    fun strength(passphrase: String): Strength {
        if (!isAcceptable(passphrase)) return Strength.TOO_SHORT
        val classes = classes(passphrase)
        return when {
            passphrase.length >= 12 && classes >= 3 -> Strength.STRONG
            passphrase.length >= 12 || classes >= 3 -> Strength.FAIR
            else -> Strength.WEAK
        }
    }

    /** How many of lower case, upper case, digit and symbol appear. */
    private fun classes(passphrase: String): Int {
        var count = 0
        if (passphrase.any { it.isLowerCase() }) count++
        if (passphrase.any { it.isUpperCase() }) count++
        if (passphrase.any { it.isDigit() }) count++
        if (passphrase.any { !it.isLetterOrDigit() }) count++
        return count
    }
}
