package dev.tornax.gokapi.text

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Text that is resolved in the system language at display time. ViewModels and the error mapping
 * produce [UiText] instead of `String`, so they stay free of `Context` and switch language live.
 */
sealed interface UiText {
    /** A string resource; args may themselves be [UiText]. */
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    /** Literal text that is never translated (file names, raw server messages …). */
    data class Raw(val text: String) : UiText

    /** Several texts joined with a space – used to compose multi-sentence explanations. */
    data class Join(val parts: List<UiText>) : UiText

    fun resolve(context: Context): String = when (this) {
        is Raw -> text
        is Join -> parts.joinToString(" ") { it.resolve(context) }
        is Res -> if (args.isEmpty()) {
            context.getString(id)
        } else {
            context.getString(id, *args.map { if (it is UiText) it.resolve(context) else it }.toTypedArray())
        }
    }

    companion object {
        fun res(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
        fun join(vararg parts: UiText): UiText = Join(parts.toList())
    }
}

@Composable
fun UiText.asString(): String = resolve(LocalContext.current)
