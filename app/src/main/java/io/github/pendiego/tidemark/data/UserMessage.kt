package io.github.pendiego.tidemark.data

import android.content.Context
import androidx.annotation.StringRes
import java.io.IOException

/** Failure whose user-facing text is a string resource, resolved in the current app language where it is shown. */
open class UserMessageException(@StringRes val messageRes: Int, vararg val formatArgs: Any) : IOException()

/** Resource-backed text for [UserMessageException]; anything else (network, parsing) shows [fallback]. */
fun Throwable.userMessage(context: Context, @StringRes fallback: Int, vararg args: Any): String =
    (this as? UserMessageException)?.let { context.getString(it.messageRes, *it.formatArgs) }
        ?: context.getString(fallback, *args)
