/* Added for AEmulator Plus, 2026-12-14: the library can now tell a paused machine from a running one. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.aemu.R

/** What the corner of a machine's card says about it. */
enum class VmBadge { NONE, RUNNING, PAUSED }

/**
 * [active] comes from the slot registry (the machine's process is alive), [paused] from [app.aemu.core.PauseRegistry]
 * (its guest is SIGSTOPed). A paused machine is still alive, so paused wins over running; a stopped machine shows
 * nothing at all.
 */
fun vmBadge(active: Boolean, paused: Boolean): VmBadge = when {
    !active -> VmBadge.NONE
    paused -> VmBadge.PAUSED
    else -> VmBadge.RUNNING
}

/** The green "running" dot, or a blue pause badge for a machine that is frozen and costs no CPU. */
@Composable
fun VmStatusBadge(badge: VmBadge, modifier: Modifier = Modifier) {
    when (badge) {
        VmBadge.NONE -> Unit
        VmBadge.RUNNING -> Box(modifier.size(10.dp).background(Color(0xFF4CAF50), CircleShape))
        VmBadge.PAUSED -> Surface(shape = CircleShape, color = Color(0xFF1565C0), contentColor = Color.White, modifier = modifier) {
            Icon(Icons.Rounded.Pause, stringResource(R.string.vm_paused), modifier = Modifier.size(18.dp).padding(3.dp))
        }
    }
}
