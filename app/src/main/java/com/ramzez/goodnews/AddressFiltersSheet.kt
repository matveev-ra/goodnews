package com.ramzez.goodnews

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddressFiltersSheet(
    addresses: List<Address>,
    currentSort: AddressSort,
    currentOutcomes: List<String>,
    close: () -> Unit,
    apply: (AddressSort, List<String>) -> Unit
) {
    var sort by rememberSaveable { mutableStateOf(currentSort) }
    var outcomes by rememberSaveable { mutableStateOf(ArrayList(currentOutcomes)) }
    val options = remember(addresses, currentOutcomes) {
        val known = listOf(UnvisitedLabel, VisitType.FIRST.label, VisitType.REPEAT.label) +
            VisitResult.quickOptions.map { it.label }
        val recorded = addresses.flatMap { it.visits.maxByOrNull(Visit::at).outcomeLabels() }
        (known + recorded + currentOutcomes).distinct()
    }

    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceColor
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Фильтр и сортировка", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(
                    onClick = close,
                    modifier = Modifier.semantics { contentDescription = "Закрыть фильтр" }
                ) { Text("×", color = Purple, style = MaterialTheme.typography.headlineSmall) }
            }
            Text("Сортировка", style = MaterialTheme.typography.titleSmall)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AddressSort.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { option ->
                            FilterChip(
                                selected = option == sort,
                                onClick = { sort = option },
                                label = { Text(option.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Итог последнего посещения", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (outcomes.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Text("Выбрано ${outcomes.size}", style = MaterialTheme.typography.labelSmall)
                }
            }
            LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 230.dp)) {
                items(options, key = { it }) { outcome ->
                    val checked = outcome in outcomes
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(checked, role = Role.Checkbox, onValueChange = { selected ->
                                outcomes = ArrayList(if (selected) outcomes + outcome else outcomes - outcome)
                            })
                            .heightIn(min = 45.dp).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(outcome, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Checkbox(checked, onCheckedChange = null)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { apply(AddressSort.NUMBER_ASC, emptyList()) }) { Text("Сбросить") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { apply(sort, outcomes) }, modifier = Modifier.weight(1f)) { Text("Применить") }
            }
        }
    }
}
