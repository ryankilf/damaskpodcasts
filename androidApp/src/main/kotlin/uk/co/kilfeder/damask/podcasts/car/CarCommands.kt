package uk.co.kilfeder.damask.podcasts.car

import uk.co.kilfeder.damask.podcasts.presentation.playback.Speeds
import uk.co.kilfeder.damask.podcasts.presentation.format.Numbers
import uk.co.kilfeder.damask.podcasts.ui.platform.PlatformText
import uk.co.kilfeder.damask.podcasts.ui.platform.textNow
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand
import uk.co.kilfeder.damask.podcasts.R

/**
 * The buttons beside play and pause (design: Playback and browse actions): back 10 s and forward
 * 30 s first, because on a narrow screen the car shows only as many as fit; then Speed and Mark
 * played. Not on list rows: a bare icon there didn't say what it did. Icons are Media3's own,
 * which the car tints.
 */
@OptIn(UnstableApi::class)
internal object CarCommands {
    const val MARK_PLAYED = "uk.co.kilfeder.damask.MARK_PLAYED"
    const val SPEED = "uk.co.kilfeder.damask.SPEED"

    val markPlayed = SessionCommand(MARK_PLAYED, Bundle.EMPTY)
    val speed = SessionCommand(SPEED, Bundle.EMPTY)

    fun buttons(context: Context, speed: Float): List<CommandButton> = listOf(
        CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10)
            .setPlayerCommand(Player.COMMAND_SEEK_BACK)
            .setDisplayName(PlatformText.SKIP_BACK.textNow())
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30)
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName(PlatformText.SKIP_FORWARD.textNow())
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
        CommandButton.Builder(speedIcon(speed))
            .setSessionCommand(this.speed)
            .setDisplayName(context.getString(R.string.car_speed, Numbers.speed(speed)))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build(),
        markPlayedButton(),
    )

    /** Mark played on the playback screen: the episode playing; the car moves on to the next. */
    private fun markPlayedButton(): CommandButton =
        CommandButton.Builder(CommandButton.ICON_CHECK_CIRCLE_UNFILLED)
            .setSessionCommand(markPlayed)
            .setDisplayName(PlatformText.MARK_PLAYED.textNow())
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    /** One icon per step of the car's [Speeds], in the same order. */
    private fun speedIcon(speed: Float): Int = SPEED_ICONS[Speeds.CAR.stepOf(speed)]

    private val SPEED_ICONS = listOf(
        CommandButton.ICON_PLAYBACK_SPEED_1_0,
        CommandButton.ICON_PLAYBACK_SPEED_1_2,
        CommandButton.ICON_PLAYBACK_SPEED_1_5,
    )
}
