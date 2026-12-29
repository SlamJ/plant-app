package com.slamj.spira

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private val type @Composable get() = MaterialTheme.typography
private val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
private val gap = Arrangement.spacedBy(8.dp)

/** Where you can go. A screen is written as "name" or "name:plant". */
@Composable
fun App(app: SpiraApp, today: Long) {
    var stack by rememberSaveable(stateSaver = listSaver<List<String>, String>({ it }, { it })) { mutableStateOf(listOf("home")) }
    val go = { to: String -> stack = stack + to }
    val back = { if (stack.size > 1) stack = stack.dropLast(1) }
    BackHandler(stack.size > 1, back)
    val holder = rememberSaveableStateHolder()
    val here = stack.last()
    val name = here.substringBefore(':')
    val id = here.substringAfter(':', "0").toLong()
    val data = app.store.data
    val plant = data.plant(id)
    holder.SaveableStateProvider("${stack.size}:$here") {
        when {
            name == "edit" -> EditScreen(app, plant, today, back) { new ->
                // A new plant takes the place of the form.
                stack = stack.dropLast(1) + "plant:$new"
            }
            name == "light" -> LightScreen(app, plant, today, back)
            name == "settings" -> SettingsScreen(app, today, back)
            name == "plant" && plant != null -> PlantScreen(app, plant, today, go, back)
            name == "doctor" && plant != null -> DoctorScreen(app, plant, today, back)
            else -> HomeScreen(app, today, go)
        }
    }
    UpdatePopup(app)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(title: String, back: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}, button: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar({ Text(title, maxLines = 1) }, navigationIcon = { if (back != null) IconButton(back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }, actions = actions)
        },
        floatingActionButton = { button?.invoke() },
    ) { inside ->
        Column(
            Modifier.fillMaxSize().padding(inside).consumeWindowInsets(inside).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            if (button != null) Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(top = 8.dp).semantics { heading() }, style = type.titleMedium, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) =
    FilterChip(on, onClick, { Text(text) }, leadingIcon = if (on) { { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) } } else null)

@Composable
private fun Box1(content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = gap, content = content) }

@Composable
private fun Confirm(title: String, text: String, yes: String, close: () -> Unit, act: () -> Unit) =
    AlertDialog(close, title = { Text(title) }, text = { Text(text) }, confirmButton = { TextButton({ close(); act() }) { Text(yes) } }, dismissButton = { TextButton(close) { Text("Cancel") } })

/** Whether the last thing done with this job was today, so that it can be taken back. */
private fun Plant.undoable(j: Job, today: Long) = j.before != null && log.any { it.id == j.before.entry && it.day == today }

private fun dueText(j: Job, today: Long): String {
    val due = j.due ?: return "Done today"
    return if (due < today) "${j.name()} · overdue since ${dayText(due, today)}" else "${j.name()} · ${dayText(due, today)}"
}

// Home

