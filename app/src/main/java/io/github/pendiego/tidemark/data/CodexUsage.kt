package io.github.pendiego.tidemark.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.annotation.StringRes
import io.github.pendiego.tidemark.R
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CodexUsage(
    val signedIn: Boolean,
    val hasUsage: Boolean,
    val fiveHourPercent: Int,
    val sevenDayPercent: Int,
    /** Epoch seconds; 0 = unknown. */
    val fiveHourResetAt: Long,
    val sevenDayResetAt: Long,
    val planType: String,
    val error: String,
) {
    companion object {
        val SignedOut = CodexUsage(false, false, 0, 0, 0L, 0L, "", "")
    }
}

/** 0 for a window that has not started: the API then reports now plus the whole window, which moves on every poll. */
internal fun startedResetAt(resetAt: Long, resetAfterSeconds: Long, limitSeconds: Long): Long =
    if (limitSeconds > 0 && resetAfterSeconds >= limitSeconds - 60) 0L else resetAt

/** Latest Codex usage of one account, shown on the phone and synced to the watch. */
class CodexRepository(context: Context, accountId: String) {
    private val prefs = context.applicationContext.getSharedPreferences("codex_usage_$accountId", Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun read(): CodexUsage = CodexUsage(
        signedIn = prefs.getBoolean(KEY_SIGNED_IN, false),
        hasUsage = prefs.getBoolean(KEY_HAS_USAGE, false),
        fiveHourPercent = prefs.getInt(KEY_FIVE_HOUR, 0),
        sevenDayPercent = prefs.getInt(KEY_SEVEN_DAY, 0),
        fiveHourResetAt = prefs.getLong(KEY_FIVE_HOUR_RESET_AT, 0L),
        sevenDayResetAt = prefs.getLong(KEY_SEVEN_DAY_RESET_AT, 0L),
        planType = prefs.getString(KEY_PLAN, null).orEmpty(),
        error = prefs.getString(KEY_ERROR, null).orEmpty(),
    )

    fun save(usage: CodexUsage) {
        prefs.edit()
            .putBoolean(KEY_SIGNED_IN, usage.signedIn)
            .putBoolean(KEY_HAS_USAGE, usage.hasUsage)
            .putInt(KEY_FIVE_HOUR, usage.fiveHourPercent)
            .putInt(KEY_SEVEN_DAY, usage.sevenDayPercent)
            .putLong(KEY_FIVE_HOUR_RESET_AT, usage.fiveHourResetAt)
            .putLong(KEY_SEVEN_DAY_RESET_AT, usage.sevenDayResetAt)
            .putString(KEY_PLAN, usage.planType)
            .putString(KEY_ERROR, usage.error)
            .apply()
    }

    fun lastRefreshAt(): Long = prefs.getLong(KEY_LAST_REFRESH_AT, 0L)

    fun markRefreshedAt(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_REFRESH_AT, timestamp).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_SIGNED_IN = "signed_in"
        const val KEY_HAS_USAGE = "has_usage"
        const val KEY_FIVE_HOUR = "five_hour_percent"
        const val KEY_SEVEN_DAY = "seven_day_percent"
        const val KEY_FIVE_HOUR_RESET_AT = "five_hour_reset_at"
        const val KEY_SEVEN_DAY_RESET_AT = "seven_day_reset_at"
        const val KEY_PLAN = "plan_type"
        const val KEY_ERROR = "error"
        const val KEY_LAST_REFRESH_AT = "last_refresh_at"
    }
}

class CodexAuthException(@StringRes messageRes: Int, val signInRequired: Boolean = false) : UserMessageException(messageRes)

internal fun codexVault(context: Context, accountId: String) = TokenVault(context, "codex_vault_$accountId")

/**
 * ChatGPT sign-in owned by this phone (device-code flow, like `codex login --device-auth`), so it
 * never shares a single-use refresh token with the Codex CLI.
 */
class CodexAccount(context: Context, accountId: String) {
    private val vault = codexVault(context, accountId)

