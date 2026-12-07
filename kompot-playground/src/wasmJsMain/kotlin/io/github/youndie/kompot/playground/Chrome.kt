package io.github.youndie.kompot.playground

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// THE PAGE'S OWN FURNITURE: what is drawn around the client, never inside it.
//
// The page reads in three steps — which body, what it says, which client reads it — and every pane is
// headed by its step's number. Numbers rather than three more grey labels: a stranger who knows where
// to start and where it ends has understood the page before reading a word of it.

/** A pane's heading: its step in the walk through the page, a title, and a line under it. */
@Composable
internal fun StepTitle(
    step: Int,
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                step.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (hint != null) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

// Drawn rather than typed: the font the page ships with has no arrow glyphs, and a missing glyph in a
// canvas renders as a box — on the one control that says "there is more here".
@Composable
internal fun Chevron(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Canvas(modifier.size(10.dp, 6.dp)) {
        val stroke = 1.6.dp.toPx()
        val path =
            Path().apply {
                moveTo(stroke, stroke)
                lineTo(size.width / 2, size.height - stroke)
                lineTo(size.width - stroke, stroke)
            }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun Dot(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(8.dp).background(color, CircleShape))
}
