/* Added for AEmulator Plus, 2026-12-08: search over the library. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.aemu.R
import app.aemu.core.GuestImage
import java.util.Locale

/**
 * Text search over the library. Every word of the query must appear in one of the machine's labels (its name, Android
 * version, API, build id, skin, model or brand), so "miui 4.4" finds the MIUI 4.4 machines and "api 19" the KitKat ones.
 * Pure functions: the tests in `LibrarySearchTest` cover them without Compose.
 */
internal object LibrarySearch {
    /** The query as lowercase words; blanks are dropped, so an empty list means "no filter". */
    fun words(query: String): List<String> =
        query.trim().lowercase(Locale.ROOT).split(' ', '\t', '\n', '\r').filter { it.isNotEmpty() }

    fun matches(img: GuestImage, words: List<String>): Boolean {
        if (words.isEmpty()) return true
        val text = listOf(img.name, img.release, img.displayVersion, img.skin, img.model, img.buildId, img.brand)
            .joinToString("\n").lowercase(Locale.ROOT)
        return words.all { text.contains(it) }
    }

    /**
     * [rows] without the machines that do not match and without the folders that hold none of them. One pass: every
     * machine is matched exactly once (a query is re-evaluated on each keystroke, so the per-row string work is the
     * whole cost), and a folder survives when at least one of its children matched.
     */
    fun filterRows(rows: List<LibRow>, words: List<String>): List<LibRow> {
        if (words.isEmpty()) return rows
        val keep = BooleanArray(rows.size)
        val folders = HashSet<String>()
        for (i in rows.indices) {
            val row = rows[i]
            if (row is RomRow && matches(row.img, words)) {
                keep[i] = true
                row.folderId?.let(folders::add)
            }
        }
        return rows.filterIndexed { i, row -> keep[i] || (row is FolderRow && row.id in folders) }
    }

    /** What the 3D carousel shows: the same rule, applied to the images instead of the rows. */
    fun filterImages(images: List<GuestImage>, words: List<String>): List<GuestImage> =
        if (words.isEmpty()) images else images.filter { matches(it, words) }
}

/** The search box the library shows while the magnifier in the top bar is on; focuses itself when it appears. */
@Composable
internal fun LibrarySearchField(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).padding(vertical = 4.dp),
        singleLine = true,
        placeholder = { Text(stringResource(R.string.search_library)) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
        },
    )
}

/** Shown when the query matches no machine; [query] is the text the person typed, not the normalized words. */
@Composable
internal fun LibrarySearchEmpty(query: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(R.string.search_nothing, query.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}
