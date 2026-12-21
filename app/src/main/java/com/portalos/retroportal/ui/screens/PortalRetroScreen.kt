package com.portalos.retroportal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.portalos.retroportal.data.InstalledApp
import com.portalos.retroportal.data.RetroGame
import com.portalos.retroportal.data.RetroSystemSpec
import com.portalos.retroportal.data.RetroSystems
import com.portalos.retroportal.ui.theme.PortalThemePalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PortalTab(val label: String) {
    RECENT("Recent"),
    GAMES("Games"),
    APPS("Apps"),
    SYSTEM("System"),
}

@Composable
fun PortalRetroScreen(
    palette: PortalThemePalette,
    gamesBySystem: Map<String, List<RetroGame>>,
    installedApps: List<InstalledApp>,
    romRootLabel: String?,
    scanning: Boolean,
    statusMessage: String?,
    onPickRomFolder: () -> Unit,
    onRescanRoms: () -> Unit,
    onLaunchGame: (RetroSystemSpec, RetroGame) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onCycleTheme: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(PortalTab.GAMES) }
    var selectedSystem by remember { mutableStateOf<RetroSystemSpec?>(null) }

    val clockText = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.ButtonL1 -> {
                        val tabs = PortalTab.entries
                        activeTab = tabs[(activeTab.ordinal + tabs.size - 1) % tabs.size]
                        selectedSystem = null
                        true
                    }
                    Key.ButtonR1 -> {
                        val tabs = PortalTab.entries
                        activeTab = tabs[(activeTab.ordinal + 1) % tabs.size]
                        selectedSystem = null
                        true
                    }
                    Key.Back, Key.ButtonB -> {
                        if (selectedSystem != null) {
                            selectedSystem = null
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "RETROPORTAL",
                color = palette.text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PortalTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) palette.surfaceSelected else palette.surface)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) palette.accents[3] else palette.dim.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable {
                                activeTab = tab
                                selectedSystem = null
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) palette.text else palette.dim,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(text = clockText, color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        // Classic 4-color PortalRetro accent stripe
        Column(modifier = Modifier.fillMaxWidth()) {
            palette.accents.forEach { color ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(color.copy(alpha = 0.85f))
                )
            }
        }

        // Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            when (activeTab) {
                PortalTab.RECENT -> {
                    val allGames = remember(gamesBySystem) {
                        gamesBySystem.entries.flatMap { (sysId, list) ->
                            val spec = RetroSystems.all.first { it.id == sysId }
                            list.take(4).map { spec to it }
                        }
                    }
                    if (allGames.isEmpty()) {
                        EmptyHint(palette, "Select a ROM folder in System tab to populate your library.")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 180.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(allGames) { (spec, game) ->
                                RetroCard(
                                    palette = palette,
                                    title = game.title,
                                    subtitle = spec.name,
                                    onClick = { onLaunchGame(spec, game) },
                                )
                            }
                        }
                    }
                }

                PortalTab.GAMES -> {
                    val sys = selectedSystem
                    if (sys == null) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 175.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(RetroSystems.all) { spec ->
                                val count = gamesBySystem[spec.id]?.size ?: 0
                                RetroCard(
                                    palette = palette,
                                    title = spec.shortName,
                                    subtitle = "${spec.name} • $count",
                                    onClick = { selectedSystem = spec },
                                )
                            }
                        }
                    } else {
                        val list = gamesBySystem[sys.id].orEmpty()
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "${sys.name} (${list.size})",
                                color = palette.text,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                            if (list.isEmpty()) {
                                EmptyHint(palette, "No ROMs found in ${sys.folders.joinToString(" / ")} (including sub-folders).")
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(list) { game ->
                                        RetroListRow(
                                            palette = palette,
                                            title = game.title,
                                            subtitle = game.fileName,
                                            onClick = { onLaunchGame(sys, game) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PortalTab.APPS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 190.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(installedApps) { app ->
                            RetroCard(
                                palette = palette,
                                title = app.label,
                                subtitle = app.packageName,
                                onClick = { onLaunchApp(app) },
                            )
                        }
                    }
                }

                PortalTab.SYSTEM -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            RetroListRow(
                                palette = palette,
                                title = "ROMs Folder",
                                subtitle = romRootLabel ?: "Not selected — tap/press A to choose your SD card Roms folder",
                                onClick = onPickRomFolder,
                            )
                        }
                        item {
                            RetroListRow(
                                palette = palette,
                                title = if (scanning) "Scanning ROMs..." else "Rescan ROMs (recursive, 3 levels)",
                                subtitle = "Total games found: ${gamesBySystem.values.sumOf { it.size }}",
                                onClick = onRescanRoms,
                            )
                        }
                        item {
                            RetroListRow(
                                palette = palette,
                                title = "Theme: ${palette.name}",
                                subtitle = "Tap or press A to cycle PortalRetro themes",
                                onClick = onCycleTheme,
                            )
                        }
                    }
                }
            }
        }

        // Bottom button-hint bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("L1 / R1: Tab", color = palette.dim, fontSize = 13.sp)
            Text("A: Open / Launch", color = palette.dim, fontSize = 13.sp)
            Text("B: Back", color = palette.dim, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            if (!statusMessage.isNullOrBlank()) {
                Text(statusMessage, color = palette.accents[2], fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun RetroCard(
    palette: PortalThemePalette,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = palette.dim, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RetroListRow(
    palette: PortalThemePalette,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(title, color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = palette.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmptyHint(palette: PortalThemePalette, text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = palette.dim, fontSize = 15.sp)
    }
}
