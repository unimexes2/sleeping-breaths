package app.sleepingbreaths

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import android.view.ContextThemeWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun WelcomeScreen(model: AppModel) = Page(stringResource(R.string.app_name), onBack = null) {
    val restore = restorer(model)
    Text(stringResource(R.string.welcome), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
    Spacer(Modifier.height(24.dp))
    PetForm(null, R.string.begin) { model.save(it) }
    TextButton({ restore() }, Modifier.padding(top = 4.dp), enabled = !model.busy) { Text(stringResource(R.string.have_backup)) }
}

@Composable
fun PetScreen(model: AppModel, pet: Pet?) = Page(stringResource(if (pet == null) R.string.add_pet else R.string.edit_pet), model::back) {
    var asking by remember { mutableStateOf(false) }
    PetForm(pet, R.string.save) { model.save(it); model.back() }
    if (pet != null) DeleteButton(stringResource(R.string.delete_pet, pet.name)) { asking = true }
    if (asking && pet != null) AskToDelete(model, pet, onKeep = { asking = false }) { asking = false; model.back() }
}

@Composable
private fun AskToDelete(model: AppModel, pet: Pet, onKeep: () -> Unit, onDeleted: () -> Unit) {
    val count = remember(pet.id) { model.countsOf(pet) }
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.delete_pet_title, pet.name)) },
        text = { Text(pluralStringResource(R.plurals.delete_pet_text, count, count)) },
        confirmButton = { TextButton({ model.delete(pet); onDeleted() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onKeep) { Text(stringResource(R.string.keep)) } },
    )
}

