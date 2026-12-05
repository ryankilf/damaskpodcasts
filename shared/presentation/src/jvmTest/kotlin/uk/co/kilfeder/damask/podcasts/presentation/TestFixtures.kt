package uk.co.kilfeder.damask.podcasts.presentation

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import java.io.File
import kotlin.test.assertTrue

/** The clock's start in tests that run the app's graph: a fixed day in 2026. */
const val START_MS = 1_790_000_000_000L

private const val AWAIT_MS = 10_000L
private const val POLL_MS = 20L

/** Waits for [check], which the graph's background work makes true, then asserts it. */
suspend fun awaitThat(message: String, check: () -> Boolean) {
    withTimeout(AWAIT_MS) { while (!check()) delay(POLL_MS) }
    assertTrue(check(), message)
}

/** A database file that doesn't exist yet, for a graph to create; delete it after the test. */
fun tempDatabaseFile(name: String): File = File.createTempFile("damask-$name", ".db").also { it.delete() }

/** A genre and a show in it, feed at `https://<show>.example/feed`. */
fun DamaskDatabase.seedShow(show: String, category: String) {
    categoryQueries.upsert(category, category, is_system = 0, deleted = 0, hlc = 1)
    val url = "https://$show.example/feed"
    showQueries.upsert(show, url, url, category, null, null, 10, 1, 1)
}
