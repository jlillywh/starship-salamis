package com.lillywhite.gravityrun.core

import java.io.File

/** The shipped arena files, read straight from src/main/assets for JVM tests. */
object Arenas {
    val dir: File = listOf("src/main/assets/arenas", "app/src/main/assets/arenas").map(::File).first { it.isDirectory }
    val files: List<File> get() = dir.listFiles { f -> f.name.endsWith(".arena") }!!.sortedBy { it.name }
    fun all(): List<Arena> = files.map { ArenaFile.parse(it.readText()) }
    fun named(name: String): Arena = all().first { it.name == name }
}