@Composable
private fun PetForm(pet: Pet?, button: Int, onSave: (Pet) -> Unit) = Column {
    var name by rememberSaveable { mutableStateOf(pet?.name.orEmpty()) }
    var isCat by rememberSaveable { mutableStateOf(pet?.isCat) }
    var isFemale by rememberSaveable { mutableStateOf(pet?.isFemale) }
    val limitNow = numberText(pet?.limit ?: USUAL_LIMIT)
    var limit by rememberSaveable { mutableStateOf(limitNow) }
    val limitNumber = limit.toIntOrNull()?.takeIf { it in POSSIBLE_LIMITS }
    var asked by rememberSaveable { mutableStateOf(false) }

    OutlinedTextField(
        name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, shape = FieldShape,
        label = { Text(stringResource(R.string.pet_name)) },
        isError = asked && name.isBlank(),
        supportingText = if (asked && name.isBlank()) ({ Text(stringResource(R.string.name_missing)) }) else null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
    Choice(listOf(true to stringResource(R.string.cat), false to stringResource(R.string.dog)), isCat, Modifier.padding(top = 12.dp), wrong = asked && isCat == null) { isCat = it }
    if (asked && isCat == null) Text(stringResource(R.string.kind_missing), Modifier.padding(start = 16.dp, top = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    Choice(listOf(true to stringResource(R.string.female), false to stringResource(R.string.male)), isFemale, Modifier.padding(top = 12.dp)) { isFemale = it }
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        limit, { limit = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), singleLine = true, shape = FieldShape,
        label = { Text(stringResource(R.string.limit_label)) },
        isError = limitNumber == null,
        supportingText = { Text(stringResource(if (limitNumber == null) R.string.limit_wrong else R.string.limit_help, POSSIBLE_LIMITS.first, POSSIBLE_LIMITS.last)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    BigButton(stringResource(button), Modifier.padding(top = 16.dp)) {
        // Always works, and says what is missing, rather than staying grey without a reason.
        asked = true
        val kind = isCat
        if (name.isBlank() || kind == null || limitNumber == null) return@BigButton
        val saved = Pet(name.trim(), kind, limitNumber, isFemale)
        onSave(if (pet == null) saved else saved.copy(id = pet.id))
    }
}

/** Types in a number, or changes one. For new numbers the page stays open, to copy a notebook quickly. */
@Composable
fun ReadingScreen(model: AppModel, reading: Reading?) = Page(stringResource(if (reading == null) R.string.add_past else R.string.change_count), model::back) {
    val pet = model.pet ?: return@Page
    val context = LocalContext.current.let { if (model.night) it.atNight() else it }
    val numberNow = reading?.let { numberText(it.perMinute) }.orEmpty()
    var number by rememberSaveable { mutableStateOf(numberNow) }
    var at by rememberSaveable { mutableLongStateOf(reading?.at ?: System.currentTimeMillis()) }
    val added = remember { mutableStateListOf<Reading>() }
    val rate = number.toIntOrNull()?.takeIf { it in POSSIBLE_RATES }
    val future = at > System.currentTimeMillis()

    if (reading == null) Text(stringResource(R.string.add_past_help), Modifier.padding(bottom = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(
        number, { number = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), singleLine = true, shape = FieldShape,
        label = { Text(stringResource(R.string.breaths_a_minute)) },
        isError = number.isNotEmpty() && rate == null,
        supportingText = { if (number.isNotEmpty() && rate == null) Text(stringResource(R.string.rate_wrong, POSSIBLE_RATES.first, POSSIBLE_RATES.last)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val time = at.local()
        LineButton(dayText(at), Modifier.weight(1f)) {
            context.tellDateWindow()
            DatePickerDialog(context, { _, y, m, d -> at = time.with(LocalDate.of(y, m + 1, d)).toInstant().toEpochMilli() }, time.year, time.monthValue - 1, time.dayOfMonth)
                .apply { datePicker.maxDate = System.currentTimeMillis() }.show()
        }
        LineButton(timeText(at), Modifier.weight(1f)) {
            context.tellDateWindow()
            TimePickerDialog(context, { _, h, m -> at = time.withHour(h).withMinute(m).toInstant().toEpochMilli() }, time.hour, time.minute, DateFormat.is24HourFormat(context)).show()
        }
    }
    if (future) Text(stringResource(R.string.in_the_future), Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
    BigButton(stringResource(if (reading == null) R.string.add else R.string.save), Modifier.padding(top = 16.dp), enabled = rate != null && !future) {
        if (reading == null) {
            val new = Reading(pet.id, at, rate!!)
            model.save(new)
            added.add(0, new)
            number = ""
        } else {
            // A changed number is no longer the one that was counted.
            val same = rate == reading.perMinute
            model.save(reading.copy(at = at, perMinute = rate!!, breaths = reading.breaths.takeIf { same }, seconds = reading.seconds.takeIf { same }))
            model.back()
        }
    }
    if (reading != null) DeleteButton(stringResource(R.string.delete_count)) { model.back(); model.delete(reading) }
    if (added.isNotEmpty()) {
        SectionTitle(stringResource(R.string.just_added), Modifier.padding(top = 24.dp, bottom = 4.dp))
        for (r in added) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.day_at_time, dayText(r.at), timeText(r.at)), Modifier.weight(1f))
            Text(numberText(r.perMinute), fontWeight = FontWeight.Medium)
        }
    }
}

private const val PRIVACY = "https://unimexes2.github.io/sleeping-breaths/privacy.html"

@Composable
fun MoreScreen(model: AppModel) = Page(stringResource(R.string.more), model::back) {
    var asking by remember { mutableStateOf<Pet?>(null) }
    asking?.let { AskToDelete(model, it, onKeep = { asking = null }) { asking = null } }
    Card {
        SectionTitle(stringResource(R.string.pets))
        for (pet in model.pets) {
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { model.open(Screen.EditPet(pet)) }.padding(top = 12.dp)) {
                Text(pet.name, style = MaterialTheme.typography.titleLarge)
                Text(petDetails(pet), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            FlowRow(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TextAction(stringResource(R.string.change), MaterialTheme.colorScheme.primary) { model.open(Screen.EditPet(pet)) }
                TextAction(stringResource(R.string.delete), MaterialTheme.colorScheme.error, spoken = stringResource(R.string.delete_pet, pet.name)) { asking = pet }
            }
            HorizontalDivider()
        }
        LineButton(stringResource(R.string.add_pet), Modifier.padding(top = 16.dp)) { model.open(Screen.EditPet(null)) }
    }

    Card(Modifier.padding(top = 16.dp)) {
        val save = backupSaver(model)
        val restore = restorer(model)
        SectionTitle(stringResource(R.string.backup))
        Text(backupState(model), Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.backup_text), Modifier.padding(top = 12.dp))
        FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton(stringResource(R.string.save_backup), enabled = !model.busy) { save() }
            LineButton(stringResource(R.string.restore_backup), enabled = !model.busy) { restore() }
        }
    }

    if (nightIsAChoice(model)) Card(Modifier.padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth().toggleable(model.night, role = Role.Switch, onValueChange = model::chooseNight), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 16.dp)) {
                Text(stringResource(R.string.night_mode), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.night_mode_help), Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(model.night, null)
        }
    }

    LanguageCard(Modifier.padding(top = 16.dp))

    SectionTitle(stringResource(R.string.about), Modifier.padding(top = 32.dp, bottom = 4.dp))
    Text(stringResource(R.string.about_text))
    Text(stringResource(R.string.about_not_vet), Modifier.padding(top = 12.dp))
    // Opens in the browser. A phone without one simply does nothing.
    val uris = LocalUriHandler.current
    TextButton({ runCatching { uris.openUri(PRIVACY) } }, contentPadding = PaddingValues(horizontal = 0.dp)) { Text(stringResource(R.string.privacy)) }

    Image(
        painterResource(R.drawable.glasha), stringResource(R.string.sphynx),
        Modifier.padding(top = 24.dp).widthIn(max = 480.dp).fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(20.dp)),
        contentScale = ContentScale.Crop,
    )
    Text(stringResource(R.string.dedication), Modifier.padding(top = 16.dp, bottom = 32.dp), style = MaterialTheme.typography.titleMedium)
}

/** A TextButton centres short words, which would leave them out of line with the name above. */
@Composable
private fun TextAction(text: String, color: Color, spoken: String = text, onClick: () -> Unit) =
    Box(Modifier.clickable(role = Role.Button, onClick = onClick).sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = spoken }, contentAlignment = Alignment.CenterStart) {
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }

/** "Cat · Female · limit 30" */
@Composable
private fun petDetails(pet: Pet) = listOfNotNull(
    stringResource(if (pet.isCat) R.string.cat else R.string.dog),
    pet.isFemale?.let { stringResource(if (it) R.string.female else R.string.male) },
    stringResource(R.string.limit_short, pet.limit),
).joinToString(" · ")

@Composable
fun backupState(model: AppModel): String = model.lastBackup?.let { stringResource(R.string.last_backup, dayText(it)) } ?: stringResource(R.string.never_backed_up)

@Composable
fun backupSaver(model: AppModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(CreateDocument("application/json")) { if (it != null) model.saveBackup(it) }
    return { launcher.launch("sleeping-breaths-${LocalDate.now()}.json") }
}

@Composable
private fun restorer(model: AppModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(OpenDocument()) { if (it != null) model.restoreBackup(it) }
    // Some file apps don't know what a .json file is, so offer every file and check what's inside.
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
private fun DeleteButton(text: String, onClick: () -> Unit) =
    TextButton(onClick, Modifier.padding(top = 8.dp), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(text) }

/** On a phone that is already dark there is nothing to switch. */
@Composable
fun nightIsAChoice(model: AppModel) = model.night || !isSystemInDarkTheme()

/** Android's own date and time windows follow the phone, so they have to be told: that it is night, and before Android 13 also the language. */
private fun Context.atNight(): Context {
    val languages = resources.configuration.locales
    return ContextThemeWrapper(this, R.style.App).apply {
        applyOverrideConfiguration(Configuration().apply {
            uiMode = Configuration.UI_MODE_NIGHT_YES
            setLocales(languages)
        })
    }
}
