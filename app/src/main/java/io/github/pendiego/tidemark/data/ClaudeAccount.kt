package io.github.pendiego.tidemark.data

import android.content.Context

internal fun claudeVault(context: Context, accountId: String) = TokenVault(context, "token_vault_$accountId")

/** Claude sign-in of one account: the long-lived token pasted from `claude setup-token`. */
class ClaudeAccount(context: Context, accountId: String, private val vault: TokenVault = claudeVault(context, accountId)) {
    fun isSignedIn(): Boolean = !vault.readToken().isNullOrBlank()

    fun signOut() = vault.saveToken("")

    fun saveToken(token: String) = vault.saveToken(token)

    /** Empty when signed out. */
    fun accessToken(): String {
        val token = vault.readToken().orEmpty()
        if (!token.startsWith("{")) return token
        // JSON left by the removed browser sign-in; nothing can refresh it, so the account asks to reconnect.
        signOut()
        return ""
    }
}
