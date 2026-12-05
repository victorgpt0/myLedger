package com.finance.myledger.ui.common

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.finance.myledger.R
import com.finance.myledger.ui.theme.LedgerTheme

/** Page edge, gap between cards, padding inside a card. One rhythm for every screen. */
object Spacing {
    val page = 16.dp
    val between = 12.dp
    val card = 20.dp
}

/**
 * A ledger page: a raised surface with a hairline instead of a shadow. Every card in the app is
 * one of these, so padding and radius never drift.
 */
@Composable
fun LedgerCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(Spacing.card),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                } else Modifier
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, LedgerTheme.colors.hairline)
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/** Card title with an optional one-line explanation under it. */
@Composable
fun SectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * The accountant's double underline under a final total. The app's one signature detail: it
 * appears only under a closing figure (the balance, a period's net, a headline total).
 */
@Composable
fun DoubleRule(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Canvas(modifier.height(5.dp)) {
        val stroke = 1.dp.toPx()
        drawLine(color, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
        drawLine(color, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
    }
}

/**
 * A thin share bar for ranked lists: neutral by default, the accent (or a series colour) only on
 * the row that matters.
 */
@Composable
fun ShareBar(fraction: Float, modifier: Modifier = Modifier, color: Color = LedgerTheme.colors.chartNeutral) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(color, shape)
        )
    }
}

/** A small round status/series marker. */
@Composable
fun Dot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.width(size).height(size).background(color, RoundedCornerShape(50)))
}

/** Plex Mono paint for chart labels drawn on a Canvas: muted, 11sp, centered. */
@Composable
fun rememberChartLabelPaint(color: Color = LedgerTheme.colors.muted, textSizePx: Float): Paint {
    val context = LocalContext.current
    val typeface = remember {
        runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_mono_regular) }.getOrNull()
            ?: Typeface.MONOSPACE
    }
    return remember(color, textSizePx, typeface) {
        Paint().apply {
            this.color = color.toArgb()
            this.typeface = typeface
            textSize = textSizePx
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
    }
}