    private data class Credentials(val access: String, val refresh: String, val accountId: String, val expiresAtMs: Long)

    fun isSignedIn(): Boolean = vault.hasReadableToken()

    // Same lock as refresh: a sign-out during an in-flight refresh waits for it, then wins,
    // instead of being undone when the refresh stores its new tokens.
    fun signOut() = synchronized(LOCK) { vault.saveToken("") }

    /** Exchanges a completed device login for tokens and stores them. */
    fun completeLogin(code: CodexApi.DeviceAuthorization) {
        synchronized(LOCK) { store(CodexApi.exchangeCode(code), previousAccountId = "") }
    }

    fun accountId(): String = read()?.accountId.orEmpty()

    /** A usable access token, refreshed first when it is about to expire. */
    fun accessToken(): String = synchronized(LOCK) {
        val creds = read() ?: throw CodexAuthException(R.string.error_codex_sign_in_required, signInRequired = true)
        if (System.currentTimeMillis() < creds.expiresAtMs - REFRESH_MARGIN_MS) creds.access else refreshLocked(creds)
    }

    /** Refreshes after the server rejected [rejected]; reuses a token another thread already refreshed. */
    fun refreshAfterRejection(rejected: String): String = synchronized(LOCK) {
        val creds = read() ?: throw CodexAuthException(R.string.error_codex_sign_in_required, signInRequired = true)
        if (creds.access != rejected) creds.access else refreshLocked(creds)
    }

    private fun refreshLocked(creds: Credentials): String {
        val tokens = try {
            CodexApi.refresh(creds.refresh)
        } catch (e: CodexAuthException) {
            if (e.signInRequired) signOut()
            throw e
        }
        return store(tokens, creds.accountId).access
    }

    private fun store(tokens: CodexApi.Tokens, previousAccountId: String): Credentials {
        val creds = Credentials(
            access = tokens.accessToken,
            // Refresh tokens rotate; keep the old one only if the server did not send a new one.
            refresh = tokens.refreshToken.ifBlank { read()?.refresh.orEmpty() },
            accountId = tokens.accountId.ifBlank { previousAccountId },
            expiresAtMs = tokens.expiresAtMs,
        )
        if (creds.refresh.isBlank() || creds.accountId.isBlank()) {
            throw CodexAuthException(R.string.error_codex_login_incomplete, signInRequired = true)
        }
        vault.saveToken(
            JSONObject()
                .put("access", creds.access)
                .put("refresh", creds.refresh)
                .put("account_id", creds.accountId)
                .put("expires_at", creds.expiresAtMs)
                .toString(),
        )
        return creds
    }

    private fun read(): Credentials? {
        val json = vault.readToken()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val o = JSONObject(json)
            Credentials(o.getString("access"), o.getString("refresh"), o.getString("account_id"), o.getLong("expires_at"))
        }.getOrNull()
    }

    private companion object {
        // Process-wide: the alarm receiver, the UI and the Wear listener may refresh concurrently,
        // and reusing a rotated refresh token signs the account out.
        val LOCK = Any()
        const val REFRESH_MARGIN_MS = 5 * 60_000L
    }
}

/** HTTP calls for ChatGPT device sign-in and the Codex usage endpoint. */
object CodexApi {
    private const val ISSUER = "https://auth.openai.com"
    private const val CLIENT_ID = "app_EMoamEEZ73f0CkXaXp7hrann"
    private const val USAGE_URL = "https://chatgpt.com/backend-api/wham/usage"
    private const val USER_AGENT = "tidemark"
    const val VERIFICATION_URL = "$ISSUER/codex/device"

    data class DeviceCode(val deviceAuthId: String, val userCode: String, val intervalSeconds: Long)

    data class DeviceAuthorization(val authorizationCode: String, val codeVerifier: String)

    data class Tokens(val accessToken: String, val refreshToken: String, val accountId: String, val expiresAtMs: Long)

    private class Response(val code: Int, val body: String)

