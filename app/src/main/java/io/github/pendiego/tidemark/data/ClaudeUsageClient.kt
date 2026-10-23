package io.github.pendiego.tidemark.data

import io.github.pendiego.tidemark.R
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

class ClaudeUsageClient {
    fun fetch(token: String): Result<UsageSnapshot> {
        if (token.isBlank()) {
            return Result.failure(UserMessageException(R.string.error_claude_token_required))
        }

        return runCatching {
            val connection = (URL(MESSAGES_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("anthropic-version", ANTHROPIC_VERSION)
                setRequestProperty("anthropic-beta", OAUTH_BETA)
                setRequestProperty("content-type", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
            }

            connection.outputStream.use { stream ->
                stream.write(PROBE_BODY.toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val fiveHourRaw = connection.getHeaderField(HEADER_5H_USAGE)
            val fiveHourResetRaw = connection.getHeaderField(HEADER_5H_RESET)
            val sevenDayRaw = connection.getHeaderField(HEADER_7D_USAGE)
            val sevenDayResetRaw = connection.getHeaderField(HEADER_7D_RESET)
            connection.disconnect()

            if (fiveHourRaw.isNullOrBlank() && sevenDayRaw.isNullOrBlank()) {
                throw when (code) {
                    HttpURLConnection.HTTP_UNAUTHORIZED -> UserMessageException(R.string.error_claude_token_rejected)
                    HttpURLConnection.HTTP_FORBIDDEN -> UserMessageException(R.string.error_claude_usage_forbidden)
                    else -> UserMessageException(R.string.error_claude_headers_missing, code)
                }
            }

            UsageSnapshot(
                fiveHourPercent = utilizationPercent(fiveHourRaw),
                sevenDayPercent = utilizationPercent(sevenDayRaw),
                hasUsage = true,
                fiveHourResetAt = fiveHourResetRaw?.toLongOrNull() ?: 0L,
                sevenDayResetAt = sevenDayResetRaw?.toLongOrNull() ?: 0L,
            )
        }
    }

    private fun utilizationPercent(raw: String?): Int {
        return ((raw?.toDoubleOrNull() ?: 0.0) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    companion object {
        private const val MESSAGES_ENDPOINT = "https://api.anthropic.com/v1/messages"
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private const val OAUTH_BETA = "oauth-2025-04-20"
        private const val USER_AGENT = "claude-code/2.1.5"
        private const val PROBE_MODEL = "claude-haiku-4-5-20251001"
        private const val PROBE_BODY =
            "{\"model\":\"$PROBE_MODEL\",\"max_tokens\":1,\"messages\":[{\"role\":\"user\",\"content\":\".\"}]}"

        private const val HEADER_5H_USAGE = "anthropic-ratelimit-unified-5h-utilization"
        private const val HEADER_5H_RESET = "anthropic-ratelimit-unified-5h-reset"
        private const val HEADER_7D_USAGE = "anthropic-ratelimit-unified-7d-utilization"
        private const val HEADER_7D_RESET = "anthropic-ratelimit-unified-7d-reset"
    }
}
