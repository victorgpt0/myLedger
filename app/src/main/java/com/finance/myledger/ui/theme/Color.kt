package com.finance.myledger.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Paper and ink. Every surface, border and text colour comes from one graphite ramp, so the
 * figures carry the meaning. One accent, a dark ledger-ink green, marks the primary action, the
 * selection and the one figure that matters on a screen. Semantic green/red only mean money
 * in / a loss, and are toned to sit inside the ramp.
 */

// Light ramp
internal val PaperBackground = Color(0xFFFAFAFA)
internal val PaperCard = Color(0xFFFFFFFF)
internal val PaperRaised = Color(0xFFF4F4F5)
internal val PaperRaisedHigh = Color(0xFFEDEDEE)
internal val PaperHairline = Color(0xFFEBEBEB) // primary text at ~8%
internal val InkPrimary = Color(0xFF171717)
internal val InkSecondary = Color(0xFF525252)
internal val InkMuted = Color(0xFF737373)
internal val AccentLight = Color(0xFF2F5D50)
internal val AccentLightContainer = Color(0xFFE7EFEB)
internal val AccentLightOnContainer = Color(0xFF173A30)

// Dark ramp
internal val NightDeepest = Color(0xFF0F0F10)
internal val NightBackground = Color(0xFF141415)
internal val NightCard = Color(0xFF19191B)
internal val NightRaised = Color(0xFF232325)
internal val NightRaisedHigh = Color(0xFF2A2A2D)
internal val NightHairline = Color(0xFF29292B) // primary text at ~8%
internal val ChalkPrimary = Color(0xFFEDEDED)
internal val ChalkSecondary = Color(0xFFA1A1A6)
internal val ChalkMuted = Color(0xFF85858B)
internal val AccentDark = Color(0xFF8DC4AF)
internal val AccentDarkContainer = Color(0xFF1D2B26)
internal val AccentDarkOnContainer = Color(0xFFCFE6DC)

/** Colours Material's scheme has no role for. Read through [LedgerTheme.colors]. */
@Immutable
data class LedgerColors(
    /** Money in, a good change. */
    val positive: Color,
    /** A loss, a bad change. Never plain spending: that is ordinary ink. */
    val negative: Color,
    /** Hairline borders and chart gridlines. */
    val hairline: Color,
    /** Muted text role: meta, captions, chart labels. */
    val muted: Color,
    /** Neutral chart fill for everything that isn't the highlighted value. */
    val chartNeutral: Color,
)

internal val LightLedgerColors = LedgerColors(
    positive = Color(0xFF15803D),
    negative = Color(0xFFDC2626),
    hairline = PaperHairline,
    muted = InkMuted,
    chartNeutral = Color(0xFFD4D4D6),
)

internal val DarkLedgerColors = LedgerColors(
    positive = Color(0xFF4CC38A),
    negative = Color(0xFFE5484D),
    hairline = NightHairline,
    muted = ChalkMuted,
    chartNeutral = Color(0xFF3A3A3E),
)

internal val LocalLedgerColors = staticCompositionLocalOf { LightLedgerColors }
