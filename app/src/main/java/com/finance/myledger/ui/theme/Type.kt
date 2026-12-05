package com.finance.myledger.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.finance.myledger.R

/*
 * IBM Plex Sans for the interface, Plex Mono for meta (times, codes, chart labels).
 * Two weights, 400 and 500: hierarchy comes from size and colour. Every style uses tabular
 * figures so amounts line up in a column. Fonts: SIL OFL 1.1, see assets/licenses/.
 */

val PlexSans = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
)

val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

private const val TABULAR = "tnum"

private fun sans(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) = TextStyle(
    fontFamily = PlexSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
    fontFeatureSettings = TABULAR,
)

val Typography = Typography(
    displayLarge = sans(40, 44, FontWeight.Normal, -0.02),
    displayMedium = sans(36, 40, FontWeight.Normal, -0.01),
    displaySmall = sans(32, 36),
    headlineLarge = sans(28, 34),
    headlineMedium = sans(24, 30),
    headlineSmall = sans(22, 28),
    titleLarge = sans(20, 28, FontWeight.Medium),
    titleMedium = sans(16, 24, FontWeight.Medium),
    titleSmall = sans(14, 20, FontWeight.Medium),
    bodyLarge = sans(16, 24),
    bodyMedium = sans(14, 20),
    bodySmall = sans(13, 18),
    labelLarge = sans(14, 20, FontWeight.Medium),
    labelMedium = sans(12, 16, FontWeight.Medium),
    labelSmall = sans(12, 16),
)

/** Mono meta line: dates, times, counts and fees under a row. */
val MetaStyle = TextStyle(
    fontFamily = PlexMono,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = TABULAR,
)
