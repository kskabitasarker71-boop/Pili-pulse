package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MedicationEntity
import com.example.data.local.PillForm
import com.example.data.local.ScheduleFrequency
import com.example.ui.PillPulseUiState
import com.example.ui.components.StatusChip
import com.example.ui.components.pillFormIcon
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.EmeraldTaken
import com.example.util.ReminderTime

@Composable
fun MedicationsScreen(
    uiState: PillPulseUiState,
    onAddMedication: () -> Unit,
    onEditMedication: (MedicationEntity) -> Unit,
    onToggleActive: (MedicationEntity) -> Unit,
    onRefillMedication: (MedicationEntity, Int) -> Unit,
    onDeleteMedication: (MedicationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var medToDelete by remember { mutableStateOf<MedicationEntity?>(null) }
    var medToRefill by remember { mutableStateOf<MedicationEntity?>(null) }

    val filteredMeds = remember(uiState.medications, searchQuery) {
        if (searchQuery.isBlank()) uiState.medications
        else uiState.medications.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.dosage.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("medications_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.medications.isNotEmpty()) {
            item(key = "med_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search medications...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medications_search_input")
                )
            }
        }

        if (filteredMeds.isEmpty()) {
            item(key = "meds_empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_pillbox),
                            contentDescription = stringResource(id = R.string.cd_empty_pillbox),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(140.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (uiState.medications.isEmpty()) "No medications added yet"
                            else "No matching medications",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Track pill counts, daily dosages, meal instructions, and reminder schedules in one place.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onAddMedication,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Medication")
                        }
                    }
                }
            }
        } else {
            items(filteredMeds, key = { it.id }) { med ->
                MedicationManageCard(
                    med = med,
                    onEdit = { onEditMedication(med) },
                    onToggleActive = { onToggleActive(med) },
                    onRefill = { medToRefill = med },
                    onDelete = { medToDelete = med }
                )
            }
        }
    }

    medToDelete?.let { med ->
        AlertDialog(
            onDismissRequest = { medToDelete = null },
            title = { Text("Delete ${med.name}?") },
            text = {
                Text("This will remove the medication, cancel its scheduled reminders, and delete its dose history.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMedication(med)
                        medToDelete = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { medToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    medToRefill?.let { med ->
        RefillDialog(
            medication = med,
            onDismiss = { medToRefill = null },
            onConfirm = { amount ->
                onRefillMedication(med, amount)
                medToRefill = null
            }
        )
    }
}

@Composable
private fun MedicationManageCard(
    med: MedicationEntity,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onRefill: () -> Unit,
    onDelete: () -> Unit
) {
    val form = PillForm.fromRaw(med.form)
    val accent = Color(med.colorHex)
    val timesFormatted = remember(med.reminderTimesCsv) {
        ReminderTime.parseList(med.reminderTimesCsv).joinToString(", ") { it.format12Hour() }
    }
    val freqLabel = when (ScheduleFrequency.fromRaw(med.frequency)) {
        ScheduleFrequency.DAILY -> "Every day"
        ScheduleFrequency.SPECIFIC_DAYS -> {
            val dayNames = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
            med.daysOfWeekCsv.split(",").mapNotNull { dayNames[it.trim().toIntOrNull()] }.joinToString(", ")
        }
        ScheduleFrequency.INTERVAL -> "Every ${med.intervalDays} days"
    }
    val isLowStock = med.stockCount <= med.refillThreshold

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("medication_card_${med.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (med.active) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = pillFormIcon(form),
                        contentDescription = form.label,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = med.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!med.active) {
                            StatusChip(
                                label = "Paused",
                                bg = MaterialTheme.colorScheme.surfaceVariant,
                                fg = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (isLowStock) {
                            StatusChip(
                                label = "Low Stock",
                                bg = AmberPendingContainer,
                                fg = AmberPending
                            )
                        }
                    }
                    Text(
                        text = "${med.dosage} · ${form.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = med.active,
                    onCheckedChange = { onToggleActive() },
                    modifier = Modifier.testTag("toggle_med_active_${med.id}")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "$timesFormatted · $freqLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(12.dp))

            val stockMax = (med.refillThreshold * 4).coerceAtLeast(30).coerceAtLeast(med.stockCount)
            val stockProgress = (med.stockCount.toFloat() / stockMax.toFloat()).coerceIn(0f, 1f)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = if (isLowStock) AmberPending else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${med.stockCount} ${form.unitPlural} remaining",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isLowStock) AmberPending else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { stockProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (isLowStock) AmberPending else EmeraldTaken,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                FilledTonalButton(
                    onClick = onRefill,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refill_med_${med.id}")
                ) {
                    Text("+ Refill")
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_med_${med.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(id = R.string.cd_edit_medication)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_med_${med.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(id = R.string.cd_delete_medication),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun RefillDialog(
    medication: MedicationEntity,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var countText by remember { mutableStateOf("30") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refill ${medication.name}") },
        text = {
            Column {
                Text(
                    text = "Current stock: ${medication.stockCount}. Enter quantity to add:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = countText,
                    onValueChange = { input -> countText = input.filter { it.isDigit() } },
                    label = { Text("Add quantity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val qty = countText.toIntOrNull() ?: 0
            Button(
                onClick = { onConfirm(qty) },
                enabled = qty > 0
            ) {
                Text("Add $qty")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