@Composable
private fun HomeScreen(app: SpiraApp, today: Long, go: (String) -> Unit) {
    val data = app.store.data
    val due = data.due(today)
    Page("Spira", null, {
        IconButton({ go("light") }) { Icon(Icons.Rounded.WbSunny, "Light meter") }
        IconButton({ go("settings") }) { Icon(Icons.Rounded.Settings, "Settings") }
    }, { ExtendedFloatingActionButton(text = { Text("Add a plant") }, icon = { Icon(Icons.Rounded.Add, null) }, onClick = { go("edit") }) }) {
        if (app.held) Text("Spira couldn't read your plants, so backups are paused. Your backup is as it was. In Settings, restore it or choose a file.", color = MaterialTheme.colorScheme.error)
        app.backup.problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        app.deleted?.let { gone ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Deleted ${gone.name}", Modifier.weight(1f), color = muted)
                TextButton({ app.store.change { putBack(gone) }; app.deleted = null }) { Text("Undo") }
            }
        }
        if (data.plants.isEmpty()) {
            Text("No plants yet", style = type.headlineSmall)
            Text("Add your first plant. Spira suggests when to water it, and learns from how the soil is.", color = muted)
            return@Page
        }
        Heading("To do today")
        if (due.isEmpty()) Text("Nothing. Your plants are fine for now.", color = muted)
        due.forEach { (p, j) ->
            Card(Modifier.fillMaxWidth().clickable { go("plant:${p.id}") }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Photo(p.photo, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), small = true)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(p.name, style = type.titleMedium)
                        Text(dueText(j, today), color = muted)
                        if (j.kind == Kind.WATER) Text("Soil still wet?", Modifier.clickable { app.store.change { stillWet(p.id, today) } }.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.primary)
                    }
                    FilledTonalIconButton({ app.store.change { done(p.id, j.id, today) } }) { Icon(Icons.Rounded.Check, "Done: ${j.name()} ${p.name}") }
                }
            }
        }
        // What you ticked today, to take back.
        data.plants.forEach { p -> p.jobs.filter { p.undoable(it, today) }.forEach { j ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${p.log.first { it.id == j.before!!.entry }.text}: ${p.name}", Modifier.weight(1f), color = muted)
                TextButton({ app.store.change { undo(p.id, j.id) } }) { Text("Undo") }
            }
        } }
        Heading("Your plants")
        data.plants.sortedBy { it.name.lowercase() }.forEach { p ->
            Card(Modifier.fillMaxWidth().clickable { go("plant:${p.id}") }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Photo(p.photo, Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)), small = true)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(p.name, style = type.titleMedium)
                        val about = listOfNotNull(p.kind.name.takeIf { p.species != "other" && !it.equals(p.name, true) }, p.spot.ifBlank { null }).joinToString(" · ")
                        if (about.isNotEmpty()) Text(about, color = muted)
                        p.water?.due?.let { Text("Water ${if (it <= today) "today" else dayText(it, today)}", color = muted) }
                    }
                }
            }
        }
        if (!app.hasKlar()) Text("Install Klar to get reminders when your plants need you.", color = muted)
    }
}

