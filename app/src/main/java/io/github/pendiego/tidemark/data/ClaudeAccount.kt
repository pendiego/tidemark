package io.github.pendiego.tidemark.data

import android.content.Context
import android.util.Base64
import androidx.annotation.StringRes
import io.github.pendiego.tidemark.R
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import org.json.JSONObject

class ClaudeAuthException(@StringRes messageRes: Int) : UserMessageException(messageRes)

internal fun claudeVault(context: Context, accountId: String) = TokenVault(context, "token_vault_$accountId")

/**
 * Claude sign-in owned by this phone (browser approval + pasted code, like `claude login`).
 * The vault holds either a pasted long-lived token (raw string) or the OAuth credentials (JSON).
 */
class ClaudeAccount(context: Context, accountId: String, private val vault: TokenVault = claudeVault(context, accountId)) {
    private class Credentials(val access: String, val refresh: String, val expiresAtMs: Long)

    fun isSignedIn(): Boolean = !vault.readToken().isNullOrBlank()

    fun signOut() = synchronized(LOCK) { vault.saveToken("") }

    /** Stores a pasted long-lived token; blank signs out. */
    fun saveManualToken(token: String) = synchronized(LOCK) { vault.saveToken(token) }

    /** Stores the tokens from [ClaudeOAuth.exchange]. */
    fun completeLogin(tokens: ClaudeOAuth.Tokens) {
        synchronized(LOCK) { store(tokens) }
    }

    /** A usable access token, refreshed first when it is about to expire. Empty when signed out. */
    fun accessToken(): String = synchronized(LOCK) {
        val stored = vault.readToken().orEmpty()
        val creds = parse(stored) ?: return stored
        if (System.currentTimeMillis() < creds.expiresAtMs - REFRESH_MARGIN_MS) return creds.access
        val tokens = try {
            ClaudeOAuth.refresh(creds.refresh)
        } catch (e: ClaudeAuthException) {
            signOut()
            throw e
        }
        store(tokens, creds.refresh).access
    }

    private fun store(tokens: ClaudeOAuth.Tokens, previousRefresh: String = ""): Credentials {
        // Refresh tokens rotate; keep the old one only if the server did not send a new one.
        val creds = Credentials(tokens.accessToken, tokens.refreshToken.ifBlank { previousRefresh }, tokens.expiresAtMs)
        if (creds.refresh.isBlank()) throw ClaudeAuthException(R.string.error_claude_login_incomplete)
        vault.saveToken(
            JSONObject()
                .put("access", creds.access)
                .put("refresh", creds.refresh)
                .put("expires_at", creds.expiresAtMs)
                .toString(),
        )
        return creds
    }

    private fun parse(stored: String): Credentials? {
        if (!stored.startsWith("{")) return null
        return runCatching {
            val o = JSONObject(stored)
            Credentials(o.getString("access"), o.getString("refresh"), o.getLong("expires_at"))
        }.getOrNull()
    }

    private companion object {
        // Process-wide: the alarm receiver, the UI and the Wear listener may refresh concurrently,
        // and reusing a rotated refresh token signs the account out.
        val LOCK = Any()
        const val REFRESH_MARGIN_MS = 5 * 60_000L
    }
}

/** HTTP side of the Claude OAuth authorization-code + PKCE flow. */
object ClaudeOAuth {
    private const val CLIENT_ID = "9d1c250a-e61b-44d9-88ed-5944d1962f5e"
    private const val AUTHORIZE_URL = "https://claude.ai/oauth/authorize"
    private const val TOKEN_URL = "https://platform.claude.com/v1/oauth/token"
    private const val REDIRECT_URI = "https://platform.claude.com/oauth/code/callback"
    private const val SCOPE = "user:inference"

    class Login(val url: String, val verifier: String, val state: String)

    class Tokens(val accessToken: String, val refreshToken: String, val expiresAtMs: Long)

    fun startLogin(): Login {
        val verifier = randomUrlSafe()
        val state = randomUrlSafe()
        val challenge = b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
        val query = listOf(
            "code" to "true",
            "client_id" to CLIENT_ID,
            "response_type" to "code",
            "redirect_uri" to REDIRECT_URI,
            "scope" to SCOPE,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "state" to state,
        ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        return Login("$AUTHORIZE_URL?$query", verifier, state)
    }

    /** [pasted] is the "code#state" string the callback page shows. */
    fun exchange(login: Login, pasted: String): Tokens {
        val parts = pasted.trim().split('#')
        val code = parts[0].trim()
        if (code.isEmpty()) throw ClaudeAuthException(R.string.error_claude_code_empty)
        if (parts.size > 1 && parts[1].trim() != login.state) {
            throw ClaudeAuthException(R.string.error_claude_code_state)
        }
        return tokenRequest(
            JSONObject()
                .put("grant_type", "authorization_code")
                .put("code", code)
                .put("state", login.state)
                .put("client_id", CLIENT_ID)
                .put("redirect_uri", REDIRECT_URI)
                .put("code_verifier", login.verifier),
        )
    }

    fun refresh(refreshToken: String): Tokens = tokenRequest(
        JSONObject()
            .put("grant_type", "refresh_token")
            .put("refresh_token", refreshToken)
            .put("client_id", CLIENT_ID),
    )

    private fun tokenRequest(body: JSONObject): Tokens {
        val connection = (URL(TOKEN_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "tidemark")
        }
        val (code, text) = try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            status to stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            connection.disconnect()
        }
        if (code == 400 || code == 401 || code == 403) {
            throw ClaudeAuthException(R.string.error_claude_login_rejected)
        }
        if (code != 200) throw UserMessageException(R.string.error_claude_login_http, code)
        val o = JSONObject(text)
        return Tokens(
            accessToken = o.getString("access_token"),
            refreshToken = o.optString("refresh_token"),
            expiresAtMs = System.currentTimeMillis() + o.optLong("expires_in", 3_600L) * 1000,
        )
    }

    private fun randomUrlSafe(): String = b64(ByteArray(32).also { SecureRandom().nextBytes(it) })

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}
