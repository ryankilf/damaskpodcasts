package uk.co.kilfeder.damask.podcasts.core.data

import java.io.File

/** The per-user app data directory for this OS: the database and downloads live in it. */
fun desktopDataDirectory(): File {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val home = File(System.getProperty("user.home"))
    return when {
        "mac" in os -> home.resolve("Library/Application Support/Damask")
        "win" in os -> File(System.getenv("APPDATA") ?: home.resolve("AppData/Roaming").path).resolve("Damask")
        else -> File(System.getenv("XDG_DATA_HOME") ?: home.resolve(".local/share").path).resolve("damask")
    }
}