// One plant

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantScreen(app: SpiraApp, p: Plant, today: Long, go: (String) -> Unit, back: () -> Unit) {
    val store = app.store
    var delete by rememberSaveable { mutableStateOf(false) }
    var setting by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var all by rememberSaveable { mutableStateOf(false) }
    Page(p.name, back, {
        IconButton({ go("edit:${p.id}") }) { Icon(Icons.Rounded.Edit, "Edit") }
        IconButton({ delete = true }) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
    }) {
        if (p.photo.isNotEmpty()) Photo(p.photo, Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(20.dp)))
        Text(listOf(p.kind.name.takeIf { p.species != "other" }, p.spot.ifBlank { null }, "${p.light.label.lowercase().replaceFirstChar(Char::uppercase)} light").filterNotNull().joinToString(" · "), color = muted)
        Button({ go("doctor:${p.id}") }, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Healing, null); Spacer(Modifier.width(8.dp)); Text("Something wrong?") }
        OutlinedButton({ go("light:${p.id}") }, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.WbSunny, null); Spacer(Modifier.width(8.dp)); Text("Check the light here") }

        Heading("Care")
        p.jobs.filter { it.due != null || p.undoable(it, today) }.forEach { j ->
            Box1 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (j.kind == Kind.OTHER) j.title else j.kind.label, style = type.titleMedium)
                        j.due?.let { Text(if (it < today) "Overdue since ${dayText(it, today)}" else "Next ${dayText(it, today)}", color = muted) }
                        if (!j.once) Text("Every ${p.interval(j, today)} days" + (if (j.every == 0) ", set by Spira" else ""), color = muted)
                        j.last?.let { Text("Last ${dayText(it, today)}", color = muted) }
                    }
                    IconButton({ setting = j.id }) { Icon(Icons.Rounded.Tune, "Change ${j.name()}") }
                }
                if (j.kind == Kind.WATER) Text("Water ${p.kind.soak}.", color = muted)
                FlowRow(horizontalArrangement = gap) {
                    if (j.due != null && !j.did(today)) Button({ store.change { done(p.id, j.id, today) } }) { Text(if (j.kind == Kind.WATER) "Watered" else "Done") }
                    if (j.kind == Kind.WATER && !j.did(today)) {
                        if (j.due != null && j.due <= today + 1) FilledTonalButton({ store.change { stillWet(p.id, today) } }) { Text("Soil still wet") }
                        FilledTonalButton({ store.change { wasDry(p.id, today) } }) { Text("Was bone dry") }
                    }
                    if (p.undoable(j, today)) TextButton({ store.change { undo(p.id, j.id) } }) { Text("Undo") }
                }
            }
        }
        OutlinedButton({ adding = true }) { Text("Add something to do") }

        Heading("About ${if (p.species == "other") "this plant" else p.kind.name.lowercase()}")
        Box1 {
            if (p.kind.latin.isNotEmpty()) Text(p.kind.latin, color = muted)
            Text("Likes ${p.kind.light.phrase}. ${p.kind.tip}")
            Text(p.kind.safety)
            if (p.light < p.kind.least) Text("This spot may be too dark for it.", color = MaterialTheme.colorScheme.error)
            if (p.light > p.kind.light) Text("This spot may be too bright for it.", color = MaterialTheme.colorScheme.error)
            if (!p.drains) Text("The pot has no hole, so water with care.", color = muted)
        }
        if (p.notes.isNotBlank()) { Heading("Notes"); Text(p.notes) }

        Heading("History")
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Write a note") }, keyboardOptions = sentences,
            trailingIcon = { IconButton({ store.change { note(p.id, note, today) }; note = "" }, enabled = note.isNotBlank()) { Icon(Icons.Rounded.Add, "Add note") } })
        p.log.asReversed().take(if (all) LOG_KEPT else 8).forEach { e ->
            Row { Text(dayText(e.day, today), Modifier.width(96.dp), color = muted); Text(e.text, Modifier.weight(1f)) }
        }
        if (!all && p.log.size > 8) TextButton({ all = true }) { Text("Show all ${p.log.size}") }
    }
    if (delete) Confirm("Delete ${p.name}?", "Its photo, history and reminders go too.", "Delete", { delete = false }) { back(); app.deleted = p; store.change { removePlant(p.id) } }
    setting?.let { jobId ->
        val j = p.job(jobId)
        if (j != null) JobDialog(p, j, today, { setting = null }, { every, due -> store.change { setJob(p.id, j.id, every, due) }; setting = null }) { store.change { removeJob(p.id, j.id) }; setting = null }
    }
    if (adding) AddJobDialog(p, today, { adding = false }) { kind, title, every, due -> store.change { addJob(p.id, kind, title, every, due) }; adding = false }
}

private val WHEN = listOf("Today" to 0, "Tomorrow" to 1, "In 3 days" to 3, "In a week" to 7, "In 2 weeks" to 14, "In a month" to 30)

