package app.sleepingbreaths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/** Every count as a dot, against the vet's limit. The scale starts at 0 so small changes don't look alarming. */
@Composable
fun Chart(readings: List<Reading>, limit: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val language = LocalConfiguration.current.locales[0]
    val points = readings.sortedBy { it.at }
    val limitText = stringResource(R.string.chart_limit, limit)
    val summary = if (points.isEmpty()) stringResource(R.string.chart_empty) else
        pluralStringResource(R.plurals.chart_summary, points.size, points.size, points.minOf { it.perMinute }, points.maxOf { it.perMinute })
    val first = points.firstOrNull()?.let { dayText(it.at, weekday = false) }
    val last = points.lastOrNull()?.let { dayText(it.at, weekday = false) }

    Box(modifier.height(188.dp).clearAndSetSemantics { contentDescription = summary }) {
        if (points.isEmpty()) {
            Text(summary, Modifier.align(Alignment.Center), color = colors.onSurfaceVariant)
            return@Box
        }
        Canvas(Modifier.fillMaxSize()) {
            val top = ((maxOf(limit + 9, points.maxOf { it.perMinute }) + 9) / 10) * 10
            val step = if (top <= 100) 20 else 50
            val gutter = measurer.measure(String.format(language, "%d", top), label).size.width + 10.dp.toPx()
            val floor = size.height - measurer.measure("0", label).size.height - 8.dp.toPx()
            val ceiling = measurer.measure("0", label).size.height / 2f
            fun y(value: Int) = ceiling + (floor - ceiling) * (1f - value / top.toFloat())

            // Above the limit is a place, not only a line.
            drawRect(colors.error.copy(alpha = 0.07f), Offset(gutter, y(top)), Size(size.width - gutter, y(limit) - y(top)))

            for (value in 0..top step step) {
                drawLine(colors.outlineVariant, Offset(gutter, y(value)), Offset(size.width, y(value)), 1.dp.toPx())
                val text = measurer.measure(String.format(language, "%d", value), label)
                drawText(text, topLeft = Offset(gutter - 10.dp.toPx() - text.size.width, y(value) - text.size.height / 2f))
            }

            val inset = 8.dp.toPx()
            val from = points.first().at
            val length = points.last().at - from
            fun x(at: Long) = if (length == 0L) (gutter + size.width) / 2 else gutter + inset + (size.width - gutter - 2 * inset) * ((at - from) / length.toFloat())

            drawLine(colors.error, Offset(gutter, y(limit)), Offset(size.width, y(limit)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
            val text = measurer.measure(limitText, label.copy(color = colors.error))
            drawText(text, topLeft = Offset(gutter + 4.dp.toPx(), y(limit) - text.size.height - 2.dp.toPx()))

            val line = Path()
            points.forEachIndexed { i, p -> if (i == 0) line.moveTo(x(p.at), y(p.perMinute)) else line.lineTo(x(p.at), y(p.perMinute)) }
            drawPath(line, colors.primary.copy(alpha = 0.45f), style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
            val dot = (if (points.size > 60) 2.5f else 4f).dp.toPx()
            for (p in points) drawCircle(if (p.perMinute > limit) colors.error else colors.primary, dot, Offset(x(p.at), y(p.perMinute)))

            points.last().let { p ->
                val at = Offset(x(p.at), y(p.perMinute)); val color = if (p.perMinute > limit) colors.error else colors.primary
                drawCircle(color.copy(alpha = 0.22f), 9.dp.toPx(), at)
                drawCircle(color, 5.dp.toPx(), at)
            }

            val left = measurer.measure(first!!, label)
            val right = measurer.measure(last!!, label)
            val base = size.height - left.size.height
            if (first == last) drawText(left, topLeft = Offset((gutter + size.width - left.size.width) / 2, base)) else {
                drawText(left, topLeft = Offset(gutter, base))
                drawText(right, topLeft = Offset(size.width - right.size.width, base))
            }
        }
    }
}
