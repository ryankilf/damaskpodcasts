package uk.co.kilfeder.damask.podcasts.presentation.downloads

import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadPolicy

/** This device's download settings: the rules' policy, and how offline lists look. */
internal data class DownloadSettings(
    val policy: DownloadPolicy = DownloadPolicy(),
    /** Offline, hide episodes that can't play instead of dimming them. */
    val hideUnplayable: Boolean = false,
)

/** How [DownloadSettings] is kept in `app_setting`: one key per value, "never" for an off rule. */
internal object DownloadSettingsKeys {
    private const val AUTO = "dl_auto"
    private const val AUTO_COUNT = "dl_auto_count"
    private const val AUTO_LIMIT = "dl_auto_limit_bytes"
    private const val AUTO_MOBILE = "dl_auto_mobile"
    private const val AFTER_PLAYED = "dl_delete_after_played_days"
    private const val UNPLAYED = "dl_delete_unplayed_days"
    private const val ASK_MOBILE = "dl_ask_mobile"
    private const val ROAMING = "dl_roaming"
    private const val HIDE = "dl_hide_unplayable"
    private const val NEVER = "never"

    fun read(map: Map<String, String>): DownloadSettings {
        val defaults = DownloadPolicy()
        fun flag(key: String, default: Boolean) = map[key]?.toBooleanStrictOrNull() ?: default
        fun days(key: String, default: Int?) = when (val raw = map[key]) {
            null -> default
            NEVER -> null
            else -> raw.toIntOrNull() ?: default
        }
        return DownloadSettings(
            policy = DownloadPolicy(
                autoDownload = flag(AUTO, defaults.autoDownload),
                autoCount = map[AUTO_COUNT]?.toIntOrNull() ?: defaults.autoCount,
                autoLimitBytes = map[AUTO_LIMIT]?.toLongOrNull() ?: defaults.autoLimitBytes,
                autoOnMobile = flag(AUTO_MOBILE, defaults.autoOnMobile),
                deleteAfterPlayedDays = days(AFTER_PLAYED, defaults.deleteAfterPlayedDays),
                deleteUnplayedAfterDays = days(UNPLAYED, defaults.deleteUnplayedAfterDays),
                askBeforeMobile = flag(ASK_MOBILE, defaults.askBeforeMobile),
                allowRoaming = flag(ROAMING, defaults.allowRoaming),
            ),
            hideUnplayable = flag(HIDE, false),
        )
    }

    fun write(value: DownloadSettings): Map<String, String> = with(value.policy) {
        mapOf(
            AUTO to autoDownload.toString(),
            AUTO_COUNT to autoCount.toString(),
            AUTO_LIMIT to autoLimitBytes.toString(),
            AUTO_MOBILE to autoOnMobile.toString(),
            AFTER_PLAYED to (deleteAfterPlayedDays?.toString() ?: NEVER),
            UNPLAYED to (deleteUnplayedAfterDays?.toString() ?: NEVER),
            ASK_MOBILE to askBeforeMobile.toString(),
            ROAMING to allowRoaming.toString(),
            HIDE to value.hideUnplayable.toString(),
        )
    }
}
