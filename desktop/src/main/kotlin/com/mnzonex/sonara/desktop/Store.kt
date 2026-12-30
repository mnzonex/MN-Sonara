package com.mnzonex.sonara.desktop

import java.nio.file.*
import java.util.Properties
import java.util.prefs.Preferences

/** %APPDATA% lives outside the install folder, so updates never touch it. */
internal fun sonaraData(): Path = Path.of(
    System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: System.getProperty("user.home"),
    "MN ZONEX Dev", "MN Sonara"
).also { Files.createDirectories(it) }

/** File store without the registry's size limits. Copies the old preferences on first run. */
internal class Store {
    private val file = sonaraData().resolve("library.properties")
    private val data = Properties()

    init {
        if (Files.exists(file)) Files.newInputStream(file).use { data.load(it) }
        else {
            val old = Preferences.userRoot().node("com/mnzonex/sonara/desktop")
            old.keys().forEach { data.setProperty(it, old.get(it, "")) }
            save()
        }
    }

    @Synchronized private fun save() {
        val temp = file.resolveSibling("library.tmp")
        Files.newOutputStream(temp).use { data.store(it, null) }
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
    }

    fun get(key: String, fallback: String?): String? = data.getProperty(key) ?: fallback
    fun text(key: String): String = data.getProperty(key) ?: ""
    @Synchronized fun put(key: String, value: String) { if (data.setProperty(key, value) != value) save() }
    @Synchronized fun remove(key: String) { data.remove(key); save() }
    fun keys(): List<String> = data.stringPropertyNames().sorted()
}
