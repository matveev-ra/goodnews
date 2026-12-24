package com.ramzez.goodnews

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val Purple = Color(0xFF6750A4)
private val Lavender = Color(0xFFEDE5F8)
private val Surface = Color(0xFFFBF7FD)
private fun dateLabel(at: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = TerritoryStore(this)
        val loaded = runCatching { store.read() }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Purple, primaryContainer = Lavender, surface = Surface)) {
                if (loaded.isSuccess) TerritoryApp(loaded.getOrThrow(), store)
                else Scaffold { padding ->
                    Text("Не удалось открыть хранилище участков.", Modifier.padding(padding).padding(24.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TerritoryApp(initial: TerritoryData, store: TerritoryStore) {
    var data by remember { mutableStateOf(initial) }
    var territoryIndex by rememberSaveable { mutableIntStateOf(-1) }
    var groupIndex by rememberSaveable { mutableIntStateOf(-1) }
    var addressIndex by rememberSaveable { mutableIntStateOf(-1) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var visitId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val territory = data.territories.getOrNull(territoryIndex)
    val zone = data.zones.firstOrNull { it.number == territory?.zoneNumber }
    val group = territory?.groups?.getOrNull(groupIndex)
    val address = group?.addresses?.getOrNull(addressIndex)

    fun save(updated: TerritoryData): Boolean {
        return runCatching { store.write(updated) }.fold(
            onSuccess = { data = updated; true },
            onFailure = { Toast.makeText(context, "Не удалось сохранить изменения", Toast.LENGTH_SHORT).show(); false }
        )
    }

    fun replaceTerritory(updated: Territory): Boolean = save(data.copy(
        territories = data.territories.mapIndexed { index, old -> if (index == territoryIndex) updated else old }
    ))

    fun replaceGroup(updated: AddressGroup): Boolean {
        val current = territory ?: return false
        return replaceTerritory(current.copy(groups = current.groups.mapIndexed { index, old ->
            if (index == groupIndex) updated else old
        }))
    }

    fun replaceAddress(updated: Address): Boolean {
        val current = group ?: return false
        return replaceGroup(current.copy(addresses = current.addresses.mapIndexed { index, old ->
            if (index == addressIndex) updated else old
        }))
    }

    fun back() {
        when {
            addressIndex >= 0 -> addressIndex = -1
            groupIndex >= 0 -> groupIndex = -1
            else -> territoryIndex = -1
        }
    }

    BackHandler(territoryIndex >= 0) { back() }
    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = { Text(when {
                    address != null && zone != null -> "${zone.type.addressLabel} ${address.number}"
                    group != null -> group.label
                    territory != null -> "Зона № ${territory.zoneNumber}"
                    else -> "Good News"
                }) },
                navigationIcon = {
                    if (territory != null) TextButton(onClick = ::back) { Text("‹ Назад", color = Color.White) }
                },
                actions = {
                    if (territory == null) TextButton(onClick = { dialog = "settings" }) {
                        Text("Настройки", color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Purple, titleContentColor = Color.White)
            )
        }
    ) { padding ->
        key(territoryIndex, groupIndex, addressIndex) {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    territory == null || zone == null -> {
                        Text("Мои участки", style = MaterialTheme.typography.headlineSmall)
                        Button(onClick = { dialog = "territory" }) { Text("＋ Добавить участок") }
                        if (data.territories.isEmpty()) Text("Здесь появятся назначенные тебе участки.")
                        data.territories.forEachIndexed { index, item ->
                            val itemZone = data.zones.first { it.number == item.zoneNumber }
                            RowCard("Зона № ${item.zoneNumber} · Мой номер ${item.start}",
                                "${itemZone.type.label} · +${itemZone.step}") { territoryIndex = index }
                        }
                    }
                    group == null -> {
                        Text("${zone.type.label} · Мой номер ${territory.start} · +${zone.step}")
                        Button(onClick = { dialog = "group" }) { Text("＋ Добавить ${zone.type.groupLabel}") }
                        territory.groups.forEachIndexed { index, item ->
                            RowCard(item.label, "Посещали ${item.addresses.count { it.visits.isNotEmpty() }} из ${item.addresses.size}") {
                                groupIndex = index
                            }
                        }
                        TextButton(onClick = { dialog = "deleteTerritory" }) { Text("Удалить участок") }
                    }
                    address == null -> {
                        Text("Мой номер ${territory.start} · Шаг +${zone.step}")
                        Text("Посещали ${group.addresses.count { it.visits.isNotEmpty() }} из ${group.addresses.size}")
                        group.addresses.forEachIndexed { index, item ->
                            val last = item.history.firstOrNull()
                            val result = last?.let { it.marks.joinToString(" · ").ifEmpty { it.type.label } }
                            val person = item.name.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                            val conversation = if (item.hasConversation) "  ↻" else ""
                            RowCard("${zone.type.addressLabel} ${item.number}$person$conversation",
                                if (last == null) "Ещё не посещали" else "$result\n${dateLabel(last.at)}") {
                                addressIndex = index
                            }
                        }
                        val next = group.next(territory.start, zone.step)
                        Button(
                            enabled = next <= Int.MAX_VALUE,
                            onClick = { replaceGroup(group.copy(addresses = group.addresses + Address(next.toInt()))) }
                        ) { Text("＋ Добавить ${if (zone.type == AreaType.APARTMENTS) "квартиру" else "дом"} $next") }
                    }
                    else -> {
                        Text(group.label)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(address.name.ifBlank { "Имя не указано" }, Modifier.weight(1f))
                            TextButton(onClick = { dialog = "name" }) { Text("Изменить имя") }
                        }
                        Button(onClick = { visitId = null; dialog = "visit" }) { Text("＋ Добавить посещение") }
                        OutlinedButton(onClick = { dialog = "quick" }) { Text("Быстрые отметки") }
                        Text("История посещений", style = MaterialTheme.typography.titleLarge)
                        if (address.visits.isEmpty()) Text("Записей пока нет")
                        address.history.forEach { visit ->
                            val details = listOf(dateLabel(visit.at), visit.marks.joinToString(" · "), visit.notes)
                                .filter { it.isNotBlank() }.joinToString("\n")
                            RowCard(visit.type.label + "  ⋮", details) { visitId = visit.id; dialog = "visitActions" }
                        }
                        TextButton(onClick = { dialog = "deleteAddress" }) { Text("Удалить адрес") }
                    }
                }
            }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        "settings" -> StepDialog(data, close) { apartments, houses ->
            if (save(data.copy(apartmentStep = apartments, privateStep = houses))) close()
        }
        "territory" -> NewTerritoryDialog(data, close) { newZone, newTerritory ->
            val zones = if (data.zones.any { it.number == newZone.number }) data.zones else data.zones + newZone
            if (save(data.copy(zones = zones, territories = data.territories + newTerritory))) {
                territoryIndex = data.territories.lastIndex
                close()
            }
        }
        "group" -> if (territory != null && zone != null) {
            val apartment = zone.type == AreaType.APARTMENTS
            InputDialog("Добавить ${zone.type.groupLabel}", if (apartment) "Улица" else "Название улицы",
                secondLabel = if (apartment) "Номер дома" else null, close = close) { street, number ->
                val label = if (apartment) "ул. $street, дом $number" else street
                if (territory.groups.any { it.label.equals(label, ignoreCase = true) }) {
                    Toast.makeText(context, "Этот адрес уже добавлен", Toast.LENGTH_SHORT).show()
                } else if (replaceTerritory(territory.copy(groups = territory.groups + AddressGroup(label)))) close()
            }
        }
        "name" -> if (address != null) {
            InputDialog("Имя", "Имя · необязательно", initial = address.name, optional = true, close = close) { name, _ ->
                if (replaceAddress(address.copy(name = name))) close()
            }
        }
        "quick", "visit" -> if (address != null) {
            val editing = address.visits.firstOrNull { it.id == visitId }.takeIf { dialog == "visit" }
            VisitDialog(address, editing, quick = dialog == "quick", close = close) { name, visit ->
                val visits = if (editing == null) address.visits + visit else
                    address.visits.map { if (it.id == visit.id) visit else it }
                if (replaceAddress(address.copy(name = name, visits = visits))) close()
            }
        }
        "visitActions" -> AlertDialog(onDismissRequest = close, title = { Text("Действия с записью") },
            confirmButton = { TextButton(onClick = { dialog = "visit" }) { Text("Редактировать") } },
            dismissButton = { TextButton(onClick = { dialog = "deleteVisit" }) { Text("Удалить") } })
        "deleteVisit" -> if (address != null) ConfirmDelete("Удалить посещение?", "Эта запись будет удалена из истории адреса.", close) {
            if (replaceAddress(address.copy(visits = address.visits.filterNot { it.id == visitId }))) close()
        }
        "deleteAddress" -> if (group != null) ConfirmDelete("Удалить адрес?", "История посещений этого адреса будет удалена.", close) {
            if (replaceGroup(group.copy(addresses = group.addresses.filterIndexed { index, _ -> index != addressIndex }))) {
                addressIndex = -1
                close()
            }
        }
        "deleteTerritory" -> if (territory != null) ConfirmDelete("Удалить участок?",
            "Зона № ${territory.zoneNumber} · Мой номер ${territory.start}. Адреса и история этого участка будут удалены.", close) {
            if (save(data.copy(territories = data.territories.filterIndexed { index, _ -> index != territoryIndex }))) {
                territoryIndex = -1
                close()
            }
        }
    }
}

@Composable
private fun RowCard(title: String, subtitle: String, open: () -> Unit) {
    Card(onClick = open, modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Lavender)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ConfirmDelete(title: String, description: String, close: () -> Unit, delete: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = { Text(description) },
        confirmButton = { Button(onClick = delete) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun InputDialog(
    title: String, label: String, secondLabel: String? = null, initial: String = "",
    optional: Boolean = false, close: () -> Unit, submit: (String, String) -> Unit
) {
    var first by rememberSaveable { mutableStateOf(initial) }
    var second by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(first, { first = it }, label = { Text(label) }, singleLine = true)
            if (secondLabel != null) {
                OutlinedTextField(second, { second = it }, label = { Text(secondLabel) }, singleLine = true,
                    isError = ',' in second, supportingText = { if (',' in second) Text("Укажи номер одного дома") })
            }
        }
    }, confirmButton = {
        Button(onClick = { submit(first.trim(), second.trim()) },
            enabled = (optional || first.isNotBlank()) && (secondLabel == null || second.isNotBlank() && ',' !in second)) {
            Text("Сохранить")
        }
    }, dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun NumberField(value: String, label: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, modifier = Modifier.fillMaxWidth(), label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
}

@Composable
private fun StepDialog(data: TerritoryData, close: () -> Unit, save: (Int, Int) -> Unit) {
    var apartments by rememberSaveable { mutableStateOf(data.apartmentStep.toString()) }
    var houses by rememberSaveable { mutableStateOf(data.privateStep.toString()) }
    val a = apartments.toIntOrNull()?.takeIf { it > 0 }
    val h = houses.toIntOrNull()?.takeIf { it > 0 }
    AlertDialog(onDismissRequest = close, title = { Text("Шаг для новых зон") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(apartments, "Многоэтажные дома") { apartments = it }
            NumberField(houses, "Частный сектор") { houses = it }
            Text("Для существующих зон применяется сохранённый шаг.")
        }
    }, confirmButton = {
        Button(enabled = a != null && h != null, onClick = { if (a != null && h != null) save(a, h) }) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun NewTerritoryDialog(data: TerritoryData, close: () -> Unit, create: (Zone, Territory) -> Unit) {
    var numberText by rememberSaveable { mutableStateOf("") }
    var startText by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AreaType.APARTMENTS) }
    var stepText by rememberSaveable { mutableStateOf(data.defaultStep(type).toString()) }
    val number = numberText.toIntOrNull()?.takeIf { it > 0 }
    val old = data.zones.firstOrNull { it.number == number }
    val step = old?.step ?: stepText.toIntOrNull()?.takeIf { it > 0 }
    val start = startText.toIntOrNull()?.takeIf { step != null && it in 1..step }
    val duplicate = data.territories.any { it.zoneNumber == number && it.start == start }
    AlertDialog(onDismissRequest = close, title = { Text("Добавить участок") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(numberText, "Номер зоны") { numberText = it }
            if (old == null) {
                AreaType.entries.forEach { candidate ->
                    FilterChip(selected = type == candidate, onClick = {
                        type = candidate
                        stepText = data.defaultStep(candidate).toString()
                    }, label = { Text(candidate.label) })
                }
                if (type == AreaType.APARTMENTS) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("50", "100").forEach { value ->
                        FilterChip(selected = stepText == value, onClick = { stepText = value }, label = { Text("+$value") })
                    }
                }
                NumberField(stepText, "Шаг зоны") { stepText = it }
            } else Text("${old.type.label} · Шаг зоны +${old.step}")
            NumberField(startText, if (step == null) "Мой номер" else "Мой номер · 1–$step") { startText = it }
            if (duplicate) Text("Этот участок уже создан", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        Button(enabled = number != null && start != null && !duplicate, onClick = {
            if (number != null && start != null && step != null) {
                create(old ?: Zone(number, type, step), Territory(number, start))
            }
        }) { Text("Создать") }
    }, dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun VisitDialog(
    address: Address, editing: Visit?, quick: Boolean, close: () -> Unit, save: (String, Visit) -> Unit
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(address.name) }
    var type by rememberSaveable { mutableStateOf(editing?.type ?: if (quick && !address.hasConversation) VisitType.ATTEMPT else address.nextType) }
    var conversation by rememberSaveable { mutableStateOf(editing?.conversation ?: !quick) }
    var notes by rememberSaveable { mutableStateOf(editing?.notes.orEmpty()) }
    var at by rememberSaveable { mutableLongStateOf(editing?.at ?: System.currentTimeMillis()) }
    var marks by rememberSaveable { mutableStateOf(ArrayList(editing?.marks.orEmpty())) }
    val title = when {
        quick -> "Быстрые отметки"
        editing != null -> "Редактировать посещение"
        else -> "Добавить посещение"
    }
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!quick) {
                Text("Тип посещения", style = MaterialTheme.typography.labelLarge)
                VisitType.entries.filter { it != VisitType.ATTEMPT || type == VisitType.ATTEMPT }.forEach { value ->
                    FilterChip(selected = type == value, onClick = { type = value }, label = { Text(value.label) })
                }
                OutlinedTextField(name, { name = it }, label = { Text("Имя · необязательно") }, singleLine = true)
                TextButton(onClick = {
                    val calendar = Calendar.getInstance().apply { timeInMillis = at }
                    DatePickerDialog(context, { _, year, month, day ->
                        calendar.set(year, month, day)
                        TimePickerDialog(context, { _, hour, minute ->
                            calendar.set(Calendar.HOUR_OF_DAY, hour)
                            calendar.set(Calendar.MINUTE, minute)
                            calendar.set(Calendar.SECOND, 0)
                            calendar.set(Calendar.MILLISECOND, 0)
                            at = calendar.timeInMillis
                        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
                    }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                }) { Text(dateLabel(at)) }
                FilterChip(selected = conversation, onClick = {
                    conversation = true
                    if (type == VisitType.ATTEMPT) type = address.nextType
                }, label = { Text("Состоялся разговор") })
                FilterChip(selected = !conversation, onClick = { conversation = false }, label = { Text("Не удалось поговорить") })
            }
            if (!conversation) visitMarks.forEach { mark ->
                FilterChip(selected = mark in marks, onClick = {
                    marks = ArrayList(when {
                        mark in marks -> marks - mark
                        mark == "Не существует" -> listOf(mark)
                        mark == "Нет дома" -> marks - "Не существует" - "Дома, но не открыли" + mark
                        mark == "Дома, но не открыли" -> marks - "Не существует" - "Нет дома" + mark
                        else -> marks - "Не существует" + mark
                    })
                }, label = { Text(mark) })
            }
            if (!quick) OutlinedTextField(notes, { notes = it }, label = { Text("Заметки · необязательно") }, minLines = 2)
        }
    }, confirmButton = {
        Button(enabled = conversation || marks.isNotEmpty(), onClick = {
            val result = if (conversation) emptyList() else marks.toList()
            val recorded = editing?.copy(type = type, conversation = conversation, marks = result, notes = notes.trim(), at = at)
                ?: Visit(type, conversation, result, notes.trim(), at)
            save(name.trim(), recorded)
        }) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}
