package com.ramzez.goodnews

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val Outline = Color(0xFFDDD3E5)
private val Muted = Color(0xFF60586A)
private val Danger = Color(0xFF9A1830)

@Composable
internal fun BackArrowButton(back: () -> Unit, tint: Color = Color.White) {
    IconButton(onClick = back) {
        Icon(painterResource(R.drawable.ic_back_arrow), contentDescription = "Назад",
            modifier = Modifier.size(28.dp), tint = tint)
    }
}

@Composable
internal fun VisitHeader(title: String, subtitle: String, back: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Purple).statusBarsPadding().padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        BackArrowButton(back)
        Column(Modifier.weight(1f).padding(start = 8.dp, end = 20.dp, top = 5.dp)) {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, fontSize = 14.sp, color = Color.White)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddressHistorySheet(
    address: Address,
    title: String,
    subtitle: String,
    profileExpanded: Boolean,
    toggleProfile: () -> Unit,
    close: () -> Unit,
    changeName: () -> Unit,
    changeLanguage: () -> Unit,
    changeGender: () -> Unit,
    changeAge: () -> Unit,
    addVisit: () -> Unit,
    editVisit: (Visit) -> Unit,
    deleteVisit: (Visit) -> Unit,
    editor: (@Composable () -> Unit)? = null
) {
    val height = LocalConfiguration.current.screenHeightDp.dp * 0.84f
    val historyScroll = rememberLazyListState()
    val editing by rememberUpdatedState(editor != null)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !editing || it != SheetValue.Hidden }
    )
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = sheetState,
        containerColor = SurfaceColor,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !editing)
    ) {
        if (editor != null) {
            Box(Modifier.fillMaxWidth().height(height)) { editor() }
            return@ModalBottomSheet
        }

        Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("История посещений", style = MaterialTheme.typography.titleLarge)
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                IconButton(onClick = close, modifier = Modifier.semantics { contentDescription = "Закрыть историю" }) {
                    Text("×", color = Purple, fontSize = 26.sp)
                }
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                state = historyScroll,
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "profile") {
                    val person = address.personDetails
                    PersonInfoSection(profileExpanded, toggleProfile) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
                            HorizontalDivider(color = Outline)
                            ProfileRow("Имя", address.name.ifBlank { "Не указано" }, "Изменить имя", changeName)
                            HorizontalDivider(color = Outline)
                            ProfileRow("Язык", address.foreignLanguage ?: "Не указан", "Изменить язык", changeLanguage)
                            HorizontalDivider(color = Outline)
                            ProfileRow("Пол", person.interlocutor?.label ?: "Не указан", "Изменить пол", changeGender)
                            HorizontalDivider(color = Outline)
                            ProfileRow("Возраст", person.ageSummary() ?: "Не указан", "Изменить возраст", changeAge)
                        }
                    }
                }
                if (address.history.isEmpty()) item { Text("Записей пока нет", color = Muted) }
                items(address.history, key = { it.id }) { visit ->
                    VisitHistoryCard(visit, edit = { editVisit(visit) }, delete = { deleteVisit(visit) })
                }
                item(key = "addVisit") {
                    VisitButton("Добавить посещение", addVisit, leading = "＋")
                }
            }
        }
    }
}

@Composable
private fun PersonInfoSection(
    expanded: Boolean,
    toggle: () -> Unit,
    outlined: Boolean = false,
    content: @Composable () -> Unit
) {
    Surface(
        color = if (outlined) Color.White else Lavender,
        shape = RoundedCornerShape(14.dp),
        border = if (outlined) BorderStroke(1.dp, Outline) else null
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().semantics {
                    stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто"
                }.clickable(role = Role.Button, onClick = toggle)
                    .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Информация о человеке", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Icon(
                    painterResource(R.drawable.ic_profile_chevron), contentDescription = null,
                    modifier = Modifier.size(20.dp).rotate(if (expanded) 90f else 0f),
                    tint = Purple
                )
            }
            if (expanded) content()
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String, editLabel: String, edit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(70.dp), style = MaterialTheme.typography.labelMedium, color = Muted)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = edit) {
            Icon(painterResource(R.drawable.ic_visit_edit), contentDescription = editLabel,
                modifier = Modifier.size(18.dp), tint = Purple)
        }
    }
}

