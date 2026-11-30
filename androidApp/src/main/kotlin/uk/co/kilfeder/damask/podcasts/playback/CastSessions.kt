package uk.co.kilfeder.damask.podcasts.playback

import android.content.Context
import androidx.core.content.ContextCompat
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uk.co.kilfeder.damask.podcasts.R
import uk.co.kilfeder.damask.podcasts.presentation.playback.CastTarget

/**
 * Where the audio is going, from the Cast SDK's sessions: connecting to a device, casting to it,
 * or (null) here. Stays null for good without Google Play services. Main thread only.
 */
internal class CastSessions(private val context: Context) {
    private val _target = MutableStateFlow<CastTarget?>(null)
    val target: StateFlow<CastTarget?> = _target.asStateFlow()

    init {
        runCatching {
            CastContext.getSharedInstance(context, ContextCompat.getMainExecutor(context))
                .addOnSuccessListener { cast ->
                    val sessions = cast.sessionManager
                    sessions.addSessionManagerListener(Listener(), CastSession::class.java)
                    sessions.currentCastSession?.takeIf { it.isConnected }?.let { _target.value = targetOf(it, false) }
                }
        }
    }

    private fun targetOf(session: CastSession, connecting: Boolean) = CastTarget(
        device = session.castDevice?.friendlyName?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.cast_device_unnamed),
        connecting = connecting,
    )

    private inner class Listener : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) = set(targetOf(session, connecting = true))

        override fun onSessionResuming(session: CastSession, sessionId: String) =
            set(targetOf(session, connecting = true))

        override fun onSessionStarted(session: CastSession, sessionId: String) =
            set(targetOf(session, connecting = false))

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) =
            set(targetOf(session, connecting = false))

        override fun onSessionStartFailed(session: CastSession, error: Int) = set(null)

        override fun onSessionResumeFailed(session: CastSession, error: Int) = set(null)

        override fun onSessionSuspended(session: CastSession, reason: Int) = set(null)

        override fun onSessionEnded(session: CastSession, error: Int) = set(null)

        override fun onSessionEnding(session: CastSession) = Unit
    }

    private fun set(target: CastTarget?) {
        _target.value = target
    }
}
