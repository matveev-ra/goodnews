package com.ramzez.goodnews

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ZoneGroupsScreen(
    territory: Territory, zone: Zone, back: () -> Unit, add: () -> Unit, open: (Int) -> Unit
) {
    val apartments = zone.type == AreaType.APARTMENTS
    val groups = remember(territory.groups, zone.type) { orderedAddressGroups(territory.groups, zone.type) }
    val buildingIcon = if (apartments) R.drawable.ic_territory_building else R.drawable.ic_territory_street
    val addLabel = if (apartments) "Добавить дом" else "Добавить улицу"

    Scaffold(
        containerColor = SurfaceColor,
        topBar = { VisitHeader("Зона № ${zone.number}", zone.type.label, back) },
        bottomBar = { FixedAddButton(addLabel, onClick = add) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)) {
            item {
                ZoneNumberCard(territory.start, zone)
                Text(if (apartments) "Дома" else "Улицы", Modifier.padding(top = 22.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.titleLarge)
            }
            if (groups.isEmpty()) item {
                Text(if (apartments) "Добавьте первый дом" else "Добавьте первую улицу",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(groups, key = { it.index }) { (index, group) ->
                val (street, houseNumber) = if (apartments) group.buildingAddress() else group.label to null
                val summary = group.visitProgressLabel()
                val hasVisits = group.hasVisits
                Row(
                    Modifier.fillMaxWidth().clickable { open(index) }.heightIn(min = 87.dp)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (hasVisits) VisitedBadge else Lavender,
                        contentColor = if (hasVisits) VisitedTint else Purple,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            Modifier.widthIn(min = if (apartments) 70.dp else 44.dp)
                                .heightIn(min = 44.dp).padding(horizontal = 9.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(painterResource(buildingIcon), null, Modifier.size(18.dp))
                            if (houseNumber != null) Text(houseNumber, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(street.withoutStreetPrefix(), style = MaterialTheme.typography.titleMedium)
                        Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("›", Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 25.sp)
                }
                HorizontalDivider(Modifier.padding(start = if (apartments) 84.dp else 58.dp),
                    color = Color(0xFFE6DFED))
            }
        }
    }
}

@Composable
internal fun FixedAddButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(SurfaceColor).navigationBarsPadding()
        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            shape = CircleShape,
            color = if (enabled) Purple else Lavender,
            contentColor = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 20.dp)) {
                Icon(painterResource(R.drawable.ic_territory_plus), null,
                    Modifier.align(Alignment.CenterStart).size(24.dp))
                Text(label, Modifier.align(Alignment.Center).padding(horizontal = 28.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun ZoneNumberCard(number: Int, zone: Zone, showExample: Boolean = false) {
    val typeIcon = if (zone.type == AreaType.APARTMENTS) R.drawable.ic_territory_building
        else R.drawable.ic_territory_street
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Lavender,
        contentColor = Purple
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(typeIcon), null, Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text("Мой номер", fontSize = 16.sp)
                Spacer(Modifier.width(8.dp))
                Surface(color = Color.White, contentColor = Purple, shape = RoundedCornerShape(10.dp)) {
                    Box(Modifier.sizeIn(minWidth = 34.dp, minHeight = 32.dp).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center) {
                        Text(number.toString(), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("+${zone.step}", fontSize = 16.sp)
            }
            if (showExample) {
                Text(addressSequenceLabel(number, zone.step), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    fontSize = 22.sp)
            }
        }
    }
}
