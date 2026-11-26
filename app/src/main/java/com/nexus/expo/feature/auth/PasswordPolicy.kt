package com.nexus.expo.feature.auth

/**
 * Mirrors the Supabase Auth password settings of the hosted project (minimum 8 characters; lowercase, uppercase,
 * digits and symbols all required) so sign-up can explain each rule before the server rejects the password.
 * Character classes are ASCII, exactly like Supabase: an accented "Đ" is not an uppercase letter there.
 */
internal object PasswordPolicy {
    const val MIN_LENGTH = 8

    /** The symbol set Supabase Auth accepts for the "symbols" requirement. */
    private const val SYMBOLS = "!@#\$%^&*()_+-=[]{};'\\:\"|<>?,./`~"

    enum class Rule { LENGTH, LOWER, UPPER, DIGIT, SYMBOL }

    fun met(password: String): Set<Rule> = buildSet {
        if (password.length >= MIN_LENGTH) add(Rule.LENGTH)
        if (password.any { it in 'a'..'z' }) add(Rule.LOWER)
        if (password.any { it in 'A'..'Z' }) add(Rule.UPPER)
        if (password.any { it in '0'..'9' }) add(Rule.DIGIT)
        if (password.any { it in SYMBOLS }) add(Rule.SYMBOL)
    }

    fun isValid(password: String): Boolean = met(password).size == Rule.entries.size
}
