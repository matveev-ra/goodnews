package com.ramzez.goodnews

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NewTerritoryScreen(data: TerritoryData, close: () -> Unit, create: (Zone, Territory) -> Unit) {
    var zoneText by rememberSaveable { mutableStateOf("") }
    var numberText by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AreaType.APARTMENTS) }
    var stepText by rememberSaveable { mutableStateOf(data.defaultStep(type).toString()) }
    val presets = if (type == AreaType.APARTMENTS) listOf(50, 100) else listOf(20)
    var custom by rememberSaveable { mutableStateOf(data.defaultStep(type) !in presets) }
    val zoneNumber = zoneText.toIntOrNull()?.takeIf { it > 0 }
    val existing = data.zones.find { it.number == zoneNumber }
    val step = existing?.step ?: stepText.toIntOrNull()?.takeIf { it > 0 }
    val customStep = if (existing == null) custom else existing.customStep == true
    val enteredNumber = numberText.toIntOrNull()
    val start = enteredNumber?.takeIf { step != null && allowsTerritoryStart(it, step, customStep) }
    val aboveStep = !customStep && enteredNumber != null && step != null && enteredNumber > step
    val numberError = numberText.isNotEmpty() && step != null && start == null
    val duplicate = data.territories.any { it.zoneNumber == zoneNumber && it.start == start }
    val canCreate = zoneNumber != null && start != null && !duplicate
    val errorColor = Color(0xFF9A3446)
    BackHandler(onBack = close)
    Scaffold(containerColor = SurfaceColor, topBar = {
        Row(Modifier.fillMaxWidth().background(Purple).statusBarsPadding().height(72.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            BackArrowButton(close)
            Text("Новый участок", Modifier.padding(start = 8.dp), color = Color.White, fontSize = 22.sp)
        }
    }, bottomBar = {
        Box(Modifier.fillMaxWidth().background(SurfaceColor).navigationBarsPadding().imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp, top = 8.dp)) {
            Button(onClick = {
                if (zoneNumber != null && start != null && step != null && !duplicate)
                    create(existing ?: Zone(zoneNumber, type, step, customStep = true.takeIf { customStep }),
                        Territory(zoneNumber, start))
            }, enabled = canCreate,
                colors = ButtonDefaults.buttonColors(disabledContainerColor = Color(0xFFE9E1F2), disabledContentColor = Color(0xFF60576B)),
                modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Создать участок") }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FormNumber("Номер зоны", zoneText, { zoneText = it })
            Text(
                if (existing != null) "Зона уже есть" else "Новая зона",
                fontSize = 13.sp,
                color = if (existing != null) Color(0xFF38664F) else Purple
            )
            if (existing == null) {
                SectionTitle("Тип территории")
                AreaType.entries.forEach { option ->
                    val selected = option == type
                    Surface(selected = selected, onClick = {
                        if (type != option) {
                            type = option
                            stepText = data.defaultStep(type).toString()
                            custom = data.defaultStep(type) !in (if (type == AreaType.APARTMENTS) listOf(50, 100) else listOf(20))
                        }
                    }, shape = RoundedCornerShape(14.dp), color = if (selected) Lavender else Color.White,
                        border = choiceBorder(selected)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(if (option == AreaType.APARTMENTS) R.drawable.ic_territory_building
                                else R.drawable.ic_territory_house), null, Modifier.size(24.dp), tint = if (selected) Purple else Color.DarkGray)
                            Text(option.label, Modifier.weight(1f).padding(horizontal = 12.dp))
                            Surface(shape = CircleShape, color = if (selected) Purple else Color.White, border = choiceBorder(selected)) {
                                Box(Modifier.size(21.dp), contentAlignment = Alignment.Center) {
                                    if (selected) Text("✓", fontSize = 14.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }
                SectionTitle("Шаг зоны")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (presets.map { "+$it" } + "Другой").forEachIndexed { index, label ->
                        val preset = presets.getOrNull(index)
                        val selected = if (preset == null) custom else !custom && stepText == preset.toString()
                        Surface(selected = selected, onClick = {
                            custom = preset == null
                            if (preset != null) stepText = preset.toString()
                        }, modifier = Modifier.weight(1f), shape = CircleShape, color = if (selected) Lavender else Color.White,
                            border = choiceBorder(selected)) {
                            Box(Modifier.heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
                                Text(if (selected) "✓   $label" else label, color = if (selected) Purple else Color.DarkGray)
                            }
                        }
                    }
                }
                if (custom) FormNumber("Другой шаг", stepText, { stepText = it })
            } else {
                ExistingZoneCard(existing, Modifier.padding(top = 8.dp))
                Text(
                    "Шаг закреплён за зоной № ${existing.number}.\nВсе участки в ней используют шаг +${existing.step}.",
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 36.dp),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            FormNumber("Мой номер", numberText, { numberText = it }, duplicate || numberError)
            Text(when {
                duplicate -> "Этот участок уже создан"
                step == null -> "Введите положительный шаг зоны"
                customStep -> "Введите положительное целое число"
                numberError -> "Введите целое число от 1 до $step"
                else -> "От 1 до $step включительно"
            }, modifier = Modifier.padding(start = 4.dp), fontSize = 13.sp,
                color = if (numberError || duplicate) errorColor else MaterialTheme.colorScheme.onSurfaceVariant)
            if (aboveStep) {
                val advice = if (existing == null && type == AreaType.APARTMENTS && step < 100 && enteredNumber <= 100) {
                    "Измените номер или выберите шаг +100."
                } else {
                    "Укажите номер от 1 до $step."
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFF9E8ED)
                ) {
                    Text("При шаге +$step номер $enteredNumber недоступен.\n$advice",
                        modifier = Modifier.padding(16.dp), color = errorColor, fontSize = 14.sp, lineHeight = 20.sp)
                }
            } else if (start != null && step != null) {
                Surface(shape = RoundedCornerShape(18.dp), color = Lavender, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if ((existing?.type ?: type) == AreaType.APARTMENTS) "Квартиры в каждом доме" else "Дома на каждой улице",
                            fontSize = 14.sp)
                        Text(addressSequenceLabel(start, step),
                            fontSize = 20.sp, color = Purple)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExistingZoneCard(zone: Zone, modifier: Modifier = Modifier) {
    val typeIcon = when (zone.type) {
        AreaType.APARTMENTS -> R.drawable.ic_territory_building
        AreaType.PRIVATE -> R.drawable.ic_territory_house
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFFFFEFF),
        border = choiceBorder(false)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(30.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(48.dp).background(Lavender, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(typeIcon), contentDescription = null, modifier = Modifier.size(24.dp), tint = Purple)
                }
                Text(zone.type.label, style = MaterialTheme.typography.titleSmall)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Шаг зоны", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                LockedStepBadge(zone.step)
            }
        }
    }
}

private fun choiceBorder(selected: Boolean) = BorderStroke(1.dp, if (selected) Purple else Color(0xFFE6DFED))

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(top = 8.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun FormNumber(label: String, value: String, change: (String) -> Unit, error: Boolean = false) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        shape = RoundedCornerShape(10.dp), isError = error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}
