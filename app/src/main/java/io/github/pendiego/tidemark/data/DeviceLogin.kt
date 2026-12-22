package io.github.pendiego.tidemark.data

import android.content.Context

internal abstract class DeviceLogin(val userCode: String, val pageUrl: String, var intervalSeconds: Long) {
    abstract fun poll(): ((Account) -> Unit)?
}

internal fun startDeviceLogin(context: Context, provider: Provider): DeviceLogin {
    val appContext = context.applicationContext
    return when (provider) {
        Provider.Codex -> CodexDeviceLogin.start(appContext)
        Provider.Copilot -> CopilotDeviceLogin.start(appContext)
        else -> error("Provider does not use device login: ${provider.id}")
    }
}

private class CodexDeviceLogin private constructor(
    private val context: Context,
    private val code: CodexApi.DeviceCode,
) : DeviceLogin(code.userCode, CodexApi.VERIFICATION_URL, code.intervalSeconds) {
    override fun poll(): ((Account) -> Unit)? {
        val auth = CodexApi.pollDeviceCode(code) ?: return null
        return { account -> CodexAccount(context, account.id).completeLogin(auth) }
    }

    companion object {
        fun start(context: Context): DeviceLogin = CodexDeviceLogin(context, CodexApi.requestDeviceCode())
    }
}

private class CopilotDeviceLogin private constructor(
    private val context: Context,
    private val code: CopilotApi.DeviceCode,
) : DeviceLogin(code.userCode, code.verificationUri, code.intervalSeconds) {
    override fun poll(): ((Account) -> Unit)? =
        when (val result = CopilotApi.pollDeviceCode(code.deviceCode)) {
            is CopilotApi.PollResult.Approved -> {
                val tokens = result.tokens
                { account -> CopilotAccount(context, account).saveTokens(tokens) }
            }
            CopilotApi.PollResult.Pending -> null
            CopilotApi.PollResult.SlowDown -> {
                intervalSeconds += 5
                null
            }
        }

    companion object {
        fun start(context: Context): DeviceLogin = CopilotDeviceLogin(context, CopilotApi.requestDeviceCode())
    }
}
