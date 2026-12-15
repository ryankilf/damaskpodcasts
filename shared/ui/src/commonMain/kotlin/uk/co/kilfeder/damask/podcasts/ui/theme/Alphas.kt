package uk.co.kilfeder.damask.podcasts.ui.theme

/**
 * Every see-through amount in the app, by what it's for. Like spacing and sizes, alphas live
 * here only: a component never writes its own.
 */
object Alphas {
    /** Material's disabled content: an episode that can't play offline, a row that needn't be chosen. */
    const val Disabled = 0.38f

    /** Artwork that steps back (a played row's cover). */
    const val Dimmed = 0.5f

    /** Secondary text on a filled button (the time on the show's Play). */
    const val OnButtonSecondary = 0.8f

    /** A list fading while it refreshes. */
    const val Refreshing = 0.6f

    /** The unfilled part of a download's ring. */
    const val RingTrack = 0.25f

    /** The edge drawn round artwork. */
    const val ArtworkEdge = 0.16f

    /** The damask pattern: on buttons by default, lighter on the empty-state tile and lighter still on skeletons. */
    const val Pattern = 0.16f
    const val PanelPattern = 0.14f
    const val SkeletonPattern = 0.10f

    /** How far video dims while its controls show, so they read on any picture. */
    const val VideoDim = 0.5f

    /** How dark the extra fade behind full screen's bottom controls gets. */
    const val VideoFade = 0.6f

    /** The cast icon's faintest while it pulses, connecting. */
    const val CastPulseMin = 0.3f

    /** How much of its genre colour a Genres row is tinted with (design hand-off › GenreListPane). */
    const val GenreRowTint = 0.45f

    /** How much of primary-container the In progress panel's wash takes; the rest is the page. */
    const val PanelWash = 0.4f

    /** How far a play button's pattern moves from its fill towards its content colour. */
    const val DamaskTone = 0.09f

    /** Gentler under words (Resume / Play), so the text stays easy to read. */
    const val DamaskToneUnderText = 0.04f

    /** How strongly artwork's ambient glow shows behind it (Now Playing, the latest show on import). */
    const val AmbientGlow = 0.9f

    /**
     * Each cover further back in a stack is this much more shaded, so it recedes (and a white
     * cover behind still shows).
     */
    const val CoverStackShade = 0.18f
}
