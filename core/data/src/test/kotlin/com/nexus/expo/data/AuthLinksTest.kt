package com.nexus.expo.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthLinksTest {
    private fun token(payload: String): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        return listOf("""{"alg":"HS256"}""", payload, "sig").joinToString(".") { enc.encodeToString(it.toByteArray()) }
    }

    @Test fun resetLinkSessionNamesItsUser() {
        val jwt = token("""{"sub":"u-42","amr":[{"method":"recovery","timestamp":1764400000}],"role":"authenticated"}""")
        assertEquals("u-42", recoveryUserId(jwt))
    }

    @Test fun otherSessionsAreNotRecoveries() {
        assertNull(recoveryUserId(token("""{"sub":"u-42","amr":[{"method":"password","timestamp":1}]}""")))
        assertNull(recoveryUserId(token("""{"sub":"u-42","amr":[{"method":"otp","timestamp":1}]}""")))
        assertNull(recoveryUserId(token("""{"sub":"u-42"}""")))
    }

    @Test fun malformedTokensAreIgnored() {
        assertNull(recoveryUserId(""))
        assertNull(recoveryUserId("not-a-jwt"))
        assertNull(recoveryUserId("a.%%%.c"))
        assertNull(recoveryUserId(token("""["not","an","object"]""")))
    }
}
