package com.karan.anuj.core.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The phone's own fingerprint or screen-lock prompt, handed down from the
 * app to the screens that guard something (a locked note), which must not
 * depend on the security module themselves.
 *
 * @property available false when the phone has no screen lock, so there is nothing to check against
 * @property ask shows the prompt; its answer is true once the person is let in
 */
class Unlocker(val available: Boolean, val ask: (onAnswer: (Boolean) -> Unit) -> Unit)

/** Null where nothing provides the prompt (a preview, a test): then nothing can be locked. */
val LocalUnlock = staticCompositionLocalOf<Unlocker?> { null }
