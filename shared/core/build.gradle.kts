// Feeds, DB, sync, rotation logic. NO UI dependencies (no Compose, no lifecycle).
import uk.co.kilfeder.damask.gradle.appIdentity

plugins {
    id("damask.kmp-library")
    alias(libs.plugins.sqldelight)
}

// The app's name and version (gradle.properties) as constants, for the user agent and the apps.
val identity = appIdentity
val generateAppIdentity = tasks.register("generateAppIdentity") {
    val out = layout.buildDirectory.dir("generated/appIdentity")
    inputs.property("name", identity.name)
    inputs.property("version", identity.versionName)
    outputs.dir(out)
    val name = identity.name
    val version = identity.versionName
    doLast {
        val file = out.get().file("uk/co/kilfeder/damask/podcasts/core/AppIdentity.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package uk.co.kilfeder.damask.podcasts.core
            |
            |/** Generated from gradle.properties (damask.name, damask.versionName). */
            |const val APP_NAME: String = "$name"
            |const val APP_VERSION: String = "$version"
            |""".trimMargin(),
        )
    }
}

kotlin {
    android {
        withHostTest {}
    }
    compilerOptions {
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }
    sourceSets {
        commonMain { kotlin.srcDir(generateAppIdentity) }
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutinesCore)
            implementation(libs.kotlinx.datetime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.ktor.client.core)
            implementation(libs.xmlutil.core)
            implementation(libs.okio)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.sqldelight.androidDriver)
            implementation(libs.ktor.client.okhttp)
        }
        jvmMain.dependencies {
            implementation(libs.sqldelight.sqliteDriver)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.nativeDriver)
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutinesTest)
        }
        getByName("jvmAndAndroidTest").dependencies {
            // Desktop tests and Android host tests both run on the JVM: the JDBC SQLite driver.
            implementation(libs.sqldelight.sqliteDriver)
        }
    }
}

sqldelight {
    databases {
        create("DamaskDatabase") {
            packageName.set("uk.co.kilfeder.damask.podcasts.core.db")
            // Android 12 (minSdk 31) ships SQLite 3.32; don't use newer syntax.
            dialect(libs.sqldelight.dialect)
            // Every released schema is snapshotted here and migrations are verified against it.
            // After changing the schema: add migrations/<n>.sqm, then run
            // `./gradlew :shared:core:generateCommonMainDamaskDatabaseSchema` on its own.
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
        }
    }
}

// Opt-in network smoke test: -Pdamask.opml=<path> (see RealOpmlSmokeTest).
val smokeOpml = providers.gradleProperty("damask.opml").map { rootProject.file(it).absolutePath }
tasks.withType<Test>().configureEach {
    smokeOpml.orNull?.let { systemProperty("damask.opml", it) }
}
