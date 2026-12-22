package app.sleepingbreaths

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle

/** The time when the screen was last looked at, so "Today" and today's advice don't stay on for days. */
val LocalNow = compositionLocalOf { System.currentTimeMillis() }

fun Long.local(): ZonedDateTime = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

@Composable
fun dayText(at: Long, weekday: Boolean = true): String {
    val day = at.local().toLocalDate()
    val today = LocalNow.current.local().toLocalDate()
    if (weekday && day == today) return stringResource(R.string.today)
    if (weekday && day == today.minusDays(1)) return stringResource(R.string.yesterday)
    val locale = LocalConfiguration.current.locales[0]
    val parts = (if (weekday) "EEE" else "") + "dMMM" + (if (day.year != today.year) "y" else "")
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale).withDecimalStyle(DecimalStyle.of(locale)).format(day)
}

/** A number in the digits of the language, like the numbers inside the texts. */
@Composable
fun numberText(value: Int): String = String.format(LocalConfiguration.current.locales[0], "%d", value)

@Composable
fun timeText(at: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm")
    return DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)).format(at.local())
}

@Composable
fun IconAction(@DrawableRes icon: Int, label: String, onClick: () -> Unit) =
    IconButton(onClick) { Icon(painterResource(icon), label) }

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = enabled) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }

/** The second most important thing on a screen. */
@Composable
fun LineButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    ) { Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }

val FieldShape = RoundedCornerShape(14.dp)

/** Pick one of a few, side by side. */
@Composable
fun <T> Choice(options: List<Pair<T, String>>, chosen: T?, modifier: Modifier = Modifier, height: Dp = 60.dp, wrong: Boolean = false, onChoose: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((value, label) in options) {
            val on = value == chosen
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(FieldShape)
                    .background(if (on) colors.secondaryContainer else Color.Transparent)
                    .border(if (on) 2.dp else 1.dp, if (on) colors.primary else if (wrong) colors.error else colors.outline, FieldShape)
                    .selectable(on, role = Role.RadioButton) { onChoose(value) }
                    .heightIn(min = height).padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (on) colors.onSecondaryContainer else colors.onSurface, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(20.dp)).padding(20.dp), content = body)

/** The big number. No letter spacing: with it, Arabic digits lost their last one or broke onto two lines. Already large, so it doesn't grow with the text size and push the advice off a small screen. */
@Composable
fun BigNumber(value: Int, color: Color, size: Dp = 96.dp) {
    val points = with(LocalDensity.current) { size.toSp() }
    Text(numberText(value), color = color, style = TextStyle(fontSize = points, lineHeight = points, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"))
}

/** The mark of the app: a chest that rises inside a ring that runs out. Both go from 0 to 1. */
fun DrawScope.breathRing(swell: Float, left: Float) {
    val radius = size.minDimension * 0.34f
    val now = radius * (1f + 0.16f * swell)
    drawCircle(Night.ring, now)
    drawCircle(Night.glow.copy(alpha = 0.22f * swell), now)
    val edge = radius * 1.28f
    val stroke = Stroke((size.minDimension * 0.016f).coerceIn(3.dp.toPx(), 6.dp.toPx()), cap = StrokeCap.Round)
    val corner = Offset(center.x - edge, center.y - edge)
    drawArc(Night.ring, 0f, 360f, false, corner, Size(edge * 2, edge * 2), style = stroke)
    drawArc(Night.glow, -90f, 360f * left, false, corner, Size(edge * 2, edge * 2), style = stroke)
}

/** False on a small phone or with very large text, where decoration would push the words off the screen. */
@Composable
fun roomToSpare(): Boolean = LocalConfiguration.current.run { screenHeightDp / fontScale >= 700 }

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)

/** A page reached from Home: back arrow, title, scrolling body. */
@Composable
fun Page(title: String, onBack: (() -> Unit)?, body: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconAction(R.drawable.ic_back, stringResource(R.string.back), onBack)
            Text(title, Modifier.padding(horizontal = if (onBack == null) 20.dp else 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), content = body)
    }
