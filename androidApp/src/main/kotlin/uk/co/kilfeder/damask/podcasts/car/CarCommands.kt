package uk.co.kilfeder.damask.podcasts.car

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
 * played. Mark played is also on episode rows. Icons are Media3's own, which the car tints.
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
            .setDisplayName(context.getString(R.string.playback_skip_back))
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30)
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName(context.getString(R.string.playback_skip_forward))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
        CommandButton.Builder(speedIcon(speed))
            .setSessionCommand(this.speed)
            .setDisplayName(context.getString(R.string.car_speed, speedText(speed)))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build(),
        markPlayedButton(context, CommandButton.SLOT_OVERFLOW),
    )

    /**
     * Mark played, on the playback screen and on episode rows. Its icon is also given as an
     * address: a car reads a row action's icon only that way (without it, the car's media
     * player crashed reading Damask's row actions).
     */
    fun markPlayedButton(context: Context, slot: Int = CommandButton.SLOT_OVERFLOW): CommandButton =
        CommandButton.Builder(CommandButton.ICON_CHECK_CIRCLE_UNFILLED)
            .setIconUri(context.drawableUri(R.drawable.ic_car_mark_played))
            .setSessionCommand(markPlayed)
            .setDisplayName(context.getString(R.string.car_mark_played))
            .setSlots(slot)
            .build()

    private fun speedIcon(speed: Float): Int = when {
        speed >= SPEED_1_5 -> CommandButton.ICON_PLAYBACK_SPEED_1_5
        speed >= SPEED_1_2 -> CommandButton.ICON_PLAYBACK_SPEED_1_2
        else -> CommandButton.ICON_PLAYBACK_SPEED_1_0
    }

    private fun speedText(speed: Float): String =
        if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()

    private const val SPEED_1_5 = 1.5f
    private const val SPEED_1_2 = 1.2f
}
