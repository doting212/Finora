package com.yehor.finora.designsystem.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Makes every `LocalHapticFeedback` call follow the system "Touch feedback" (vibrate on touch) toggle.
 *
 * The platform only partly honours that toggle: some feedback types and OEM builds vibrate anyway.
 * When the toggle is off, this swaps in a no-op [HapticFeedback], so no app haptic plays. The value is
 * observed live, so flipping the setting while the app is open takes effect at once.
 */
@Composable
fun SystemHaptics(content: @Composable () -> Unit) {
    val view = LocalView.current
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(view.isInEditMode || context.touchFeedbackEnabled()) }

    if (!view.isInEditMode) {
        DisposableEffect(context) {
            val resolver = context.contentResolver
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    enabled = context.touchFeedbackEnabled()
                }
            }
            resolver.registerContentObserver(Settings.System.getUriFor(HAPTIC_SETTING), false, observer)
            enabled = context.touchFeedbackEnabled()
            onDispose { resolver.unregisterContentObserver(observer) }
        }
    }

    // Always provide the local and swap only its value: branching around `content()` would give the
    // two cases different group keys, so flipping the setting would rebuild the whole app tree and
    // drop all remembered state (back stack, scroll, open sheets, typed input).
    val platform = LocalHapticFeedback.current
    CompositionLocalProvider(
        LocalHapticFeedback provides if (enabled) platform else NoHaptics,
        content = content,
    )
}

@Suppress("DEPRECATION") // Still the value the "Touch feedback" switch writes; no replacement API exposes it.
private const val HAPTIC_SETTING = Settings.System.HAPTIC_FEEDBACK_ENABLED

private fun Context.touchFeedbackEnabled(): Boolean =
    Settings.System.getInt(contentResolver, HAPTIC_SETTING, 1) != 0

private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}
