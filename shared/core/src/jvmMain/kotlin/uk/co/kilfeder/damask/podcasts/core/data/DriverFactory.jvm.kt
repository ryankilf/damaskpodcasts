package uk.co.kilfeder.damask.podcasts.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import java.io.File
import java.util.Properties

/** Opens (creating and migrating as needed) the desktop database at [file]. */
fun desktopDriverFactory(file: File = desktopDataDirectory().resolve(DATABASE_NAME)): DriverFactory =
    DriverFactory {
        file.parentFile?.mkdirs()
        JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}", Properties(), DamaskDatabase.Schema)
    }
