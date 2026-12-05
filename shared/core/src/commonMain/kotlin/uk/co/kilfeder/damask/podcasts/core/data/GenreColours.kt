package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.model.GenreColour

/**
 * A genre gets its colour once it has a show: every genre in use with no colour gets the
 * least-used one, so colours only repeat past 16 genres (ties go in palette order). Called by
 * every write that can put a show into a genre (subscribing, moving a show), inside its
 * transaction, so no caller can forget it; and at start-up for anything synced in.
 */
internal fun DamaskDatabase.assignMissingColours(clock: DeviceClock) = transaction {
    val used = usedColours().toMutableList()
    categoryQueries.selectNeedingColour().executeAsList().forEach { id ->
        val pick = GenreColour.leastUsed(used)
        categoryQueries.setColour(pick.storedName, clock.issue().value, id)
        used += pick
    }
}

internal fun DamaskDatabase.usedColours(): List<GenreColour> =
    categoryQueries.selectUsedColours().executeAsList().mapNotNull { GenreColour.fromStored(it) }