    fun requestDeviceCode(): DeviceCode {
        val res = post("$ISSUER/api/accounts/deviceauth/usercode", "application/json", JSONObject().put("client_id", CLIENT_ID).toString())
        if (res.code != 200) throw UserMessageException(R.string.error_codex_signin_unavailable, res.code)
        val o = JSONObject(res.body)
        return DeviceCode(
            deviceAuthId = o.getString("device_auth_id"),
            userCode = o.optString("user_code").ifBlank { o.getString("usercode") },
            intervalSeconds = o.optString("interval").trim().toLongOrNull()?.coerceIn(1L, 30L) ?: 5L,
        )
    }

    /** Null while the user has not approved the code yet. */
    fun pollDeviceCode(code: DeviceCode): DeviceAuthorization? {
        val body = JSONObject().put("device_auth_id", code.deviceAuthId).put("user_code", code.userCode).toString()
        val res = post("$ISSUER/api/accounts/deviceauth/token", "application/json", body)
        if (res.code == 403 || res.code == 404) return null
        if (res.code != 200) throw UserMessageException(R.string.error_codex_signin_failed, res.code)
        val o = JSONObject(res.body)
        return DeviceAuthorization(o.getString("authorization_code"), o.getString("code_verifier"))
    }

    fun exchangeCode(auth: DeviceAuthorization): Tokens = tokenRequest(
        "grant_type" to "authorization_code",
        "code" to auth.authorizationCode,
        "redirect_uri" to "$ISSUER/deviceauth/callback",
        "client_id" to CLIENT_ID,
        "code_verifier" to auth.codeVerifier,
    )

    fun refresh(refreshToken: String): Tokens = tokenRequest(
        "grant_type" to "refresh_token",
        "refresh_token" to refreshToken,
        "client_id" to CLIENT_ID,
        "scope" to "openid profile email",
    )

    /** Null when the access token was rejected (HTTP 401). */
    fun fetchUsage(accessToken: String, accountId: String): CodexUsage? {
        val connection = (URL(USAGE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("ChatGPT-Account-Id", accountId)
            setRequestProperty("User-Agent", USER_AGENT)
        }
        val res = connection.readResponse()
        if (res.code == 401) return null
        if (res.code != 200) throw UserMessageException(R.string.error_codex_usage_unavailable, res.code)
        return parseUsage(JSONObject(res.body))
    }

    internal fun parseUsage(o: JSONObject): CodexUsage {
        val limits = o.optJSONObject("rate_limit")
        val primary = limits?.optJSONObject("primary_window")
        val secondary = limits?.optJSONObject("secondary_window")
        return CodexUsage(
            signedIn = true,
            hasUsage = primary != null || secondary != null,
            fiveHourPercent = primary.percent(),
            sevenDayPercent = secondary.percent(),
            fiveHourResetAt = primary?.let {
                startedResetAt(
                    it.optLong("reset_at"),
                    it.optLong("reset_after_seconds"),
                    it.optLong("limit_window_seconds"),
                )
            } ?: 0L,
            sevenDayResetAt = secondary?.let {
                startedResetAt(
                    it.optLong("reset_at"),
                    it.optLong("reset_after_seconds"),
                    it.optLong("limit_window_seconds"),
                )
            } ?: 0L,
            planType = o.optString("plan_type"),
            error = "",
        )
    }

    private fun JSONObject?.percent(): Int = (this?.optDouble("used_percent", 0.0) ?: 0.0).toInt().coerceIn(0, 100)

    private fun tokenRequest(vararg params: Pair<String, String>): Tokens {
        val form = params.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val res = post("$ISSUER/oauth/token", "application/x-www-form-urlencoded", form)
        if (res.code == 400 || res.code == 401) {
            throw CodexAuthException(R.string.error_codex_signin_expired, signInRequired = true)
        }
        if (res.code != 200) throw UserMessageException(R.string.error_codex_token_failed, res.code)
        val o = JSONObject(res.body)
        val access = o.getString("access_token")
        val claims = jwtAuthClaims(o.optString("id_token")) ?: jwtAuthClaims(access)
        return Tokens(
            accessToken = access,
            refreshToken = o.optString("refresh_token"),
            accountId = claims?.optString("chatgpt_account_id").orEmpty(),
            expiresAtMs = jwtPayload(access)?.optLong("exp")?.takeIf { it > 0 }?.times(1000)
                ?: (System.currentTimeMillis() + o.optLong("expires_in", 3_600L) * 1000),
        )
    }

    private fun jwtAuthClaims(jwt: String): JSONObject? = jwtPayload(jwt)?.optJSONObject("https://api.openai.com/auth")

    private fun jwtPayload(jwt: String): JSONObject? = runCatching {
        val part = jwt.split('.')[1]
        JSONObject(String(Base64.decode(part, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP), Charsets.UTF_8))
    }.getOrNull()

    private fun post(url: String, contentType: String, body: String): Response {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("User-Agent", USER_AGENT)
        }
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        return connection.readResponse()
    }

