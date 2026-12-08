/* Added for AEmulator Plus, 2026-12-08. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.aemu.R
import app.aemu.core.PerfProfile

/**
 * Label of a performance profile on a library card: null means the machine's settings are a custom mix, and a card
 * without a profile shows no chip at all. The settings sheet has its own label helper for the chips of the profile
 * picker.
 */
@Composable
fun perfProfileLabel(mode: PerfProfile.Mode?): String? = when (mode) {
    PerfProfile.Mode.ECO -> stringResource(R.string.vs_perf_eco)
    PerfProfile.Mode.BALANCED -> stringResource(R.string.vs_perf_balanced)
    PerfProfile.Mode.TURBO -> stringResource(R.string.vs_perf_turbo)
    null -> null
}
