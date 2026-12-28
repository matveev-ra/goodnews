package com.ramzez.goodnews

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun QuickVisitDialog(
    title: String, subtitle: String, close: () -> Unit, add: () -> Unit,
    save: (VisitResult, String) -> Unit
) {
    var selection by rememberSaveable { mutableStateOf<VisitResult?>(null) }
    var enteredText by rememberSaveable { mutableStateOf("") }
    val result = selection
    AlertDialog(
        onDismissRequest = close, containerColor = SurfaceColor,
        title = { Column { Text(title); Text(subtitle, style = MaterialTheme.typography.bodyMedium) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = add, modifier = Modifier.fillMaxWidth()) { Text("＋  Добавить посещение") }
                Text("Итог посещения", style = MaterialTheme.typography.titleSmall)
                Column(Modifier.weight(1f, fill = false).heightIn(max = 350.dp)
                    .verticalScroll(rememberScrollState()).selectableGroup()) {
                    VisitResult.quickOptions.forEach { option ->
                        val selected = option == result
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (selected) Lavender else Color.Transparent, RoundedCornerShape(12.dp))
                                .selectable(selected, role = Role.RadioButton, onClick = {
                                    if (selection != option) {
                                        selection = option
                                        enteredText = ""
                                    }
                                }).heightIn(min = 45.dp).padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VisitResultIcon(option)
                            Text(option.label, Modifier.weight(1f).padding(horizontal = 10.dp),
                                color = MaterialTheme.colorScheme.onSurface)
                            RadioButton(selected = selected, onClick = null, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                if (result != null && result.detailLabel == null) {
                    OutlinedTextField(
                        value = enteredText,
                        onValueChange = { enteredText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Заметка · необязательно") },
                        maxLines = 3
                    )
                } else {
                    VisitDetailField(result, enteredText) { enteredText = it }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = result != null && (result.detailLabel == null || enteredText.isNotBlank()),
                onClick = { if (result != null) save(result, enteredText.trim()) }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
}

@Composable
internal fun VisitDetailField(result: VisitResult?, detail: String, change: (String) -> Unit) {
    val label = result?.detailLabel ?: return
    OutlinedTextField(detail, change, Modifier.fillMaxWidth(), label = { Text(label) }, maxLines = 3)
}

@Composable
internal fun VisitResultIcon(result: VisitResult) {
    OutcomeIcon(result.drawable())
}

@Composable
private fun OutcomeIcon(resource: Int, modifier: Modifier = Modifier.size(22.dp), description: String? = null) {
    Icon(painterResource(resource), contentDescription = description, modifier = modifier, tint = VisitedTint)
}

internal val VisitedTint = Color(0xFF226D62)
internal val VisitedBadge = Color(0xFFDDF0EB)

private fun Visit.addressResultIcon(): Int? {
    if (conversation) {
        return if (type == VisitType.REPEAT) R.drawable.ic_visit_repeat else R.drawable.ic_visit_first
    }
    return VisitResult.fromStored(marks.firstOrNull())?.drawable()
}

private fun VisitResult.drawable(): Int =
    when (this) {
        VisitResult.ABSENT -> R.drawable.ic_territory_house
        VisitResult.NO_INTEREST -> R.drawable.ic_visit_no_interest
        VisitResult.NO_TIME -> R.drawable.ic_visit_clock
        VisitResult.NO_ANSWER -> R.drawable.ic_visit_eye
        VisitResult.INTERCOM -> R.drawable.ic_visit_intercom
        VisitResult.LETTER -> R.drawable.ic_visit_letter
        VisitResult.LANGUAGE -> R.drawable.ic_visit_language
        VisitResult.REFUSAL -> R.drawable.ic_visit_refusal
        VisitResult.RUDE_REFUSAL -> R.drawable.ic_visit_warning
        VisitResult.ALWAYS_CLOSED -> R.drawable.ic_territory_lock
        VisitResult.NON_RESIDENTIAL -> R.drawable.ic_territory_building
        VisitResult.OTHER -> R.drawable.ic_visit_edit
    }

@Composable
internal fun AddressListRow(
    address: Address, addressLabel: String, quick: () -> Unit,
    history: () -> Unit, edit: (Visit) -> Unit, delete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val visits = address.history
    val last = visits.firstOrNull()
    val border = if (address.hasFirstConversation) BorderStroke(2.dp, Color(0xFF45996C))
        else BorderStroke(1.dp, Color(0xFFE9E0F2))
    Surface(color = Color.White, shape = RoundedCornerShape(16.dp), border = border) {
        Column(Modifier.fillMaxWidth().clickable(
            onClickLabel = "Открыть историю посещений", onClick = history
        ).padding(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(onClick = quick, shape = RoundedCornerShape(12.dp),
                    color = if (last == null) Lavender else VisitedBadge,
                    modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                        .semantics { contentDescription = "$addressLabel ${address.number}" }) {
                    Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                        Text(address.number.toString(), color = if (last == null) Purple else VisitedTint, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (last != null && address.name.isNotBlank()) Text(address.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        last?.addressResultIcon()?.let { icon ->
                            OutcomeIcon(icon)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(last?.resultSummary() ?: "Ещё не посещали", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (last != null) address.foreignLanguage?.let { language ->
                        Text(language, color = VisitedTint, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (last != null) Text(
                        SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("ru-RU")).format(Date(last.at)),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Box {
                        IconButton(onClick = { expanded = true },
                            modifier = Modifier.semantics { contentDescription = "Действия · $addressLabel ${address.number}" }) {
                            Text("⋮", fontSize = 23.sp, color = Purple)
                        }
                        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                            if (last != null) DropdownMenuItem(text = { Text("Редактировать последнее посещение") },
                                onClick = { expanded = false; edit(last) })
                            DropdownMenuItem(
                                text = { Text("Удалить адрес", color = MaterialTheme.colorScheme.error) },
                                onClick = { expanded = false; delete() }
                            )
                        }
                    }
                }
            }

            if (visits.size > 1) VisitHistoryIcons(visits)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisitHistoryIcons(newestFirst: List<Visit>) {
    HorizontalDivider(Modifier.padding(top = 4.dp, bottom = 7.dp), color = Color(0xFFE9E0F2))
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        newestFirst.asReversed().forEach { visit ->
            OutcomeIcon(
                visit.addressResultIcon() ?: R.drawable.ic_visit_history_entry,
                modifier = Modifier.size(16.dp),
                description = "${dateLabel(visit.at)} · ${visit.resultSummary()}"
            )
        }
    }
}
