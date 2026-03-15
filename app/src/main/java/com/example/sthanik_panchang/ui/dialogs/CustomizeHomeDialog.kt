package com.example.sthanik_panchang.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.sthanik_panchang.model.AppPreferences
import com.example.sthanik_panchang.model.PanchangCardId
import com.example.sthanik_panchang.util.capitalizeWords

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeHomeDialog(
    preferences: AppPreferences,
    onUpdateOrder: (List<PanchangCardId>) -> Unit,
    onUpdateHidden: (List<PanchangCardId>) -> Unit,
    onDismiss: () -> Unit
) {
    val initialOrder = remember(preferences.homeCardOrder) {
        val list = preferences.homeCardOrder.toMutableList()
        if (PanchangCardId.VEDIC_CLOCK !in list) list.add(1.coerceAtMost(list.size), PanchangCardId.VEDIC_CLOCK)
        if (PanchangCardId.SUN_MOON_SUMMARY !in list) list.add(2.coerceAtMost(list.size), PanchangCardId.SUN_MOON_SUMMARY)
        if (PanchangCardId.KALA_SUMMARY !in list) list.add(3.coerceAtMost(list.size), PanchangCardId.KALA_SUMMARY)
        if (PanchangCardId.AYANA_RITU_SUMMARY !in list) list.add(4.coerceAtMost(list.size), PanchangCardId.AYANA_RITU_SUMMARY)
        if (PanchangCardId.ALERT_HEALTH !in list) list.add(PanchangCardId.ALERT_HEALTH)
        if (PanchangCardId.RITUCHARYA !in list) list.add(PanchangCardId.RITUCHARYA)
        if (PanchangCardId.PRAHARA !in list) list.add(PanchangCardId.PRAHARA)
        if (PanchangCardId.PLANETS_SUMMARY !in list) list.add(PanchangCardId.PLANETS_SUMMARY)
        if (PanchangCardId.SKY_VIEW !in list) list.add(PanchangCardId.SKY_VIEW)
        if (PanchangCardId.SUBHASHITA !in list) list.add(1.coerceAtMost(list.size), PanchangCardId.SUBHASHITA)
        if (PanchangCardId.KRISHI !in list) list.add(PanchangCardId.KRISHI)
        
        val existingIds = list.toSet()
        PanchangCardId.entries.forEach { if (it !in existingIds) list.add(it) }
        list
    }

    var currentOrder by remember { mutableStateOf(initialOrder) }
    var hiddenIds by remember { mutableStateOf(preferences.hiddenCardIds.toSet()) }
    var lastMovedId by remember { mutableStateOf<PanchangCardId?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text("Customize Home") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, "Close")
                        }
                    },
                    actions = {
                        TextButton(onClick = { 
                            onUpdateOrder(currentOrder)
                            onUpdateHidden(hiddenIds.toList())
                            onDismiss()
                        }) {
                            Text("SAVE", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                Text(
                    "Show/hide or rearrange cards. Highlighting shows the last moved card.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.outline
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp)
                ) {
                    itemsIndexed(currentOrder, key = { _, id -> id.name }) { index, id ->
                        val isHidden = hiddenIds.contains(id)
                        val isLastMoved = id == lastMovedId
                        
                        HomeCardItem(
                            id = id,
                            isFirst = index == 0,
                            isLast = index == currentOrder.size - 1,
                            isHidden = isHidden,
                            isHighlighted = isLastMoved,
                            onToggleVisibility = {
                                hiddenIds = if (isHidden) hiddenIds - id else hiddenIds + id
                            },
                            onMoveUp = {
                                val list = currentOrder.toMutableList()
                                val item = list.removeAt(index)
                                list.add(index - 1, item)
                                currentOrder = list
                                lastMovedId = id
                            },
                            onMoveDown = {
                                val list = currentOrder.toMutableList()
                                val item = list.removeAt(index)
                                list.add(index + 1, item)
                                currentOrder = list
                                lastMovedId = id
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeCardItem(
    id: PanchangCardId,
    isFirst: Boolean,
    isLast: Boolean,
    isHidden: Boolean,
    isHighlighted: Boolean,
    onToggleVisibility: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val displayName = remember(id) {
        id.name.replace("_", " ").lowercase().capitalizeWords()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isHidden -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                isHighlighted -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
            }
        ),
        border = if (!isHidden) {
            BorderStroke(
                width = if (isHighlighted) 2.dp else 1.dp,
                color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            )
        } else null
    ) {
        // Optimized Row instead of heavy ListItem
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Toggle Visibility",
                    tint = if (isHidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                )
            }
            
            Text(
                text = displayName,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isHidden) FontWeight.Normal else FontWeight.Bold,
                color = if (isHidden) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onPrimaryContainer
            )

            Row {
                IconButton(onClick = onMoveUp, enabled = !isFirst) {
                    Icon(Icons.Default.KeyboardArrowUp, "Move Up", modifier = Modifier.size(24.dp))
                }
                IconButton(onClick = onMoveDown, enabled = !isLast) {
                    Icon(Icons.Default.KeyboardArrowDown, "Move Down", modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