    private fun HttpURLConnection.readResponse(): Response = try {
        val code = responseCode
        val stream = if (code in 200..299) inputStream else errorStream
        Response(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
    } finally {
        disconnect()
    }
}

/** Refreshes the Codex usage of one account; the caller publishes to the widget and the watch. */
class CodexRefresher(
    context: Context,
    private val account: Account,
    private val credentials: CodexAccount = CodexAccount(context, account.id),
    private val repository: CodexRepository = CodexRepository(context, account.id),
) {
    private val appContext = context.applicationContext

    fun refreshIfStale(force: Boolean = false): CodexUsage {
        if (!credentials.isSignedIn()) {
            if (repository.read().signedIn) signOut()
            return CodexUsage.SignedOut
        }
        val current = repository.read()
        val now = System.currentTimeMillis()
        if (!force && current.hasUsage && now - repository.lastRefreshAt() < UsageRefreshManager.CACHE_TTL_MS) {
            return current
        }

        val next = try {
            val token = credentials.accessToken()
            val usage = CodexApi.fetchUsage(token, credentials.accountId())
                ?: CodexApi.fetchUsage(credentials.refreshAfterRejection(token), credentials.accountId())
                ?: throw UserMessageException(R.string.error_codex_rejected)
            repository.markRefreshedAt(now)
            usage
        } catch (e: CodexAuthException) {
            if (e.signInRequired) return signOut(e.userMessage(appContext, R.string.error_codex_refresh_failed))
            current.copy(signedIn = true, error = e.userMessage(appContext, R.string.error_codex_refresh_failed))
        } catch (e: Exception) {
            // Keep the last numbers; the error explains why they are not moving.
            current.copy(signedIn = true, error = e.userMessage(appContext, R.string.error_codex_refresh_failed))
        }
        return synchronized(STATE_LOCK) {
            // A sign-out may have landed while the usage request was in flight; do not resurrect it.
            if (!credentials.isSignedIn()) return@synchronized repository.read()
            if (next.hasUsage && next.error.isBlank()) {
                UsageHistory(appContext, account.id).record(
                    UsageSample(
                        now / 1000,
                        next.fiveHourPercent,
                        next.sevenDayPercent,
                        next.fiveHourResetAt,
                        next.sevenDayResetAt,
                    ),
                )
            }
            repository.save(next)
            if (!isHighUsage(current.fiveHourPercent, current.sevenDayPercent) &&
                next.hasUsage && isHighUsage(next.fiveHourPercent, next.sevenDayPercent)
            ) {
                UsageAlertNotifier(appContext).notifyHighUsage(account, next.fiveHourPercent, next.sevenDayPercent)
            }
            next
        }
    }

    fun signOut(error: String = ""): CodexUsage = synchronized(STATE_LOCK) {
        credentials.signOut()
        repository.clear()
        val usage = CodexUsage.SignedOut.copy(error = error)
        repository.save(usage)
        usage
    }
}

// Orders repository writes against sign-out across the UI, alarm receiver and Wear listener.
// Lock order: STATE_LOCK, then CodexAccount's lock; never the reverse.
private val STATE_LOCK = Any()
