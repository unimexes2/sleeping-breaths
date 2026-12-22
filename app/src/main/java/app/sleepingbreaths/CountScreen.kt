package app.sleepingbreaths

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

@Composable
fun CountScreen(model: AppModel) {
    val pet = model.pet ?: return
    NightWindow()
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
        primary = Night.glow, onPrimary = Night.sky, onSurface = Night.text, onSurfaceVariant = Night.quiet,
        secondaryContainer = Night.ring, onSecondaryContainer = Night.text, outline = Night.quiet, outlineVariant = Night.quiet,
    )) {
        Box(Modifier.fillMaxSize().background(Night.sky)) {
            val counter = model.counter
            val result = model.result
            when {
                counter != null -> Counting(model, counter)
                result != null -> Result(model, pet, result)
                else -> Ready(model, pet)
            }
        }
    }
}

@Composable
private fun NightWindow() {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, view)
        val before = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        view.keepScreenOn = true
        onDispose {
            bars.isAppearanceLightStatusBars = before.first
            bars.isAppearanceLightNavigationBars = before.second
            view.keepScreenOn = false
        }
    }
}

@Composable
private fun NightPage(content: @Composable () -> Unit, action: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) { content() }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.widthIn(max = 480.dp), horizontalAlignment = Alignment.CenterHorizontally) { action() }
    }

@Composable
private fun Ready(model: AppModel, pet: Pet) = NightPage({
    if (roomToSpare()) CalmBreath()
    Text(stringResource(R.string.ready_title, pet.name), color = Night.text, style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.ready_how), color = Night.text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
    Text(stringResource(R.string.ready_panting), color = Night.quiet, style = MaterialTheme.typography.bodyLarge)
    Choice(listOf(30, 60).map { it to stringResource(R.string.seconds, it) }, model.seconds) { model.chooseSeconds(it) }
    QuietButton(stringResource(R.string.not_now)) { model.back() }
}, {
    BigButton(stringResource(R.string.start)) { model.startCount() }
})

/** Shows what to look for: the chest rises, then falls, and that is one breath. */
@Composable
private fun CalmBreath() {
    val swell by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1_700, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    Spacer(Modifier.size(128.dp).offset(x = (-8).dp).drawBehind { breathRing(swell, 1f) })
}

@Composable
private fun Counting(model: AppModel, counter: Counter) {
    val view = LocalView.current
    var left by remember(counter) { mutableLongStateOf(counter.left(SystemClock.elapsedRealtime())) }
    LaunchedEffect(counter) {
        while (true) {
            left = counter.left(SystemClock.elapsedRealtime())
            if (left == 0L) break
            delay(40)
        }
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        model.finishCount()
    }

    // The ring swells like a chest with every breath that is tapped.
    val chest = remember(counter) { Animatable(0f) }
    LaunchedEffect(model.breaths) {
        if (model.breaths == 0) return@LaunchedEffect
        chest.animateTo(1f, tween(110))
        chest.animateTo(0f, tween(900))
    }
    val tap = { if (model.tap()) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    val tapLabel = stringResource(R.string.tap_label)

    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Far from the tapping thumb: people look at the pet, not at the phone.
        QuietButton(stringResource(R.string.stop), Modifier.align(Alignment.Start).padding(start = 16.dp, top = 4.dp)) { model.stopCount() }
        Column(
            Modifier.weight(1f).fillMaxWidth()
                // Counts when the finger lands, not when it lifts.
                .pointerInput(counter) { awaitEachGesture { awaitFirstDown(); tap() } }
                .semantics { contentDescription = tapLabel; onClick { tap(); true } },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.weight(1f).fillMaxWidth().drawBehind { breathRing(chest.value, left / (counter.seconds * 1000f)) },
                contentAlignment = Alignment.Center,
            ) { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BigNumber(model.breaths, Night.text)
                Text(stringResource(R.string.seconds_left, ((left + 999) / 1000).toInt()), color = Night.quiet, style = MaterialTheme.typography.titleMedium)
            } }
            Text(stringResource(R.string.tap_each_breath), Modifier.padding(horizontal = 24.dp).clearAndSetSemantics {}, color = Night.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
        QuietButton(stringResource(R.string.take_back), Modifier.padding(16.dp), enabled = model.breaths > 0) { model.takeBackTap() }
    }
}

@Composable
private fun Result(model: AppModel, pet: Pet, reading: Reading) = NightPage({
    val high = reading.perMinute > pet.limit
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        BigNumber(reading.perMinute, if (high) HIGH_AT_NIGHT else Night.text, if (roomToSpare()) 112.dp else 72.dp)
        Text(stringResource(R.string.breaths_a_minute), color = Night.text, style = MaterialTheme.typography.titleLarge)
    }
    val meaning = when {
        high -> R.string.above_limit
        reading.perMinute < pet.suspiciouslyLow -> R.string.very_low
        else -> R.string.within_limit
    }
    Text(stringResource(meaning, pet.limit), color = Night.text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
    Text(stringResource(R.string.struggling, pet.name), color = Night.text, style = MaterialTheme.typography.bodyLarge)
    Text(pluralStringResource(R.plurals.how_counted, reading.breaths ?: 0, reading.breaths ?: 0, reading.seconds ?: 0), color = Night.quiet, style = MaterialTheme.typography.bodyLarge)
    Column {
        LineButton(stringResource(R.string.count_again), Modifier.fillMaxWidth().padding(bottom = 8.dp)) { model.startCount() }
        QuietButton(stringResource(R.string.miscounted)) { model.startCount(replace = reading) }
        QuietButton(stringResource(R.string.dont_keep)) { model.back(); model.delete(reading) }
    }
}, {
    BigButton(stringResource(R.string.done)) { model.back() }
})

private val HIGH_AT_NIGHT = androidx.compose.ui.graphics.Color(0xFFFF9D80)

@Composable
private fun QuietButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    TextButton(onClick, modifier, enabled = enabled, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp), colors = ButtonDefaults.textButtonColors(contentColor = Night.glow, disabledContentColor = Night.quiet.copy(alpha = 0.5f))) {
        Text(text, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.titleMedium)
    }