private fun PersonDetails.ageSummary(): String? =
    if (interlocutor == Interlocutor.COUPLE) {
        listOfNotNull(age?.let { "Мужчина $it" }, partnerAge?.let { "Женщина $it" })
            .joinToString(" · ").ifEmpty { null }
    } else age?.toString()

@Composable
private fun VisitHistoryCard(visit: Visit, edit: () -> Unit, delete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(), color = Color.White,
        border = BorderStroke(1.dp, Outline), shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dateLabel(visit.at), fontSize = 12.sp, color = Muted)
                    Text(visit.type.label, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Box {
                    IconButton(onClick = { menu = true },
                        modifier = Modifier.semantics { contentDescription = "Действия с посещением" }) {
                        Text("⋮", color = Purple, fontSize = 24.sp)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Редактировать") }, onClick = { menu = false; edit() })
                        DropdownMenuItem(text = { Text("Удалить", color = Danger) }, onClick = { menu = false; delete() })
                    }
                }
            }
            if (visit.marks.isNotEmpty()) Text(visit.resultSummary(), fontSize = 14.sp, color = Purple)
            if (!visit.detail.isNullOrBlank()) Text(visit.detail, fontSize = 14.sp)
            val person = visit.personDetails
            val summary = listOfNotNull(person.interlocutor?.label, person.ageSummary()?.let { "Возраст · $it" })
                .joinToString(" · ")
            if (summary.isNotEmpty()) Text(summary, fontSize = 14.sp, color = Muted)
            if (visit.notes.isNotBlank()) Text(visit.notes, Modifier.padding(top = 4.dp), fontSize = 14.sp)
        }
    }
}

