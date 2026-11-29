package com.nexus.expo.data

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The user id of a session that a password-reset link created, or null for any other session.
 *
 * With the PKCE flow the reset link only brings back a `code`, the same as a sign-up confirmation. Supabase Auth
 * records how the session was obtained in the access token's `amr` claim, and a reset link yields
 * `{"method": "recovery"}`. The claim is read without verifying the signature: the token has just come from the
 * server over TLS, and it only decides which screen to show, never what the visitor may access.
 */
internal fun recoveryUserId(accessToken: String): String? {
    val claims = runCatching {
        val payload = accessToken.split('.').getOrNull(1) ?: return null
        Json.parseToJsonElement(String(Base64.getUrlDecoder().decode(payload))).jsonObject
    }.getOrNull() ?: return null
    val methods = (claims["amr"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.get("method")?.jsonPrimitive?.contentOrNull }
    return if ("recovery" in methods) claims["sub"]?.jsonPrimitive?.contentOrNull else null
}
