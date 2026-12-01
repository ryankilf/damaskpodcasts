package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerLayoutTest {
    private val tall = Sizes.PlayerStackMinHeight
    private val short = Sizes.PlayerStackMinHeight - Spacing.Space1
    private val narrow = Sizes.NotesBesideMinWidth - Spacing.Space1
    private val wide = Sizes.NotesBesideMinWidth

    @Test
    fun narrowAndTallStacks() = assertEquals(PlayerLayout.STACKED, playerLayout(narrow, tall))

    @Test
    fun wideAndTallPutsTheNotesBeside() = assertEquals(PlayerLayout.NOTES_BESIDE, playerLayout(wide, tall))

    @Test
    fun shortIsTheShowNotesView() = assertEquals(PlayerLayout.LANDSCAPE, playerLayout(narrow, short))

    @Test
    fun shortWinsOverWide() = assertEquals(PlayerLayout.LANDSCAPE, playerLayout(wide, short))
}