@Composable
internal fun VisitForm(
    address: Address, subtitle: String, editing: Visit?,
    close: () -> Unit, inSheet: Boolean = false, save: (Address, Visit) -> Unit
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(address.name) }
    val initialLanguage = address.foreignLanguage.orEmpty()
    var language by rememberSaveable { mutableStateOf(initialLanguage) }
    var type by rememberSaveable {
        mutableStateOf(when {
            editing == null -> address.nextType
            editing.conversation -> editing.type
            else -> VisitType.ATTEMPT
        })
    }
    val conversation = type != VisitType.ATTEMPT
    var personInfoExpanded by rememberSaveable { mutableStateOf(false) }
    val initialPerson = editing?.takeIf { it.conversation }?.personDetails ?: address.personDetails
    var person by rememberSaveable(stateSaver = PersonDetailsSaver) { mutableStateOf(initialPerson) }
    var notes by rememberSaveable { mutableStateOf(editing?.notes.orEmpty()) }
    var at by rememberSaveable { mutableLongStateOf(editing?.at ?: System.currentTimeMillis()) }
    var result by rememberSaveable {
        mutableStateOf(VisitResult.fromStored(editing?.marks?.singleOrNull()))
    }
    var detail by rememberSaveable { mutableStateOf(editing?.detail.orEmpty()) }
    var typeMenu by remember { mutableStateOf(false) }
    var resultMenu by remember { mutableStateOf(false) }
    val confirm = if (editing != null) "Сохранить изменения" else "Сохранить посещение"
    val selected = result
    val repeatAllowed = address.canRecordRepeat(excludingVisitId = editing?.id)
    val canSaveType = type != VisitType.REPEAT || repeatAllowed
    val hasRequiredOutcome = conversation || if (selected == null) {
        editing?.marks?.isNotEmpty() == true
    } else {
        selected.detailLabel == null || detail.isNotBlank() ||
            editing?.marks?.singleOrNull()?.let(VisitResult::fromStored) == selected && editing?.detail.isNullOrBlank()
    }

    fun submit() {
        val marks = if (conversation) emptyList() else selected?.let { listOf(it.label) } ?: editing?.marks.orEmpty()
        val savedDetail = detail.trim().takeIf { !conversation && selected?.detailLabel != null && it.isNotEmpty() }
        val recordedPerson = person.takeIf { conversation }
        val visit = (editing ?: Visit(type, conversation, marks)).copy(
            type = type,
            conversation = conversation,
            marks = marks,
            notes = notes.trim(),
            at = at,
            detail = savedDetail,
            interlocutor = recordedPerson?.interlocutor,
            maleAge = recordedPerson?.age.takeIf {
                recordedPerson?.interlocutor == Interlocutor.MAN || recordedPerson?.interlocutor == Interlocutor.COUPLE
            },
            femaleAge = when (recordedPerson?.interlocutor) {
                Interlocutor.WOMAN -> recordedPerson.age
                Interlocutor.COUPLE -> recordedPerson.partnerAge
                else -> null
            },
            unknownAge = recordedPerson?.age.takeIf { recordedPerson?.interlocutor == null }
        )
        val savedName = when {
            conversation -> name.trim()
            editing?.type == VisitType.FIRST -> ""
            else -> address.name
        }
        val updated = address.copy(
            name = savedName,
            languageOverride = if (conversation && language.trim() != initialLanguage) language.trim() else address.languageOverride,
            personOverride = when {
                !conversation && editing?.type == VisitType.FIRST -> PersonDetails()
                conversation && person != initialPerson -> person
                else -> address.personOverride
            }
        )
        save(updated, visit)
    }

    val title = if (editing != null) "Редактировать посещение" else "Добавить посещение"
    BackHandler(onBack = close)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = SurfaceColor,
        contentWindowInsets = if (inSheet) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (inSheet) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.Top) {
                    BackArrowButton(close, tint = Purple)
                    Column(Modifier.weight(1f).padding(top = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, style = MaterialTheme.typography.titleLarge)
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                }
            } else {
                VisitHeader(title, subtitle, close)
            }
        },
        bottomBar = {
            val insets = if (inSheet) WindowInsets.ime else WindowInsets.navigationBars.union(WindowInsets.ime)
            Box(
                Modifier.fillMaxWidth().background(SurfaceColor)
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) { VisitButton(confirm, ::submit, enabled = canSaveType && hasRequiredOutcome) }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (editing == null) {
                ValueField("Тип посещения", type.label)
            } else {
                Box {
                    ValueField("Тип посещения", type.label) { typeMenu = true }
                    DropdownMenu(typeMenu, onDismissRequest = { typeMenu = false }) {
                        VisitType.entries.filter { it != VisitType.REPEAT || repeatAllowed }.forEach { value ->
                            DropdownMenuItem(text = { Text(value.label) }, onClick = {
                                if (value == VisitType.ATTEMPT && editing.type == VisitType.FIRST) {
                                    name = ""
                                    person = PersonDetails()
                                }
                                type = value
                                typeMenu = false
                            })
                        }
                    }
                }
            }
            if (!canSaveType) {
                Text("Для повторного посещения нужно первое состоявшееся посещение.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (conversation) {
                val personFields: @Composable () -> Unit = {
                    VisitTextField("Имя · необязательно", name, { name = it }, singleLine = true)
                    FormLabel("Кто был дома · необязательно")
                    PersonChoices(person) { person = it }
                    PersonAgeFields(person) { person = it }
                    VisitTextField("Язык · необязательно", language, { language = it }, singleLine = true)
                }
                if (editing == null && type == VisitType.REPEAT) {
                    PersonInfoSection(
                        expanded = personInfoExpanded,
                        toggle = { personInfoExpanded = !personInfoExpanded },
                        outlined = true
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            personFields()
                        }
                    }
                } else {
                    personFields()
                }
            }
            if (!conversation) {
                Box {
                    ValueField("Выбрать итог посещения", selected?.label ?: editing?.takeIf { it.marks.isNotEmpty() }?.resultSummary() ?: "Выберите итог",
                        { resultMenu = true })
                    DropdownMenu(resultMenu, onDismissRequest = { resultMenu = false }) {
                        VisitResult.quickOptions.forEach { option ->
                            DropdownMenuItem(text = { Text(option.label) }, leadingIcon = { VisitResultIcon(option) },
                                onClick = {
                                    if (result != option) detail = ""
                                    result = option
                                    resultMenu = false
                                })
                        }
                    }
                }
                VisitDetailField(selected, detail) { detail = it }
            }
            ValueField("Дата и время", dateLabel(at), {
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
            })
            VisitTextField("Заметки · необязательно", notes, { notes = it }, singleLine = false)
        }
    }
}

