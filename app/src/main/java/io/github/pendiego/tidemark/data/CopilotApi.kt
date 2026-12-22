package io.github.pendiego.tidemark.data

import android.content.Context
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneOffset

internal fun copilotPercent(percentRemaining: Double): Int =
    (100 - percentRemaining).toInt().coerceIn(0, 100)

internal object CopilotApi {
    private const val CLIENT_ID = "Ov23liKiZR0o6eWbTl6P"
    private const val DEVICE_CODE_URL = "https://github.com/login/device/code"
    private const val TOKEN_URL = "https://github.com/login/oauth/access_token"
    private const val USER_URL = "https://api.github.com/copilot_internal/user"
    private const val FORM = "application/x-www-form-urlencoded"
    private const val DEVICE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUri: String,
        val intervalSeconds: Long,
    )

    data class Tokens(val access: String, val refresh: String, val expiresAtMs: Long)

    sealed interface PollResult {
        data class Approved(val tokens: Tokens) : PollResult
        data object Pending : PollResult
        data object SlowDown : PollResult
    }

    fun requestDeviceCode(): DeviceCode {
        val res = httpPost(
            DEVICE_CODE_URL,
            FORM,
            formBody("client_id" to CLIENT_ID, "scope" to "read:user"),
            "Accept" to "application/json",
        )
        val o = json(res.body)
        val error = o?.optString("error").orEmpty()
        if (res.code != 200 || error.isNotBlank()) {
            throw UserMessageException(R.string.error_copilot_signin, error.ifBlank { "HTTP ${res.code}" })
        }
        val body = o ?: throw UserMessageException(R.string.error_copilot_signin, "HTTP ${res.code}")
        return DeviceCode(
            deviceCode = body.getString("device_code"),
            userCode = body.getString("user_code"),
            verificationUri = body.optString("verification_uri").ifBlank { "https://github.com/login/device" },
            intervalSeconds = body.optLong("interval", 5L).coerceIn(1L, 30L),
        )
    }

    fun pollDeviceCode(deviceCode: String): PollResult {
        val res = httpPost(
            TOKEN_URL,
            FORM,
            formBody(
                "client_id" to CLIENT_ID,
                "device_code" to deviceCode,
                "grant_type" to DEVICE_GRANT,
            ),
            "Accept" to "application/json",
        )
        val o = json(res.body)
        val access = o?.optString("access_token").orEmpty()
        if (access.isNotBlank() && o != null) return PollResult.Approved(tokens(o, access))
        return when (val error = o?.optString("error").orEmpty()) {
            "authorization_pending" -> PollResult.Pending
            "slow_down" -> PollResult.SlowDown
            "expired_token" -> throw UserMessageException(R.string.device_login_code_expired)
            "access_denied" -> throw UserMessageException(R.string.error_copilot_denied)
            else -> throw UserMessageException(
                R.string.error_copilot_signin,
                error.ifBlank { "HTTP ${res.code}" },
            )
        }
    }

    fun refresh(refreshToken: String): Tokens {
        val res = httpPost(
            TOKEN_URL,
            FORM,
            formBody(
                "grant_type" to "refresh_token",
                "client_id" to CLIENT_ID,
                "refresh_token" to refreshToken,
            ),
            "Accept" to "application/json",
        )
        val o = json(res.body)
        val error = o?.optString("error").orEmpty()
        if (error == "bad_refresh_token") throw SignInRejectedException(R.string.error_copilot_expired)
        if (error.isNotBlank()) throw UserMessageException(R.string.error_copilot_signin, error)
        if (res.code != 200) throw UserMessageException(R.string.error_copilot_signin, "HTTP ${res.code}")
        val body = o ?: throw UserMessageException(R.string.error_copilot_signin, "HTTP ${res.code}")
        val access = body.optString("access_token").orEmpty()
        if (access.isBlank()) throw UserMessageException(R.string.error_copilot_signin, "HTTP ${res.code}")
        return tokens(body, access)
    }

    fun fetchUsage(access: String): ProviderUsage {
        val res = httpGet(
            USER_URL,
            "Authorization" to "Bearer $access",
            "Accept" to "application/json",
        )
        if (res.code == 401) throw SignInRejectedException(R.string.error_copilot_expired)
        if (res.code != 200) throw UserMessageException(R.string.error_copilot_usage, res.code)
        val o = JSONObject(res.body)
        val snapshots = o.getJSONObject("quota_snapshots")
        val premium = snapshots.optJSONObject("premium_interactions")
        if (premium == null || premium.optBoolean("unlimited", false) || !premium.has("percent_remaining")) {
            throw UserMessageException(R.string.error_copilot_no_limit)
        }
        val percent = copilotPercent(premium.getDouble("percent_remaining"))
        val resetAt = runCatching {
            LocalDate.parse(o.optString("quota_reset_date").take(10))
                .atStartOfDay(ZoneOffset.UTC)
                .toEpochSecond()
        }.getOrDefault(0L)
        return ProviderUsage(
            windows = listOf(WindowUsage(WindowKind.Month, percent, resetAt)),
            plan = o.optString("copilot_plan"),
        )
    }

    private fun tokens(o: JSONObject, access: String): Tokens {
        val refresh = o.optString("refresh_token")
        val expiresAtMs = if (refresh.isBlank()) {
            0L
        } else {
            System.currentTimeMillis() + o.optLong("expires_in", 28_800L) * 1000
        }
        return Tokens(access, refresh, expiresAtMs)
    }

    private fun json(body: String): JSONObject? = runCatching { JSONObject(body) }.getOrNull()
}

internal class CopilotAccount(context: Context, account: Account) {
    private val vault = providerVault(context, account)

    private data class Credentials(val access: String, val refresh: String, val expiresAtMs: Long)

    fun saveTokens(tokens: CopilotApi.Tokens) = synchronized(LOCK) {
        store(Credentials(tokens.access, tokens.refresh, tokens.expiresAtMs))
    }

    fun signOut() = synchronized(LOCK) { vault.saveToken("") }

    fun accessToken(): String = synchronized(LOCK) {
        val creds = read() ?: throw SignInRejectedException(R.string.error_copilot_expired)
        val expiring = creds.refresh.isNotBlank() && creds.expiresAtMs > 0L &&
            System.currentTimeMillis() >= creds.expiresAtMs - REFRESH_MARGIN_MS
        if (!expiring) return creds.access
        val tokens = try {
            CopilotApi.refresh(creds.refresh)
        } catch (e: SignInRejectedException) {
            vault.saveToken("")
            throw e
        }
        val next = Credentials(
            access = tokens.access,
            refresh = tokens.refresh.ifBlank { creds.refresh },
            expiresAtMs = tokens.expiresAtMs,
        )
        store(next)
        next.access
    }

    private fun store(creds: Credentials) {
        vault.saveToken(
            JSONObject()
                .put("access", creds.access)
                .put("refresh", creds.refresh)
                .put("expires_at", creds.expiresAtMs)
                .toString(),
        )
    }

    private fun read(): Credentials? {
        val json = vault.readToken()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val o = JSONObject(json)
            Credentials(o.getString("access"), o.optString("refresh"), o.optLong("expires_at"))
        }.getOrNull()?.takeIf { it.access.isNotBlank() }
    }

    private companion object {
        // GitHub invalidates a refresh token on first use, so refreshes must not run concurrently.
        val LOCK = Any()
        const val REFRESH_MARGIN_MS = 5 * 60_000L
    }
}
