package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.file.Files

class AdbSyncPathPolicyTest {
    @Test fun allowsNormalPathsInsideStorageRoot() {
        val root = Files.createTempDirectory("adb-sync-root").toFile()
        val resolved = AdbSyncPathPolicy.resolveUnder(root, "data/local/tmp/app.apk")
        assertEquals(root.canonicalPath + "/data/local/tmp/app.apk", resolved.path)
    }

    @Test fun resolvesInternalSymlinksButRejectsEscapingSymlinks() {
        val parent = Files.createTempDirectory("adb-sync-parent")
        val root = Files.createDirectory(parent.resolve("root"))
        val outside = Files.createDirectory(parent.resolve("outside"))
        Files.createDirectory(root.resolve("data"))
        Files.createSymbolicLink(root.resolve("inside-link"), root.resolve("data"))
        assertEquals(root.resolve("data/file.txt").toFile().canonicalPath,
            AdbSyncPathPolicy.resolveUnder(root.toFile(), "inside-link/file.txt").path)

        Files.createSymbolicLink(root.resolve("escape"), outside)
        assertThrows(SecurityException::class.java) {
            AdbSyncPathPolicy.resolveUnder(root.toFile(), "escape/file.txt")
        }
    }

    @Test fun rejectsParentTraversalBeforeFilesystemResolution() {
        val root = Files.createTempDirectory("adb-sync-root").toFile()
        assertThrows(IllegalArgumentException::class.java) {
            AdbSyncPathPolicy.resolveUnder(root, "../outside.txt")
        }
    }
}
