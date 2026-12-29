package com.ramzez.goodnews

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val Purple = Color(0xFF6750A4)
internal val Lavender = Color(0xFFEDE5F8)
internal val SurfaceColor = Color(0xFFFBF7FD)
internal fun dateLabel(at: Long): String =
    SimpleDateFormat("d MMMM yyyy · HH:mm", Locale.forLanguageTag("ru-RU")).format(Date(at))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val store = TerritoryStore(this)
        val loaded = runCatching { store.read() }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Purple, primaryContainer = Lavender, surface = SurfaceColor)) {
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
    val updates = rememberAppUpdates()
    var peoplePage by rememberSaveable { mutableStateOf(false) }
    var territoryIndex by rememberSaveable { mutableIntStateOf(-1) }
    var groupIndex by rememberSaveable { mutableIntStateOf(-1) }
    var addressIndex by rememberSaveable { mutableIntStateOf(-1) }
    var addressSort by rememberSaveable { mutableStateOf(AddressSort.NUMBER_ASC) }
    var addressOutcomes by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var profileExpanded by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var visitId by rememberSaveable { mutableStateOf<String?>(null) }
    var quickIndex by rememberSaveable { mutableIntStateOf(-1) }
    var returnToList by rememberSaveable { mutableStateOf(false) }
    var pendingTerritoryDeletion by rememberSaveable { mutableIntStateOf(-1) }
    var pendingAddressDeletion by rememberSaveable { mutableIntStateOf(-1) }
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

    fun closeHistory() {
        addressIndex = -1
        if (peoplePage) {
            groupIndex = -1
            territoryIndex = -1
        }
    }

    fun back() {
        when {
            addressIndex >= 0 -> closeHistory()
            peoplePage -> peoplePage = false
            groupIndex >= 0 -> groupIndex = -1
            else -> territoryIndex = -1
        }
    }

    val addressTitle = if (address != null && zone != null) "${zone.type.addressLabel} ${address.number}" else ""
    val addressSubtitle = if (group != null) "${group.label} · Зона № ${territory.zoneNumber}" else ""
    val editing = if (dialog == "visit") address?.visits?.firstOrNull { it.id == visitId } else null
    val visitSubtitle = if (editing != null && zone != null && group != null)
        "Зона № ${zone.number} · ${group.label} · $addressTitle"
    else "$addressTitle · $addressSubtitle"

    fun closeVisit() {
        dialog = null
        visitId = null
        if (returnToList) addressIndex = -1
        returnToList = false
    }

    fun saveVisit(updatedAddress: Address, visit: Visit) {
        val updated = if (editing == null) updatedAddress.withNewVisit(visit) else updatedAddress.copy(
            visits = updatedAddress.visits.map { if (it.id == visit.id) visit else it }
        )
        if (replaceAddress(updated)) closeVisit()
    }

    if (address != null && dialog == "visit" && returnToList) {
        key(visitId) {
            VisitForm(address, visitSubtitle, editing, close = ::closeVisit, save = ::saveVisit)
        }
        return
    }

    if (dialog == "territory") {
        NewTerritoryScreen(data, { dialog = null }) { newZone, newTerritory ->
            val zones = if (data.zones.any { it.number == newZone.number }) data.zones else data.zones + newZone
            if (save(data.copy(zones = zones, territories = data.territories + newTerritory))) {
                territoryIndex = data.territories.lastIndex
                dialog = null
            }
        }
        return
    }

    BackHandler(territoryIndex >= 0 || peoplePage) { back() }
    if (peoplePage || territory == null || zone == null) {
        RootNavigationDrawer(
            peopleSelected = peoplePage,
            openTerritories = { peoplePage = false },
            openPeople = { peoplePage = true },
            openSettings = { dialog = "settings" }
        ) { openMenu ->
            if (peoplePage) {
                PeopleScreen(data, openMenu) { person ->
                    profileExpanded = false
                    territoryIndex = person.territoryIndex
                    groupIndex = person.groupIndex
                    addressIndex = person.addressIndex
                }
            } else {
                MyTerritoriesScreen(
                    data, open = { territoryIndex = it }, add = { dialog = "territory" },
                    openMenu = openMenu,
                    delete = { pendingTerritoryDeletion = it; dialog = "deleteTerritory" }
                )
            }
        }
    } else if (group == null) {
        ZoneGroupsScreen(territory, zone, back = ::back, add = { dialog = "group" }, open = {
            addressSort = AddressSort.NUMBER_ASC
            addressOutcomes = arrayListOf()
            groupIndex = it
        })
    } else {
        val next = group.next(territory.start, zone.step)
        val visibleAddresses = remember(group.addresses, addressSort, addressOutcomes) {
            orderedAddresses(group.addresses, addressSort, addressOutcomes)
        }
        Scaffold(
            containerColor = SurfaceColor,
            topBar = {
                TopAppBar(
                    title = { Text(group.label) },
                    navigationIcon = { BackArrowButton(::back) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Purple, titleContentColor = Color.White)
                )
            },
            bottomBar = {
                val label = if (zone.type == AreaType.APARTMENTS) "квартиру" else "дом"
                FixedAddButton("Добавить $label $next", enabled = next <= Int.MAX_VALUE) {
                    replaceGroup(group.copy(addresses = group.addresses + Address(next.toInt())))
                }
            }
        ) { padding ->
            key(territoryIndex, groupIndex) {
                Column(
                    Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ZoneNumberCard(territory.start, zone, showExample = true)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (zone.type == AreaType.APARTMENTS) "Квартиры" else "Дома",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { dialog = "manualAddress" },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("＋ Свой номер", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { dialog = "addressFilters" }) {
                            BadgedBox(badge = {
                                if (addressOutcomes.isNotEmpty() || addressSort != AddressSort.NUMBER_ASC) {
                                    Badge(containerColor = Purple)
                                }
                            }) {
                                Icon(
                                    painterResource(R.drawable.ic_address_filter),
                                    contentDescription = "Фильтр и сортировка",
                                    tint = Purple
                                )
                            }
                        }
                    }
                    if (visibleAddresses.isEmpty() && addressOutcomes.isNotEmpty()) {
                        Text("Нет адресов с выбранными итогами.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    visibleAddresses.forEach { (index, item) ->
                        key(item.number) {
                            AddressListRow(item, zone.type.addressLabel,
                                quick = { quickIndex = index; dialog = "quick" },
                                history = {
                                    if (item.visits.isEmpty()) {
                                        Toast.makeText(context, "Ещё нет посещений", Toast.LENGTH_SHORT).show()
                                    } else {
                                        profileExpanded = false
                                        addressIndex = index
                                    }
                                },
                                delete = { pendingAddressDeletion = item.number; dialog = "deleteAddress" },
                                edit = { visit ->
                                    addressIndex = index
                                    visitId = visit.id
                                    returnToList = true
                                    dialog = "visit"
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (updates.showPrompt && dialog == null && territoryIndex < 0) {
        UpdatePrompt(updates)
    }

    val visitInHistory = dialog == "visit" && !returnToList
    if (address != null && (dialog == null || visitInHistory)) {
        val historyTitle = if (peoplePage) "${address.personName} · $addressTitle" else addressTitle
        val historySubtitle = if (peoplePage) {
            "$addressSubtitle · Мой номер ${territory.start}"
        } else addressSubtitle
        AddressHistorySheet(address, historyTitle, historySubtitle,
            profileExpanded = profileExpanded,
            toggleProfile = { profileExpanded = !profileExpanded },
            close = ::closeHistory,
            changeName = { dialog = "name" },
            changeLanguage = { dialog = "language" },
            changeGender = { dialog = "gender" },
            changeAge = { dialog = "age" },
            addVisit = { visitId = null; dialog = "visit" },
            editVisit = { visitId = it.id; dialog = "visit" },
            deleteVisit = { visitId = it.id; dialog = "deleteVisit" },
            editor = if (visitInHistory) {
                {
                    key(visitId) {
                        VisitForm(address, visitSubtitle, editing, close = ::closeVisit,
                            inSheet = true, save = ::saveVisit)
                    }
                }
            } else null
        )
    }

    val close = { dialog = null; pendingTerritoryDeletion = -1; pendingAddressDeletion = -1 }
    when (dialog) {
        "addressFilters" -> if (group != null) {
            AddressFiltersSheet(group.addresses, addressSort, addressOutcomes, close) { sort, outcomes ->
                addressSort = sort
                addressOutcomes = ArrayList(outcomes)
                close()
            }
        }
        "manualAddress" -> if (group != null && zone != null) {
            ManualAddressDialog(group, zone.type, close) { number ->
                val updated = group.copy(addresses = group.addresses + Address(number, addedManually = true))
                if (replaceGroup(updated)) close()
            }
        }
        "quick" -> if (group != null && zone != null) {
            val item = group.addresses.getOrNull(quickIndex)
            if (item != null) QuickVisitDialog(
                title = "${zone.type.addressLabel} ${item.number}",
                subtitle = group.label,
                close = close,
                add = {
                    returnToList = addressIndex < 0
                    addressIndex = quickIndex
                    visitId = null
                    dialog = "visit"
                }
            ) { result, enteredText ->
                val visit = Visit(
                    VisitType.ATTEMPT,
                    conversation = false,
                    marks = listOf(result.label),
                    notes = enteredText.takeIf { result.detailLabel == null }.orEmpty(),
                    detail = enteredText.takeIf { result.detailLabel != null }
                )
                val updated = group.addresses.mapIndexed { index, old ->
                    if (index == quickIndex) item.withNewVisit(visit) else old
                }
                if (replaceGroup(group.copy(addresses = updated))) close()
            }
        }
        "settings" -> TerritorySettingsDialog(
            data, updates, close, editSteps = { dialog = "steps" },
            openFeedback = { dialog = "feedback" }, restore = ::save
        )
        "feedback" -> FeedbackDialog { dialog = "settings" }
        "steps" -> StepDialog(data, { dialog = "settings" }) { first, second, houses ->
            if (save(data.copy(apartmentStep = first, secondApartmentStep = second, privateStep = houses))) {
                dialog = "settings"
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
        "language" -> if (address != null) {
            val language = address.foreignLanguage.orEmpty()
            fun saveLanguage(value: String) {
                if (replaceAddress(address.copy(languageOverride = value))) close()
            }
            InputDialog(
                "Язык адреса", "Язык", initial = language, optional = true, close = close,
                removeLanguage = if (language.isNotEmpty()) ({ saveLanguage("") }) else null
            ) { value, _ -> saveLanguage(value) }
        }
        "gender", "age" -> if (address != null) {
            PersonDetailsDialog(address.personDetails, editGender = dialog == "gender", close = close) { person ->
                if (replaceAddress(address.copy(personOverride = person))) close()
            }
        }
        "deleteVisit" -> if (address != null) {
            val visit = address.visits.firstOrNull { it.id == visitId }
            if (visit != null) ConfirmDelete(
                "Удалить посещение?",
                "Запись от ${dateLabel(visit.at)} будет удалена из истории адреса.",
                close
            ) {
                if (replaceAddress(address.copy(visits = address.visits.filterNot { it.id == visit.id }))) close()
            }
        }
        "deleteAddress" -> if (group != null && zone != null) {
            val selected = group.addresses.firstOrNull { it.number == pendingAddressDeletion }
            if (selected != null) ConfirmDelete(
                "Удалить адрес?",
                "${zone.type.addressLabel} ${selected.number} · ${group.label}. Записи о посещениях этого адреса будут удалены.",
                close
            ) {
                if (replaceGroup(group.copy(addresses = group.addresses.filterNot { it.number == selected.number }))) close()
            }
        }
        "deleteTerritory" -> {
            val indexToDelete = if (pendingTerritoryDeletion >= 0) pendingTerritoryDeletion else territoryIndex
            val selected = data.territories.getOrNull(indexToDelete)
            if (selected != null) ConfirmDelete(
                "Удалить участок?",
                "Зона № ${selected.zoneNumber} · Мой номер ${selected.start}. Адреса и история этого участка будут удалены.",
                close
            ) {
                if (save(data.copy(territories = data.territories.filterIndexed { index, _ -> index != indexToDelete }))) {
                    territoryIndex = -1
                    close()
                }
            }
        }
    }
}

@Composable
private fun ManualAddressDialog(group: AddressGroup, type: AreaType, close: () -> Unit, add: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val number = input.toIntOrNull()?.takeIf { it > 0 }
    val error = when {
        input.isEmpty() -> null
        number == null -> "Введите положительное целое число."
        group.addresses.any { it.number == number } -> "Этот номер уже добавлен."
        else -> null
    }
    val apartment = type == AreaType.APARTMENTS
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (apartment) "Добавить квартиру" else "Добавить дом") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (apartment) "Номер квартиры" else "Номер дома") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } }
            )
        },
        confirmButton = {
            Button(enabled = number != null && error == null, onClick = { number?.let(add) }) {
                Text("Добавить")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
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
    optional: Boolean = false, close: () -> Unit,
    removeLanguage: (() -> Unit)? = null, submit: (String, String) -> Unit
) {
    var first by rememberSaveable { mutableStateOf(initial) }
    var second by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(first, { first = it }, label = { Text(label) }, singleLine = true)
            if (removeLanguage != null) TextButton(onClick = removeLanguage) { Text("Убрать язык") }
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
private fun StepDialog(data: TerritoryData, close: () -> Unit, save: (Int, Int, Int) -> Unit) {
    val (firstStep, secondStep) = data.apartmentSteps
    var firstApartment by rememberSaveable { mutableStateOf(firstStep.toString()) }
    var secondApartment by rememberSaveable { mutableStateOf(secondStep.toString()) }
    var houses by rememberSaveable { mutableStateOf(data.privateStep.toString()) }
    val first = firstApartment.toIntOrNull()?.takeIf { it > 0 }
    val second = secondApartment.toIntOrNull()?.takeIf { it > 0 }
    val houseStep = houses.toIntOrNull()?.takeIf { it > 0 }
    val duplicate = first != null && first == second
    AlertDialog(onDismissRequest = close, title = { Text("Шаги для новых зон") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Многоэтажные дома", style = MaterialTheme.typography.titleSmall)
            NumberField(firstApartment, "Вариант 1") { firstApartment = it }
            NumberField(secondApartment, "Вариант 2") { secondApartment = it }
            if (duplicate) {
                Text("Укажите два разных шага.", color = MaterialTheme.colorScheme.error)
            }
            Text("Частный сектор", style = MaterialTheme.typography.titleSmall)
            NumberField(houses, "Шаг частного сектора") { houses = it }
            Text("Для существующих зон применяется сохранённый шаг.")
        }
    }, confirmButton = {
        Button(
            enabled = first != null && second != null && houseStep != null && !duplicate,
            onClick = { if (first != null && second != null && houseStep != null && !duplicate) save(first, second, houseStep) }
        ) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}
