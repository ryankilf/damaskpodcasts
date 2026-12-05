package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.discover.FeedProblemUi
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_busy
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_gone
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_insecure_only
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_needs_login
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_no_connection
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_not_a_feed
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_other
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_secure_failed
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_server_trouble
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_timed_out
import uk.co.kilfeder.damask.podcasts.ui.resources.feed_problem_too_many_redirects

/** Why a feed couldn't be read, in words, everywhere it's said (Discover, a preview, Import, Add a feed). */
@Composable
internal fun feedProblemText(problem: FeedProblemUi): String = stringResource(problem.words)

private val FeedProblemUi.words: StringResource
    get() = when (this) {
        FeedProblemUi.GONE -> Res.string.feed_problem_gone
        FeedProblemUi.BUSY -> Res.string.feed_problem_busy
        FeedProblemUi.SERVER_TROUBLE -> Res.string.feed_problem_server_trouble
        FeedProblemUi.NEEDS_LOGIN -> Res.string.feed_problem_needs_login
        FeedProblemUi.INSECURE_ONLY -> Res.string.feed_problem_insecure_only
        FeedProblemUi.SECURE_FAILED -> Res.string.feed_problem_secure_failed
        FeedProblemUi.TIMED_OUT -> Res.string.feed_problem_timed_out
        FeedProblemUi.NO_CONNECTION -> Res.string.feed_problem_no_connection
        FeedProblemUi.TOO_MANY_REDIRECTS -> Res.string.feed_problem_too_many_redirects
        FeedProblemUi.NOT_A_FEED -> Res.string.feed_problem_not_a_feed
        FeedProblemUi.OTHER -> Res.string.feed_problem_other
    }
