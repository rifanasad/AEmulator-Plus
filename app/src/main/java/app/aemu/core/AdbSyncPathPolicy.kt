package app.aemu.core

import java.io.File

/** Resolves guest paths without allowing existing symlinks to escape an approved VM storage root. */
internal object AdbSyncPathPolicy {
    fun resolveUnder(root: File, relative: String): File {
        require(!relative.startsWith("/") && relative.split('/').none { it == ".." }) {
            "Invalid guest-relative path"
        }
        val canonicalRoot = root.canonicalFile
        val target = File(canonicalRoot, relative).canonicalFile
        val rootPath = canonicalRoot.path
        if (target.path != rootPath && !target.path.startsWith(rootPath + File.separator)) {
            throw SecurityException("ADB Sync path resolves outside VM storage")
        }
        return target
    }
}
