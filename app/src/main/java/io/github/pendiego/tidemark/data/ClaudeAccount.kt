package io.github.pendiego.tidemark.data

import android.content.Context

internal fun claudeVault(context: Context, accountId: String) = TokenVault(context, "token_vault_$accountId")

/** Claude sign-in of one account: the long-lived token pasted from `claude setup-token`. */
class ClaudeAccount(context: Context, accountId: String, private val vault: TokenVault = claudeVault(context, accountId)) {
    fun isSignedIn(): Boolean = !vault.readToken().isNullOrBlank()

    fun signOut() = vault.saveToken("")

    fun saveToken(token: String) = vault.saveToken(token)

    fun accessToken(): String? {
        val token = vault.readToken() ?: return null
        val isLegacyBrowserLogin = token.startsWith("{")
        if (!isLegacyBrowserLogin) return token
        signOut()
        return null
    }
}
