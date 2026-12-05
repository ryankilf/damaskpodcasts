package uk.co.kilfeder.damask.podcasts.presentation.discover

import uk.co.kilfeder.damask.podcasts.core.feed.FeedProblem

/**
 * Why a feed couldn't be read, for the UI to put into words: core's [FeedProblem], one for one
 * (the UI can't see core). Shown on Discover's rows, a preview's page, Import's rows and Add a feed.
 */
enum class FeedProblemUi {
    GONE, BUSY, SERVER_TROUBLE, NEEDS_LOGIN, INSECURE_ONLY, SECURE_FAILED,
    TIMED_OUT, NO_CONNECTION, TOO_MANY_REDIRECTS, NOT_A_FEED, OTHER,
}

/** A problem as the UI names it; one with no reason (it shouldn't happen) is [FeedProblemUi.OTHER]. */
internal fun FeedProblem?.toUi(): FeedProblemUi = this?.let { FeedProblemUi.valueOf(it.name) } ?: FeedProblemUi.OTHER
