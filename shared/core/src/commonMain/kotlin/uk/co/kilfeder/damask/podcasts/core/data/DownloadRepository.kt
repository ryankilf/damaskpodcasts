package uk.co.kilfeder.damask.podcasts.core.data

import app.cash.sqldelight.coroutines.asFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.db.Download
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRecord
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.ShowId

/** This device's downloads (the `download` table). Files are the caller's; this keeps the rows. */
class DownloadRepository(private val db: DamaskDatabase) {

    fun all(): List<DownloadRecord> = db.downloadQueries.selectAll().executeAsList().map { it.toRecord() }

    /** [all], again whenever a download row changes, each read on [reads]. */
    fun observeAll(reads: CoroutineContext): Flow<List<DownloadRecord>> =
        db.downloadQueries.selectAll().asFlow().map { withContext(reads) { all() } }

    /** Queues a download, or upgrades one (an auto one becomes yours; a failed one is queued again). */
    fun request(key: EpisodeKey, origin: DownloadOrigin, mobileOk: Boolean, nowMs: Long) =
        db.downloadQueries.request(key.showId.value, key.guid, origin.name, Columns.bool(mobileOk), nowMs)

    fun markDone(key: EpisodeKey, origin: DownloadOrigin, path: String, bytes: Long, nowMs: Long) =
        db.downloadQueries.markDone(key.showId.value, key.guid, origin.name, nowMs, bytes, path)

    fun markFailed(key: EpisodeKey) = db.downloadQueries.markFailed(key.showId.value, key.guid)

    /** Keep: an auto download becomes one you chose, safe from auto download and auto delete. */
    fun keep(key: EpisodeKey) = db.downloadQueries.setOrigin(DownloadOrigin.CHOSEN.name, key.showId.value, key.guid)

    fun allowMobile(key: EpisodeKey, allowed: Boolean) =
        db.downloadQueries.allowMobile(Columns.bool(allowed), key.showId.value, key.guid)

    fun delete(key: EpisodeKey) = db.downloadQueries.delete(key.showId.value, key.guid)

    private fun Download.toRecord() = DownloadRecord(
        key = EpisodeKey(ShowId(show_id), guid),
        origin = Columns.downloadOrigin(origin) ?: DownloadOrigin.CHOSEN,
        state = Columns.downloadState(state),
        mobileOk = Columns.bool(mobile_ok),
        requestedAtMs = requested_at,
        completedAtMs = completed_at,
        bytes = bytes,
        path = path,
    )
}
