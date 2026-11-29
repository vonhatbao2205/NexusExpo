package com.nexus.expo.data

import com.nexus.expo.model.user.*
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.exception.SessionRequiredException
import io.github.jan.supabase.auth.exception.TokenExpiredException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import java.io.IOException
import kotlinx.coroutines.CancellationException

internal suspend inline fun <T> attempt(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}

internal fun authError(code: String?, status: Int?, network: Boolean) = when {
    network -> AuthError.NETWORK
    status == 429 || code?.startsWith("over_") == true -> AuthError.RATE_LIMITED
    else -> when (code) {
        "invalid_credentials", "invalid_grant" -> AuthError.INVALID_CREDENTIALS
        "email_not_confirmed" -> AuthError.EMAIL_NOT_CONFIRMED
        "email_exists", "user_already_exists" -> AuthError.EMAIL_TAKEN
        "weak_password" -> AuthError.WEAK_PASSWORD
        "same_password" -> AuthError.SAME_PASSWORD
        "email_address_invalid", "validation_failed" -> AuthError.INVALID_EMAIL
        // the project cannot send confirmation mail to this address (default SMTP) or sign-ups are off
        "email_address_not_authorized", "signup_disabled", "email_provider_disabled" -> AuthError.SIGNUP_UNAVAILABLE
        else -> AuthError.UNKNOWN
    }
}

internal fun Throwable.authFailure(): AuthResult.Failure {
    val rest = this as? RestException
    return AuthResult.Failure(authError(rest?.error, rest?.statusCode, this is IOException), (rest as? AuthRestException)?.errorDescription)
}

internal fun bookingError(code: String?, message: String?, network: Boolean) = when {
    network -> BookingFailure.OFFLINE
    code == "23P01" -> BookingFailure.SLOT_TAKEN
    code == "P0001" && message.orEmpty().contains("limit", ignoreCase = true) -> BookingFailure.LIMIT_REACHED
    code == "23514" -> BookingFailure.INVALID_RANGE
    else -> BookingFailure.UNKNOWN
}

internal class VisitorSessionChanged : IllegalStateException("Please sign in again.")

private fun Throwable.requiresSignIn() = this is VisitorSessionChanged ||
    this is TokenExpiredException || this is SessionRequiredException || (this as? RestException)?.statusCode == 401

internal fun Throwable.bookingFailure(): BookingResult.Failed {
    val rest = this as? PostgrestRestException
    if (requiresSignIn()) return BookingResult.Failed(BookingFailure.UNKNOWN, "Please sign in again.")
    return BookingResult.Failed(bookingError(rest?.code, rest?.error, this is IOException), rest?.error)
}

internal fun Throwable.registrationFailure(): RegistrationResult.Failed {
    val rest = this as? PostgrestRestException
    val reason = when {
        requiresSignIn() -> RegistrationFailure.NOT_SIGNED_IN
        this is IOException -> RegistrationFailure.OFFLINE
        rest?.code == "23505" -> RegistrationFailure.ALREADY_REGISTERED
        rest?.code == "P0001" && rest.error.contains("ended") -> RegistrationFailure.SESSION_ENDED
        else -> RegistrationFailure.UNKNOWN
    }
    return RegistrationResult.Failed(reason, rest?.error)
}
