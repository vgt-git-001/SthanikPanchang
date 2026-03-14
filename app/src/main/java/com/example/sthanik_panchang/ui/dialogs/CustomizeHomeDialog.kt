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
    // Replicate the order logic from PanchangDisplay for accurate current state
    val initialOrder = remember(preferences.homeCardOrder) {
        val list = preferences.homeCardOrder.toMutableList()
        // Ensure all IDs are present at their designated spots if missing, matching home screen logic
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
        
        // Final check for any other cards that might exist in enum but not in list
        PanchangCardId.entries.forEach { if (!list.contains(it)) list.add(it) }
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
                    "Show/hide or rearrange cards. The highlighted card is the one you last moved.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.outline
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    itemsIndexed(currentOrder) { index, id ->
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isHidden -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                isHighlighted -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            }
        ),
        border = if (!isHidden) {
            BorderStroke(
                width = if (isHighlighted) 2.dp else 1.dp,
                color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            )
        } else null
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = {
                Text(
                    id.name.replace("_", " ").lowercase().capitalizeWords(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isHidden) FontWeight.Normal else FontWeight.Bold,
                    color = when {
                        isHidden -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            },
            leadingContent = {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle Visibility",
                        tint = if (isHidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                    )
                }
            },
            trailingContent = {
                Row {
                    IconButton(onClick = onMoveUp, enabled = !isFirst) {
                        Icon(Icons.Default.KeyboardArrowUp, "Move Up")
                    }
                    IconButton(onClick = onMoveDown, enabled = !isLast) {
                        Icon(Icons.Default.KeyboardArrowDown, "Move Down")
                    }
                }
            }
        )
    }
}
