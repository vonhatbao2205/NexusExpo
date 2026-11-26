package com.nexus.expo.data

import com.nexus.expo.model.user.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.Instant

class WireContractTest {
    @Test fun expoDaysUseLocalMidnightSevenHoursAheadOfUtc() {
        assertEquals(Instant.parse("2026-12-09T17:00:00Z"), ExpoTime.instant(1, 0))
        assertEquals(Instant.parse("2026-12-12T03:30:00Z"), ExpoTime.instant(3, 630))
    }

    @Test fun postgresRangePreservesExclusiveMidnightAndOffsets() {
        assertEquals(BusySlot("R", 2, 1410, 1440, false), ExpoTime.range("R",
            """["2026-12-11 23:30:00+07","2026-12-11 17:00:00+00")"""))
    }

    @Test fun authCodesMapWithoutInspectingLocalizedMessages() {
        assertEquals(AuthError.INVALID_CREDENTIALS, authError("invalid_credentials", 400, false))
        assertEquals(AuthError.EMAIL_NOT_CONFIRMED, authError("email_not_confirmed", 400, false))
        assertEquals(AuthError.EMAIL_TAKEN, authError("user_already_exists", 422, false))
        assertEquals(AuthError.WEAK_PASSWORD, authError("weak_password", 422, false))
        assertEquals(AuthError.INVALID_EMAIL, authError("email_address_invalid", 400, false))
        assertEquals(AuthError.RATE_LIMITED, authError(null, 429, false))
        assertEquals(AuthError.NETWORK, IOException().authFailure().error)
        assertEquals(AuthError.UNKNOWN, authError("unexpected_failure", 500, false))
    }

    @Test fun bookingErrorsDistinguishExclusionLimitAndTransport() {
        assertEquals(BookingFailure.SLOT_TAKEN, bookingError("23P01", null, false))
        assertEquals(BookingFailure.LIMIT_REACHED, bookingError("P0001", "booking limit reached", false))
        assertEquals(BookingFailure.UNKNOWN, bookingError("P0001", "different trigger", false))
        assertEquals(BookingFailure.OFFLINE, IOException().bookingFailure().reason)
        assertEquals(RegistrationFailure.OFFLINE, IOException().registrationFailure().reason)
        val expired = io.github.jan.supabase.auth.exception.TokenExpiredException()
        assertEquals(RegistrationFailure.NOT_SIGNED_IN, expired.registrationFailure().reason)
        assertEquals("Please sign in again.", expired.bookingFailure().message)
    }
}
