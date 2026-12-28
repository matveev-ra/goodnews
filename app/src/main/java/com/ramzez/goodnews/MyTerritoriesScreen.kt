package com.ramzez.goodnews

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CardBorder = Color(0xFFE9E0F2)
private val CardSurface = Color(0xFFFFFEFF)
private val TextColor = Color(0xFF211B2C)
private val MutedText = Color(0xFF60586A)

@Composable
internal fun MyTerritoriesScreen(
    data: TerritoryData,
    open: (Int) -> Unit,
    add: () -> Unit,
    openMenu: () -> Unit,
    delete: (Int) -> Unit
) {
    val zones = remember(data.zones) { data.zones.associateBy { it.number } }
    Scaffold(
        containerColor = SurfaceColor,
        topBar = { RootAppBar("Участки", openMenu) },
        bottomBar = {
            Box(
                Modifier.fillMaxWidth().background(SurfaceColor).navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)
            ) {
                Surface(
                    onClick = add, modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = CircleShape, color = Purple, contentColor = Color.White
                ) {
                    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                        TerritoryIcon(R.drawable.ic_territory_plus, null, Color.White, 24,
                            Modifier.align(Alignment.CenterStart))
                        Text("Добавить участок", Modifier.align(Alignment.Center).padding(horizontal = 30.dp),
                            fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Мои участки", Modifier.padding(start = 2.dp, bottom = 6.dp),
                    color = TextColor, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            }
            if (data.territories.isEmpty()) {
                item { Text("Здесь появятся добавленные участки.", color = MutedText) }
            }
            itemsIndexed(data.territories, key = { _, territory -> "${territory.zoneNumber}:${territory.start}" }) { index, territory ->
                val zone = zones[territory.zoneNumber]
                if (zone != null) {
                    TerritoryCard(territory, zone, open = { open(index) }, delete = { delete(index) })
                }
            }
        }
    }
}

@Composable
private fun TerritoryCard(territory: Territory, zone: Zone, open: () -> Unit, delete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        onClick = open, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp), color = CardSurface,
        contentColor = TextColor, border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val building = zone.type == AreaType.APARTMENTS
                val hasVisits = territory.hasVisits
                Box(
                    Modifier.size(48.dp).background(if (hasVisits) VisitedBadge else Lavender, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    TerritoryIcon(if (building) R.drawable.ic_territory_building else R.drawable.ic_territory_house,
                        if (hasVisits) "Есть посещения" else null, if (hasVisits) VisitedTint else Purple, 24)
                }
                Column(Modifier.weight(1f).padding(start = 13.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Зона № ${territory.zoneNumber}", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Text(zone.type.label, fontSize = 14.sp, color = MutedText)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        TerritoryIcon(R.drawable.ic_territory_more, "Действия с участком", MutedText, 22)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Открыть участок") }, onClick = { menuOpen = false; open() })
                        DropdownMenuItem(text = { Text("Удалить участок", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; delete() })
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 8.dp), color = CardBorder)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 3.dp).heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Мой номер ${territory.start}", Modifier.weight(1.15f), fontSize = 15.sp,
                    fontWeight = FontWeight.Medium, color = Purple)
                Text(groupCountLabel(territory.groups.size, zone.type), Modifier.weight(0.9f),
                    fontSize = 14.sp, color = MutedText)
                LockedStepBadge(zone.step, Modifier.widthIn(min = 88.dp))
            }
        }
    }
}

@Composable
internal fun LockedStepBadge(step: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.background(Lavender, CircleShape).padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
    ) {
        TerritoryIcon(R.drawable.ic_territory_lock, "Фиксированный шаг", Purple, 15)
        Text("+$step", color = Purple, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TerritoryIcon(resource: Int, description: String?, tint: Color, size: Int, modifier: Modifier = Modifier) {
    Icon(painterResource(resource), description, modifier.size(size.dp), tint)
}

private fun groupCountLabel(count: Int, type: AreaType): String {
    val form = when {
        count % 100 in 11..14 -> 2
        count % 10 == 1 -> 0
        count % 10 in 2..4 -> 1
        else -> 2
    }
    val nouns = if (type == AreaType.APARTMENTS) listOf("дом", "дома", "домов")
        else listOf("улица", "улицы", "улиц")
    return "$count ${nouns[form]}"
}
