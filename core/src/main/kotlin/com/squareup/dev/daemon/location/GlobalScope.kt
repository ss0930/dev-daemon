package com.squareup.dev.daemon.location

import java.nio.file.FileSystems
import java.nio.file.Path

data class GlobalScope(val root: Path, val user: String) {
    val userHomePath: Path by lazy {
        root.resolve("Users").resolve(user)
    }

    companion object {
        fun fromEnv(): GlobalScope {
            return GlobalScope(
                root = FileSystems.getDefault().getPath("/"),
                user = System.getenv("USER"),
            )
        }
    }
}
