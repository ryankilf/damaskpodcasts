package uk.co.kilfeder.damask.podcasts.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.app.MediaRouteControllerDialog
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.framework.CastContext

/**
 * Cast devices through the Cast SDK's selector (the app's receiver) and the system's route
 * dialogs. The button itself is ours, drawn to the design. Devices are looked for only while the
 * button is on screen. Without Google Play services there's no selector, so no button.
 */
@Composable
internal actual fun CastPickerHost(content: @Composable (CastPicker?) -> Unit) {
    val context = LocalContext.current
    var selector by remember { mutableStateOf<MediaRouteSelector?>(null) }
    DisposableEffect(context) {
        var live = true
        runCatching {
            CastContext.getSharedInstance(context, ContextCompat.getMainExecutor(context))
                .addOnSuccessListener { cast -> if (live) selector = cast.mergedSelector }
        }
        onDispose { live = false }
    }
    content(selector?.let { rememberCastPicker(context, it) })
}

@Composable
private fun rememberCastPicker(context: Context, selector: MediaRouteSelector): CastPicker {
    val router = remember(context) { MediaRouter.getInstance(context) }
    var around by remember(router, selector) { mutableStateOf(router.hasCastDevice(selector)) }
    DisposableEffect(router, selector) {
        val callback = object : MediaRouter.Callback() {
            override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh(router)

            override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh(router)

            override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh(router)

            private fun refresh(router: MediaRouter) {
                around = router.hasCastDevice(selector)
            }
        }
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        onDispose { router.removeCallback(callback) }
    }
    return CastPicker(devicesAround = around) { showPicker(context, router, selector) }
}

private fun MediaRouter.hasCastDevice(selector: MediaRouteSelector): Boolean =
    !selector.isEmpty && isRouteAvailable(selector, MediaRouter.AVAILABILITY_FLAG_IGNORE_DEFAULT_ROUTE)

/** Choosing a device, or, while casting to one, changing or stopping it (Media3's dialog theme). */
private fun showPicker(context: Context, router: MediaRouter, selector: MediaRouteSelector) {
    val theme = androidx.media3.cast.R.style.AppThemeDialog
    val route = router.selectedRoute
    if (!route.isDefaultOrBluetooth && route.matchesSelector(selector)) {
        MediaRouteControllerDialog(context, theme).show()
    } else {
        MediaRouteChooserDialog(context, theme).apply { routeSelector = selector }.show()
    }
}