@Composable
private fun Number(value: String, label: String, change: (String) -> Unit) =
    OutlinedTextField(value, { change(it.filter(Char::isDigit).take(4)) }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobDialog(p: Plant, j: Job, today: Long, close: () -> Unit, save: (Int, Long) -> Unit, remove: () -> Unit) {
    var every by rememberSaveable { mutableStateOf(if (j.every > 0) j.every.toString() else "") }
    var due by rememberSaveable { mutableStateOf(j.due ?: today) }
    AlertDialog(close, title = { Text(j.name()) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = gap) {
            if (!j.once) Number(every, if (j.kind == Kind.OTHER) "Every how many days" else "Every how many days (empty: Spira decides)") { every = it }
            Text("Next time: ${dayText(due, today)}")
            FlowRow(horizontalArrangement = gap) { WHEN.forEach { (label, n) -> Chip(label, due == today + n) { due = today + n } } }
        }
    }, confirmButton = { TextButton({ save(if (j.once) 0 else every.toIntOrNull()?.coerceIn(0, 3650) ?: 0, due) }, enabled = j.kind != Kind.OTHER || j.once || (every.toIntOrNull() ?: 0) > 0) { Text("Save") } },
        dismissButton = { Row { if (j.kind != Kind.WATER) TextButton(remove) { Text("Remove") }; TextButton(close) { Text("Cancel") } } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddJobDialog(p: Plant, today: Long, close: () -> Unit, save: (Kind, String, Int, Long) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(Kind.OTHER) }
    var title by rememberSaveable { mutableStateOf("") }
    var every by rememberSaveable { mutableStateOf("") }
    var after by rememberSaveable { mutableIntStateOf(0) }
    AlertDialog(close, title = { Text("Add something to do") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = gap) {
            FlowRow(horizontalArrangement = gap) {
                // One of each kind of regular care is enough.
                Kind.entries.filter { k -> k == Kind.OTHER || p.jobs.none { it.kind == k } }.forEach { k -> Chip(if (k == Kind.OTHER) "Something else" else k.label, kind == k) { kind = k } }
            }
            if (kind == Kind.OTHER) {
                OutlinedTextField(title, { title = it.take(100) }, Modifier.fillMaxWidth(), label = { Text("What") }, keyboardOptions = sentences)
                Number(every, "Repeat every how many days (empty: once)") { every = it }
            }
            Text("First time")
            FlowRow(horizontalArrangement = gap) { WHEN.forEach { (label, n) -> Chip(label, after == n) { after = n } } }
        }
    }, confirmButton = { TextButton({ save(kind, title, if (kind == Kind.OTHER) every.toIntOrNull()?.coerceAtMost(3650) ?: 0 else 0, today + after) }, enabled = kind != Kind.OTHER || title.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(close) { Text("Cancel") } })
}

// Add and change

private val AGO = listOf("Today" to 0, "A few days ago" to 3, "A week ago" to 7, "Two weeks ago" to 14, "Not sure" to -1)
private val POTS = listOf("Small" to 9, "Medium" to 17, "Large" to 27)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditScreen(app: SpiraApp, old: Plant?, today: Long, back: () -> Unit, added: (Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var species by rememberSaveable { mutableStateOf(old?.species ?: "other") }
    var spot by rememberSaveable { mutableStateOf(old?.spot ?: "") }
    var light by rememberSaveable { mutableStateOf(old?.light ?: Light.MEDIUM) }
    var pot by rememberSaveable { mutableIntStateOf(old?.potCm ?: 17) }
    var drains by rememberSaveable { mutableStateOf(old?.drains ?: true) }
    var photo by rememberSaveable { mutableStateOf(old?.photo ?: "") }
    var notes by rememberSaveable { mutableStateOf(old?.notes ?: "") }
    var ago by rememberSaveable { mutableIntStateOf(-1) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val use: (android.net.Uri) -> Unit = { from ->
        busy = true
        scope.launch {
            val kept = keep(app, from)
            if (kept != null) { photo = kept; problem = null } else problem = "That picture couldn't be read."
            busy = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) use(FileProvider.getUriForFile(context, "com.slamj.spira.files", File(context.cacheDir, "shots/shot.jpg")))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) use(uri) }
    val title = name.trim().ifEmpty { if (species != "other") speciesOf(species).name else "" }
    val save = {
        if (old == null) {
            var id = 0L
            app.store.change { addPlant(Plant(0, title, species, spot.trim(), light, pot, drains, photo, notes = notes.trim()), ago.takeIf { it >= 0 }, today).also { id = it.plants.last().id } }
            added(id)
        } else {
            app.store.change {
                val changed = edit(old.id) { it.copy(name = title, species = species, spot = spot.trim(), light = light, potCm = pot, drains = drains, photo = photo, notes = notes.trim()) }
                if (old.species != species || old.light != light || old.potCm != pot) changed.reschedule(old.id, today) else changed
            }
            back()
        }
    }
    Page(if (old == null) "New plant" else "Edit", back) {
        if (photo.isNotEmpty()) Photo(photo, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)))
        FlowRow(horizontalArrangement = gap) {
            FilledTonalButton({ runCatching { camera.launch(shot(context).second) }.onFailure { problem = "There is no camera app." } }) { Text("Take a photo") }
            FilledTonalButton({ gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Choose a photo") }
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedButton({ picking = true }, Modifier.fillMaxWidth()) { Text(if (species == "other") "What kind of plant?" else speciesOf(species).name) }
        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, keyboardOptions = sentences,
            placeholder = { if (species != "other") Text(speciesOf(species).name) })
        OutlinedTextField(spot, { spot = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("Room or spot") }, singleLine = true, keyboardOptions = sentences)

        Heading("Light where it stands")
        FlowRow(horizontalArrangement = gap) { Light.entries.forEach { l -> Chip(l.label, light == l) { light = l } } }
        Text(light.hint, color = muted)

        Heading("Pot")
        FlowRow(horizontalArrangement = gap) { POTS.forEach { (label, cm) -> Chip(label, pot == cm) { pot = cm } } }
        Text("Small: up to 10 cm across. Large: 24 cm or more.", color = muted)
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Has a hole in the bottom", Modifier.weight(1f)); Switch(drains, { drains = it }) }

        if (old == null) {
            Heading("Last watered")
            FlowRow(horizontalArrangement = gap) { AGO.forEach { (label, n) -> Chip(label, ago == n) { ago = n } } }
        }
        OutlinedTextField(notes, { notes = it.take(1000) }, Modifier.fillMaxWidth(), label = { Text("Notes") }, keyboardOptions = sentences)
        Button(save, Modifier.fillMaxWidth().height(52.dp), enabled = title.isNotEmpty() && !busy) { Text(if (old == null) "Add plant" else "Save") }
    }
    if (picking) SpeciesDialog({ picking = false }) { species = it; picking = false }
}

@Composable
private fun SpeciesDialog(close: () -> Unit, pick: (String) -> Unit) {
    var find by rememberSaveable { mutableStateOf("") }
    val found = SPECIES.filter { it.name.contains(find.trim(), true) || it.latin.contains(find.trim(), true) || it.id == "other" }.sortedWith(compareBy({ it.id == "other" }, { it.name }))
    AlertDialog(close, title = { Text("What kind?") }, text = {
        Column {
            OutlinedTextField(find, { find = it }, Modifier.fillMaxWidth(), label = { Text("Search") }, singleLine = true)
            LazyColumn(Modifier.height(360.dp)) {
                items(found, { it.id }) { s -> Column(Modifier.fillMaxWidth().clickable { pick(s.id) }.padding(vertical = 10.dp)) { Text(s.name); if (s.latin.isNotEmpty()) Text(s.latin, style = type.bodySmall, color = muted) } }
            }
        }
    }, confirmButton = { TextButton(close) { Text("Cancel") } })
}

// What is wrong

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoctorScreen(app: SpiraApp, p: Plant, today: Long, back: () -> Unit) {
    var seen by rememberSaveable(stateSaver = listSaver<Set<Symptom>, String>({ s -> s.map { it.name } }, { s -> s.map(Symptom::valueOf).toSet() })) { mutableStateOf(emptySet<Symptom>()) }
    var soil by rememberSaveable { mutableStateOf(Soil.UNSURE) }
    var asked by rememberSaveable { mutableStateOf(false) }
    // The tasks added from here, so each is added once.
    var added by rememberSaveable(stateSaver = listSaver<List<String>, String>({ it }, { it })) { mutableStateOf(listOf<String>()) }
    // Its own page for the answer, so that it opens at the top.
    key(asked) { Page("What's wrong with ${p.name}?", { if (asked) asked = false else back() }) {
        BackHandler(asked) { asked = false }
        if (!asked) {
            Text("Tap everything you see.", color = muted)
            Symptom.entries.groupBy { it.group }.forEach { (group, list) ->
                Heading(group)
                FlowRow(horizontalArrangement = gap) { list.forEach { s -> Chip(s.label, s in seen) { seen = if (s in seen) seen - s else seen + s } } }
            }
            Heading("How is the soil, a finger deep?")
            FlowRow(horizontalArrangement = gap) { Soil.entries.forEach { s -> Chip(s.label, soil == s) { soil = s } } }
            Button({ asked = true }, Modifier.fillMaxWidth().height(52.dp), enabled = seen.isNotEmpty()) { Text("Find out") }
        } else {
            val found = diagnose(p, seen, soil, today)
            if (found.isEmpty()) Text("Nothing stands out. Check the soil and the underside of the leaves, and look again in a few days.")
            found.forEachIndexed { i, f ->
                Box1 {
                    Text(if (i == 0) "Most likely" else "Could also be", color = muted)
                    Text(f.cause.title, style = type.titleLarge)
                    Text("Because: " + f.why.joinToString("; ") { it.replaceFirstChar(Char::lowercase) } + ".", color = muted)
                    Text(f.cause.fix)
                    val done = f.cause.title in added
                    OutlinedButton({
                        // The watering changes once, however many of these you add.
                        val adjust = found.none { it.cause.title in added && it.cause.water != 0 }
                        added = added + f.cause.title
                        app.store.change { advise(p.id, f.cause, adjust, today) }
                    }, enabled = !done) { Text(if (done) "Added" else "Add to my to-dos") }
                    adviceDay(f.cause, today).let { if (it > today) Text("It goes on the list for ${dayText(it, today)}.", style = type.bodySmall, color = muted) }
                    if (f.cause.water != 0) Text("Adding it also makes Spira water ${if (f.cause.water > 0) "later and less" else "today and more"} often.", style = type.bodySmall, color = muted)
                }
            }
            Text("These are rules of thumb. Check the plant itself before doing anything drastic.", color = muted)
            OutlinedButton({ asked = false }) { Text("Change my answers") }
        }
    } }
}

// Light

private fun lightOf(lux: Float) = when { lux < 500 -> null; lux < 2000 -> Light.LOW; lux < 7000 -> Light.MEDIUM; lux < 20000 -> Light.BRIGHT; else -> Light.SUN }

@Composable
private fun LightScreen(app: SpiraApp, p: Plant?, today: Long, back: () -> Unit) {
    val context = LocalContext.current
    val sensors = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { sensors.getDefaultSensor(Sensor.TYPE_LIGHT) }
    var lux by remember { mutableStateOf<Float?>(null) }
    // Only while you look, and not in the background.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(sensor, owner) {
        val listen = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { lux = e.values[0] }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
        }
        val watch = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && sensor != null) sensors.registerListener(listen, sensor, SensorManager.SENSOR_DELAY_UI)
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) sensors.unregisterListener(listen)
        }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch); sensors.unregisterListener(listen) }
    }
    Page(if (p == null) "Light meter" else "Light for ${p.name}", back) {
        if (sensor == null) { Text("This phone has no light sensor."); return@Page }
        Text("Hold the phone where the leaves are, with the screen facing the window. Measure around the middle of the day.", color = muted)
        val now = lux
        val level = now?.let(::lightOf)
        Text(if (now == null) "…" else "${now.roundToInt()} lux", Modifier.fillMaxWidth().padding(top = 24.dp), style = type.displayMedium, textAlign = TextAlign.Center)
        Text(if (now == null) "Reading" else level?.label ?: "Very dim", Modifier.fillMaxWidth(), style = type.headlineSmall, textAlign = TextAlign.Center)
        Text(level?.hint ?: "Too dark for most plants to thrive", Modifier.fillMaxWidth(), color = muted, textAlign = TextAlign.Center)
        if (p != null && now != null) {
            val kind = p.kind
            Box1 {
                Text(when {
                    level == null || level < kind.least -> "Too dark for ${kind.name.lowercase()} right now. It likes ${kind.light.phrase}."
                    level > kind.light -> "Brighter than ${kind.name.lowercase()} likes. It likes ${kind.light.phrase}."
                    level < kind.light -> "It will manage here, but likes ${kind.light.phrase} best."
                    else -> "Just right for ${kind.name.lowercase()}."
                })
                val set = level ?: Light.LOW
                Button({ app.store.change { edit(p.id) { it.copy(light = set) }.reschedule(p.id, today).note(p.id, "Light measured: ${now.roundToInt()} lux", today) }; back() }) { Text("Save as ${set.label.lowercase()} light") }
            }
        }
        Text("A phone's sensor is rough, and light changes with the weather and the season.", color = muted)
    }
}

