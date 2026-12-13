/* Added for AEmulator Plus, 2026-12-08: search over the library. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import app.aemu.core.Engine
import app.aemu.core.GuestImage
import app.aemu.core.VmSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchTest {
    private fun machine(
        name: String,
        release: String = "4.4",
        api: Int = 19,
        brand: String = "Xiaomi",
        model: String = "MI 2",
        skin: String = "MIUI 5",
        buildId: String = "",
    ) = GuestImage(
        id = name, name = name, release = release, api = api, brand = brand, model = model, skin = skin,
        engine = Engine.KK, bootclasspath = "", exports = emptyMap(), dirs = emptyList(), services = emptyList(),
        sdcardPath = "", settings = VmSettings(), createdAt = 0, buildId = buildId,
    )

    @Test fun wordsAreLowercaseAndBlankFree() {
        assertEquals(emptyList<String>(), LibrarySearch.words("   "))
        assertEquals(listOf("miui", "4.4"), LibrarySearch.words("  MIUI   4.4 "))
        assertEquals(listOf("a", "b", "c"), LibrarySearch.words("a\tb\nc"))
    }

    @Test fun emptyQueryMatchesEverything() {
        assertTrue(LibrarySearch.matches(machine("KitKat"), emptyList()))
        val rows = listOf<LibRow>(RomRow(machine("KitKat"), folderId = null))
        // no query: the arrangement is handed back untouched, so nothing is recomputed or reordered
        assertEquals(rows, LibrarySearch.filterRows(rows, emptyList()))
        assertTrue(LibrarySearch.filterRows(emptyList(), LibrarySearch.words("kitkat")).isEmpty())
    }

    @Test fun everyLabelIsSearchable() {
        val img = machine("Xiaomi MI 2", release = "4.4.4", api = 19, brand = "Xiaomi", model = "MI 2", skin = "MIUI 5", buildId = "KOT49H")
        for (query in listOf("xiaomi", "4.4", "api 19", "mi 2", "miui", "kot49h", "android 4.4.4")) {
            assertTrue("query $query", LibrarySearch.matches(img, LibrarySearch.words(query)))
        }
        assertFalse(LibrarySearch.matches(img, LibrarySearch.words("nexus")))
    }

    @Test fun everyWordMustAppear() {
        val img = machine("MIUI KitKat", release = "4.4", skin = "MIUI 5")
        assertTrue(LibrarySearch.matches(img, LibrarySearch.words("miui 4.4")))
        assertFalse(LibrarySearch.matches(img, LibrarySearch.words("miui 5.0")))
    }

    @Test fun filterRowsDropsMachinesAndEmptiedFolders() {
        val kitkat = machine("KitKat")
        val froyo = machine("Froyo", release = "2.2", api = 8)
        val rows = listOf(
            FolderRow("folder:old", LibFolder("Old", open = true, roms = listOf(froyo.id))),
            RomRow(froyo, folderId = "folder:old"),
            RomRow(kitkat, folderId = null),
        )
        val words = LibrarySearch.words("kitkat")
        // only KitKat matches, so the folder that held Froyo disappears with it
        assertEquals(listOf<LibRow>(RomRow(kitkat, folderId = null)), LibrarySearch.filterRows(rows, words))
        // Froyo matches inside its folder: the folder header stays, KitKat goes
        assertEquals(listOf<LibRow>(rows[0], rows[1]), LibrarySearch.filterRows(rows, LibrarySearch.words("froyo")))
        assertEquals(emptyList<LibRow>(), LibrarySearch.filterRows(rows, LibrarySearch.words("gingerbread")))
    }

    @Test fun filterImagesKeepsOrder() {
        val a = machine("A")
        val b = machine("B", skin = "AOSP")
        val images = listOf(a, b)
        assertEquals(images, LibrarySearch.filterImages(images, emptyList()))
        assertEquals(listOf(b), LibrarySearch.filterImages(images, LibrarySearch.words("aosp")))
    }
}
