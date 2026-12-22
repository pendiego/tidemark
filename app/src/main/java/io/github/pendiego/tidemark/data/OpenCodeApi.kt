package io.github.pendiego.tidemark.data

import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import org.json.JSONObject
import java.time.Instant

/** OpenCode Go usage endpoint. */
internal object OpenCodeApi {
    private const val USAGE_URL = "https://opencode.ai/inference/go/v1/usage"
    private const val FALLBACK_USAGE_URL = "https://opencode.ai/zen/go/v1/usage"

    fun fetchUsage(key: String): ProviderUsage {
        val headers = arrayOf("Authorization" to "Bearer $key")
        val first = httpGet(USAGE_URL, *headers)
        val res = if (first.code == 404) httpGet(FALLBACK_USAGE_URL, *headers) else first
        when (res.code) {
            401 -> throw SignInRejectedException(R.string.error_opencode_key)
            403 -> throw UserMessageException(R.string.error_opencode_plan)
        }
        if (res.code != 200) throw UserMessageException(R.string.error_opencode_usage, res.code)

        val usage = JSONObject(res.body).getJSONObject("usage")
        val now = Instant.now().epochSecond
        fun window(name: String, kind: WindowKind): WindowUsage {
            val w = usage.getJSONObject(name)
            val percent = w.getInt("percent").coerceIn(0, 100)
            val resetAt = Instant.parse(w.getString("resetsAt")).epochSecond
            val effectiveReset = if (kind == WindowKind.FiveHour) {
                startedResetAt(resetAt, resetAt - now, 18_000)
            } else {
                resetAt
            }
            return WindowUsage(kind, percent, effectiveReset)
        }
        return ProviderUsage(
            windows = listOf(
                window("rolling", WindowKind.FiveHour),
                window("weekly", WindowKind.SevenDay),
                window("monthly", WindowKind.Month),
            ),
        )
    }
}
