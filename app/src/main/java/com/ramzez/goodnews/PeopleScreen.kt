package com.ramzez.goodnews

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
internal fun RootAppBar(title: String, openMenu: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Purple).statusBarsPadding().height(72.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = openMenu) {
            Icon(painterResource(R.drawable.ic_territory_menu), "Меню", tint = Color.White)
        }
        Text(title, Modifier.padding(start = 8.dp), color = Color.White,
            fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RootNavigationDrawer(
    peopleSelected: Boolean,
    openTerritories: () -> Unit,
    openPeople: () -> Unit,
    openSettings: () -> Unit,
    content: @Composable (() -> Unit) -> Unit
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(
                drawerState = drawer,
                modifier = Modifier.widthIn(max = 300.dp),
                drawerContainerColor = SurfaceColor,
                windowInsets = DrawerDefaults.windowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            ) {
                Spacer(Modifier.fillMaxWidth().background(Purple).windowInsetsTopHeight(WindowInsets.statusBars))
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Text("Good News", Modifier.padding(start = 14.dp, top = 14.dp, bottom = 22.dp),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    RootDrawerItem("Участки", R.drawable.ic_territory_street, !peopleSelected) {
                        scope.launch { drawer.close(); openTerritories() }
                    }
                    RootDrawerItem("Люди", R.drawable.ic_people, peopleSelected) {
                        scope.launch { drawer.close(); openPeople() }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                    RootDrawerItem("Настройки", R.drawable.ic_settings, false) {
                        scope.launch { drawer.close(); openSettings() }
                    }
                }
            }
        }
    ) {
        content { scope.launch { drawer.open() } }
    }
}

@Composable
private fun RootDrawerItem(label: String, @DrawableRes icon: Int, selected: Boolean, click: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        onClick = click,
        icon = { Icon(painterResource(icon), null, tint = Purple) },
        colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = Lavender)
    )
}

@Composable
internal fun PeopleScreen(data: TerritoryData, openMenu: () -> Unit, openHistory: (PersonAddress) -> Unit) {
    val people = remember(data) { data.people() }
    Scaffold(containerColor = SurfaceColor, topBar = { RootAppBar("Люди", openMenu) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (people.isEmpty()) {
                item {
                    Text("Здесь появятся люди после первого состоявшегося посещения.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(people, key = { "${it.territoryIndex}:${it.groupIndex}:${it.address.number}" }) { person ->
                PersonCard(person, open = { openHistory(person) })
            }
        }
    }
}

@Composable
private fun PersonCard(person: PersonAddress, open: () -> Unit) {
    val name = person.address.personName
    val unit = if (person.zone.type == AreaType.APARTMENTS) "квартира" else "дом"
    Surface(
        onClick = open,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE9E0F2))
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(42.dp).background(Lavender, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(person.address.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "—",
                    color = Purple, style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text("Зона № ${person.zone.number} · Мой номер ${person.start}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Text("${person.groupLabel} · $unit ${person.address.number}", style = MaterialTheme.typography.bodyMedium)
            }
            Icon(painterResource(R.drawable.ic_profile_chevron), null, Modifier.size(18.dp), tint = Purple)
        }
    }
}
