package com.example.sthanik_panchang.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.model.AppPreferences
import com.example.sthanik_panchang.model.PanchangCardId
import com.example.sthanik_panchang.util.capitalizeWords

@Composable
fun CustomizeHomeDialog(preferences: AppPreferences, onUpdateOrder: (List<PanchangCardId>) -> Unit, onDismiss: () -> Unit) {
    var currentOrder by remember { mutableStateOf(preferences.homeCardOrder) }

    val displayList = remember(currentOrder) {
        val list = currentOrder.toMutableList()
        if (PanchangCardId.VEDIC_CLOCK !in list) list.add(1, PanchangCardId.VEDIC_CLOCK)
        if (PanchangCardId.SUN_MOON_SUMMARY !in list) list.add(2, PanchangCardId.SUN_MOON_SUMMARY)
        if (PanchangCardId.KALA_SUMMARY !in list) list.add(3, PanchangCardId.KALA_SUMMARY)
        if (PanchangCardId.AYANA_RITU_SUMMARY !in list) list.add(4, PanchangCardId.AYANA_RITU_SUMMARY)
        if (PanchangCardId.ALERT_HEALTH !in list) list.add(PanchangCardId.ALERT_HEALTH)
        if (PanchangCardId.PLANETS_SUMMARY !in list) list.add(PanchangCardId.PLANETS_SUMMARY)
        if (PanchangCardId.SKY_VIEW !in list) list.add(PanchangCardId.SKY_VIEW)
        if (PanchangCardId.SUBHASHITA !in list) list.add(1, PanchangCardId.SUBHASHITA)
        if (PanchangCardId.KRISHI !in list) list.add(PanchangCardId.KRISHI)
        list
    }

    AlertDialog(onDismissRequest = onDismiss, title = { Text("Customize Home") }, text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(displayList) { index, id ->
                ListItem(headlineContent = {
                    Text(id.name.replace("_", " ").lowercase().capitalizeWords())
                }, trailingContent = {
                    Row {
                        IconButton({ val newList = displayList.toMutableList(); val item = newList.removeAt(index); newList.add(index - 1, item); currentOrder = newList }, enabled = index > 0) { Icon(Icons.Default.ExpandLess, null) }
                        IconButton({ val newList = displayList.toMutableList(); val item = newList.removeAt(index); newList.add(index + 1, item); currentOrder = newList }, enabled = index < displayList.size - 1) { Icon(Icons.Default.ExpandMore, null) }
                    }
                })
            }
        }
    }, confirmButton = { Button({ onUpdateOrder(currentOrder); onDismiss() }) { Text("Save") } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}
