package com.nexus.expo.feature.auth

import com.nexus.expo.feature.auth.PasswordPolicy.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordPolicyTest {
    @Test
    fun demoPasswordSatisfiesEveryRule() {
        assertTrue(PasswordPolicy.isValid("NexusDemo2026!"))
    }

    @Test
    fun eachMissingClassIsReported() {
        assertEquals(setOf(Rule.LOWER, Rule.UPPER, Rule.DIGIT, Rule.SYMBOL), PasswordPolicy.met("aB3!"))
        assertFalse(PasswordPolicy.isValid("aB3!"))
        assertEquals(Rule.entries.toSet() - Rule.SYMBOL, PasswordPolicy.met("Password123"))
        assertEquals(Rule.entries.toSet() - Rule.UPPER, PasswordPolicy.met("password12#"))
        assertEquals(Rule.entries.toSet() - Rule.DIGIT, PasswordPolicy.met("Password!#"))
    }

    @Test
    fun nonAsciiLettersDoNotCountLikeOnTheServer() {
        // Supabase only counts A–Z / a–z, so Vietnamese capitals must not satisfy the uppercase rule.
        assertFalse(Rule.UPPER in PasswordPolicy.met("đường1234!Đ"))
        assertTrue(Rule.SYMBOL in PasswordPolicy.met("abc\\"))
        assertFalse(Rule.SYMBOL in PasswordPolicy.met("abc€"))
    }
}
