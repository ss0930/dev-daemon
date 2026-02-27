package com.squareup.dev.daemon.util

import java.io.File
import java.nio.file.Path

interface WorkingDirectoryExpander {
    fun expand(workingDir: String): File

    companion object {
        fun create(userHomePath: Path): WorkingDirectoryExpander = DefaultWorkingDirectoryExpander(userHomePath)
    }
}

internal class DefaultWorkingDirectoryExpander(
    private val userHomePath: Path,
) : WorkingDirectoryExpander {
    override fun expand(workingDir: String): File {
        return if (workingDir.startsWith("~")) {
            File(workingDir.replaceFirst("~", userHomePath.toString())).absoluteFile
        } else {
            File(workingDir).absoluteFile
        }
    }
}
