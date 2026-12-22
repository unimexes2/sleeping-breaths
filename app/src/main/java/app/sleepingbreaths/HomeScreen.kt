package app.sleepingbreaths

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val ADVICE_LASTS = 12 * 3_600_000L

/** From this many counts on, losing them would hurt. */
private const val WORTH_A_BACKUP = 10
private const val BACKUP_LASTS = 60 * 86_400_000L

enum class Span(val days: Long?, val label: Int) {
    Month(30, R.string.span_month), HalfYear(182, R.string.span_half_year), All(null, R.string.span_all)
}

@Composable
fun HomeScreen(model: AppModel) {
    val pet = model.pet ?: return
    val readings = model.readings
    var span by rememberSaveable { mutableStateOf(Span.Month) }
    val edge = Modifier.padding(horizontal = 24.dp)
    val now = LocalNow.current

    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyColumn(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth()) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (model.pets.size < 2) {
                        Text(pet.name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                    } else Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (other in model.pets) FilterChip(
                            selected = other.id == pet.id,
                            onClick = { model.show(other) },
                            label = { Text(other.name, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleMedium) },
                        )
                    }
                    if (nightIsAChoice(model)) IconToggleButton(model.night, model::chooseNight, colors = IconButtonDefaults.iconToggleButtonColors(checkedContentColor = LocalContentColor.current)) {
                        Icon(painterResource(if (model.night) R.drawable.ic_sun else R.drawable.ic_moon), stringResource(R.string.night_mode))
                    }
                    IconAction(R.drawable.ic_more, stringResource(R.string.more)) { model.open(Screen.More) }
                }
            }
            val latest = readings.firstOrNull()
            if (latest == null) item {
                if (roomToSpare()) Spacer(edge.padding(top = 24.dp).fillMaxWidth().height(200.dp).background(Night.sky, RoundedCornerShape(20.dp)).drawBehind { breathRing(0.5f, 1f) })
                Text(stringResource(R.string.no_counts, pet.name), edge.padding(vertical = 32.dp), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
                TextButton({ model.open(Screen.EditReading(null)) }, Modifier.padding(horizontal = 12.dp)) { Text(stringResource(R.string.add_past)) }
            } else {
                item { Latest(latest, pet.limit, edge.padding(top = 20.dp, bottom = 24.dp)) }
                item {
                    val from = span.days?.let { System.currentTimeMillis() - it * 86_400_000L }
                    Card(edge) {
                        Chart(readings.filter { from == null || it.at >= from }, pet.limit, Modifier.fillMaxWidth())
                        Choice(Span.entries.map { it to stringResource(it.label) }, span, Modifier.padding(top = 16.dp), height = 48.dp) { span = it }
                    }
                }
                if (readings.size >= WORTH_A_BACKUP && now - (model.lastBackup ?: 0) > BACKUP_LASTS) item { BackupLine(model, edge.padding(top = 12.dp)) }
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(stringResource(R.string.history), Modifier.weight(1f))
                        TextButton({ model.open(Screen.EditReading(null)) }) { Text(stringResource(R.string.add_past)) }
                    }
                }
                items(readings, key = { it.id }) { Entry(it, pet.limit) { model.open(Screen.EditReading(it)) } }
                item { Spacer(Modifier.heightIn(min = 16.dp)) }
            }
        }
        BigButton(stringResource(R.string.count_breaths), Modifier.widthIn(max = 552.dp).padding(horizontal = 24.dp, vertical = 12.dp)) { model.open(Screen.Count) }
    }
}

@Composable
private fun BackupLine(model: AppModel, modifier: Modifier) {
    val save = backupSaver(model)
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(backupState(model), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        TextButton(save, enabled = !model.busy, contentPadding = PaddingValues(horizontal = 0.dp)) { Text(stringResource(R.string.save_backup)) }
    }
}

@Composable
private fun Latest(reading: Reading, limit: Int, modifier: Modifier) = Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
    val high = reading.perMinute > limit
    Row(verticalAlignment = Alignment.Bottom) {
        BigNumber(reading.perMinute, if (high) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground)
        Column(Modifier.padding(start = 14.dp, bottom = 12.dp)) {
            Text(stringResource(R.string.breaths_a_minute), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.day_at_time, dayText(reading.at), timeText(reading.at)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
    // "Count again over the next two hours" makes no sense days later.
    val fresh = LocalNow.current - reading.at < ADVICE_LASTS
    if (high && fresh) Text(
        stringResource(R.string.above_limit, limit),
        Modifier.padding(top = 12.dp).fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, FieldShape).padding(16.dp),
        color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyLarge,
    ) else if (high) Text(stringResource(R.string.above_limit_before, limit), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Entry(reading: Reading, limit: Int, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.change), onClick = onClick)) {
    val high = reading.perMinute > limit
    Row(Modifier.padding(horizontal = 24.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.day_at_time, dayText(reading.at), timeText(reading.at)), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (high) Text(stringResource(R.string.above_short, limit), Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        Text(numberText(reading.perMinute), color = if (high) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
    }
    HorizontalDivider(Modifier.padding(horizontal = 24.dp))
}