// Settings

@Composable
private fun SettingsScreen(app: SpiraApp, today: Long, back: () -> Unit) {
    val backup = app.backup
    val updates = app.updates
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<Data?>(null) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { if (it != null) backup.choose(it) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { found = backup.restore(uri); problem = if (found == null) "That isn't a backup from Spira." else null }
    }
    Page("Settings", back) {
        Heading("Reminders")
        Text(if (app.hasKlar()) "Klar shows what your plants need and reminds you. Tick it off in either app." else "Install Klar to get reminders. Spira itself sends none.", color = muted)

        Heading("Backup")
        Text("One file with your plants and photos, for example in Google Drive. Spira updates it after every change.", color = muted)
        backup.at?.let { Text("Last backup: $it") }
        backup.problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        FilledTonalButton({ create.launch("spira-backup.zip") }) { Text(if (backup.file == null) "Choose where to keep it" else "Choose another file") }
        OutlinedButton({ open.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Restore from a backup") }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Heading("Updates")
        Text("Version ${BuildConfig.VERSION_NAME}", color = muted)
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Look for new versions when Spira opens", Modifier.weight(1f)); Switch(updates.auto, { updates.automatic(it) }) }
        val now = updates.now
        FilledTonalButton({ updates.asked = false; updates.check() }, enabled = now.step == UpdateStep.IDLE || now.step == UpdateStep.FOUND) {
            Text(when (now.step) { UpdateStep.CHECKING -> "Looking…"; UpdateStep.DOWNLOADING -> "Downloading…"; UpdateStep.INSTALLING -> "Installing…"; else -> "Check now" })
        }
        if (now.step == UpdateStep.IDLE && now.checked && now.problem == null) Text("You have the newest version.", color = muted)
        now.found?.let { r -> Button({ updates.install(r) }, enabled = now.step == UpdateStep.FOUND) { Text("Update to ${r.name}") } }
        now.problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    val offer = backup.offer
    (found ?: offer?.second)?.let { data ->
        Confirm("Restore this backup?", "Plants in the backup: ${data.plants.size}. They take the place of the ones you have now (${app.store.data.plants.size}).", "Restore", { found = null; backup.offer = null }) {
            app.store.restore(data.tidy(today))
            offer?.let { backup.use(it.first) }
        }
    }
}

@Composable
private fun UpdatePopup(app: SpiraApp) {
    val updates = app.updates
    val now = updates.now
    val r = now.found
    if (r == null || now.step != UpdateStep.FOUND || updates.asked) return
    AlertDialog({ updates.asked = true }, title = { Text("Version ${r.name} is out") }, text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(r.notes.ifBlank { "A newer version of Spira." }) } },
        confirmButton = { Button({ updates.asked = true; updates.install(r) }) { Text("Update") } }, dismissButton = { TextButton({ updates.asked = true }) { Text("Later") } })
}