@Composable
private fun FormLabel(value: String) {
    Text(value, Modifier.padding(top = 6.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Muted)
}

@Composable
private fun VisitButton(label: String, click: () -> Unit, enabled: Boolean = true, leading: String? = null) {
    Button(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        if (leading != null) {
            Text(leading, fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ValueField(label: String, value: String, click: (() -> Unit)? = null) {
    val modifier = Modifier.fillMaxWidth()
    Surface(modifier = if (click == null) modifier else modifier.clickable(onClick = click),
        shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Outline)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Purple)
                Text(value, fontSize = 16.sp)
            }
            if (click != null) Text("⌄", fontSize = 18.sp, color = Purple)
        }
    }
}

@Composable
private fun visitFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
    unfocusedBorderColor = Outline, unfocusedLabelColor = Purple
)

@Composable
private fun VisitTextField(label: String, value: String, change: (String) -> Unit, singleLine: Boolean) {
    OutlinedTextField(
        value, change, modifier = Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = singleLine, minLines = if (singleLine) 1 else 4,
        shape = RoundedCornerShape(14.dp),
        colors = visitFieldColors()
    )
}

private val PersonDetailsSaver = listSaver<PersonDetails, Any?>(
    save = { listOf(it.interlocutor?.name, it.age, it.partnerAge) },
    restore = { PersonDetails((it[0] as String?)?.let(Interlocutor::valueOf), it[1] as Int?, it[2] as Int?) }
)

@Composable
internal fun PersonDetailsDialog(
    initial: PersonDetails, editGender: Boolean, close: () -> Unit, save: (PersonDetails) -> Unit
) {
    var person by rememberSaveable(stateSaver = PersonDetailsSaver) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (editGender) "Пол" else "Возраст") },
        text = {
            if (editGender) PersonChoices(person) { person = it }
            else PersonAgeFields(person) { person = it }
        },
        confirmButton = { Button(onClick = { save(person) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
}

@Composable
private fun PersonChoices(person: PersonDetails, change: (PersonDetails) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Interlocutor.entries.forEach { option ->
            val symbol = when (option) {
                Interlocutor.MAN -> "♂"
                Interlocutor.WOMAN -> "♀"
                Interlocutor.COUPLE -> "♂ ♀"
            }
            VisitChip(option.label, selected = person.interlocutor == option, modifier = Modifier.weight(1f),
                icon = symbol) {
                change(person.withInterlocutor(if (person.interlocutor == option) null else option))
            }
        }
    }
}

@Composable
private fun PersonAgeFields(person: PersonDetails, change: (PersonDetails) -> Unit) {
    if (person.interlocutor == Interlocutor.COUPLE) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AgeField("Возраст мужчины · необязательно", person.age) { change(person.copy(age = it)) }
            AgeField("Возраст женщины · необязательно", person.partnerAge) { change(person.copy(partnerAge = it)) }
        }
    } else {
        AgeField("Возраст · необязательно", person.age) { change(person.copy(age = it)) }
    }
}

@Composable
private fun AgeField(label: String, value: Int?, change: (Int?) -> Unit) {
    OutlinedTextField(
        value = value?.toString().orEmpty(),
        onValueChange = { input ->
            if (input.isEmpty()) change(null)
            else if (input.all { it in '0'..'9' }) input.toIntOrNull()?.let { change(it) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = visitFieldColors()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisitChip(label: String, selected: Boolean, modifier: Modifier, icon: String? = null, click: () -> Unit) {
    Surface(
        selected = selected, onClick = click, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp), color = if (selected) Lavender else Color.White,
        border = BorderStroke(1.dp, if (selected) Purple else Outline)
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (icon != null) Text(icon, fontSize = 22.sp, color = Purple)
            Text(label, fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                color = if (selected) Purple else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}
