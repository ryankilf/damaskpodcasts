package uk.co.kilfeder.damask.podcasts.core.rotation

import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.Hlc

/**
 * The orderings every list shares (spec › Ordering rules), written once: in-progress episodes
 * most recently played first, and groups least recently played first.
 */

/** In progress, the one you were just listening to first. */
internal val recentlyPlayedFirst: Comparator<Episode> = compareByDescending { it.position?.hlc }

/** LRP: least recently listened first, never listened first of all (spec › Core concepts). */
internal fun <T> leastRecentlyListened(lastListened: (T) -> Hlc?): Comparator<T> =
    compareBy(nullsFirst()) { lastListened(it) }

/**
 * What a show's big button plays, from its episodes in the show's [ordered] list: the in-progress
 * one you played most recently, or else the first unplayed one.
 */
fun Rotation.nextUpIn(ordered: List<Episode>): Episode? =
    ordered.filter(::isInProgress).minWithOrNull(recentlyPlayedFirst) ?: ordered.firstOrNull { !it.isPlayed }
