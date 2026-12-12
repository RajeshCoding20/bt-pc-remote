package com.btpcremote.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay

/**
 * Hold to repeat: a tap sends [action] once (through onClick, so screen
 * readers work too); holding repeats it every [everyMs] after [afterMs],
 * plus the one on release, like holding a key. The repeats only depend on
 * the press state, so a press that gets cancelled (finger slides off, the
 * tab scrolls) just stops; it can't affect the next tap.
 *
 * Returns the interaction source to give the button, and its onClick.
 */
@Composable
fun rememberRepeatOnHold(
    afterMs: Long = 400L,
    everyMs: Long = 120L,
    action: () -> Unit
): Pair<MutableInteractionSource, () -> Unit> {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        delay(afterMs)
        while (true) {
            currentAction()
            delay(everyMs)
        }
    }
    return interaction to { currentAction() }
}
