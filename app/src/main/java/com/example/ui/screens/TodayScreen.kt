package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScheduledDose
import com.example.ui.PillPulseUiState
import com.example.ui.components.DoseCard
import com.example.ui.components.NotificationPermissionBanner
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.EmeraldTaken
import com.example.util.CalendarDay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TodayScreen(
    uiState: PillPulseUiState,
    notificationsGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSelectDate: (CalendarDay) -> Unit,
    onMarkTaken: (ScheduledDose) -> Unit,
    onMarkSkipped: (ScheduledDose) -> Unit,
    onUndoDose: (ScheduledDose) -> Unit,
    onAddMedication: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { CalendarDay.today() }
    val dayStrip = remember(today) { (-2..4).map { today.plusDays(it) } }
    val groupedDoses = remember(uiState.selectedDayDoses) {
        uiState.selectedDayDoses.groupBy { it.reminderTime.periodBucket() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("today_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!notificationsGranted) {
            item(key = "notif_banner") {
                NotificationPermissionBanner(onRequestPermission = onRequestNotificationPermission)
            }
        }

        item(key = "hero_banner") {
            TodayHeroBanner(
                selectedDate = uiState.selectedDate,
                isToday = uiState.selectedDate == today,
                takenCount = uiState.takenSelectedCount,
                totalCount = uiState.totalSelectedCount,
                streakDays = uiState.adherenceStreakDays
            )
        }

        item(key = "week_strip") {
            WeekStripSelector(
                days = dayStrip,
                selectedDate = uiState.selectedDate,
                today = today,
                onSelectDate = onSelectDate
            )
        }

        if (uiState.lowStockMedications.isNotEmpty()) {
            item(key = "low_stock") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = AmberPendingContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Low stock warning",
                            tint = AmberPending
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val names = uiState.lowStockMedications.joinToString(", ") {
                            "${it.name} (${it.stockCount} left)"
                        }
                        Text(
                            text = "Refill soon: $names",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFF4B2E00)
                        )
                    }
                }
            }
        }

        if (uiState.selectedDayDoses.isEmpty()) {
            item(key = "empty_schedule") {
                EmptyDayCard(
                    hasAnyMedications = uiState.medications.isNotEmpty(),
                    selectedDate = uiState.selectedDate,
                    onAddMedication = onAddMedication
                )
            }
        } else {
            val bucketOrder = listOf("Morning", "Afternoon", "Evening", "Bedtime")
            bucketOrder.forEach { bucket ->
                val bucketDoses = groupedDoses[bucket].orEmpty()
                if (bucketDoses.isNotEmpty()) {
                    item(key = "header_$bucket") {
                        Text(
                            text = bucket,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }
                    items(
                        items = bucketDoses,
                        key = { "${it.medication.id}_${it.dateKey}_${it.reminderTime.toTimeKey()}" }
                    ) { dose ->
                        DoseCard(
                            dose = dose,
                            onMarkTaken = { onMarkTaken(dose) },
                            onMarkSkipped = { onMarkSkipped(dose) },
                            onUndo = { onUndoDose(dose) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeroBanner(
    selectedDate: CalendarDay,
    isToday: Boolean,
    takenCount: Int,
    totalCount: Int,
    streakDays: Int
) {
    val progress = if (totalCount > 0) takenCount.toFloat() / totalCount.toFloat() else 0f
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_banner),
                contentDescription = stringResource(id = R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0A494B).copy(alpha = 0.92f),
                                Color(0xFF0C6A6C).copy(alpha = 0.72f),
                                Color(0xFF0C6A6C).copy(alpha = 0.25f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isToday) "Today's Regimen" else selectedDate.formatShort(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFBDF5EE)
                        )
                        Text(
                            text = selectedDate.formatFull(),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }

                    AnimatedVisibility(visible = streakDays > 0) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Adherence streak",
                                    tint = Color(0xFFFFD580),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${streakDays}d streak",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = if (totalCount == 0) "No doses scheduled"
                            else "$takenCount of $totalCount doses taken",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        if (totalCount > 0) {
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFBDF5EE)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = EmeraldTaken,
                        trackColor = Color.White.copy(alpha = 0.28f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekStripSelector(
    days: List<CalendarDay>,
    selectedDate: CalendarDay,
    today: CalendarDay,
    onSelectDate: (CalendarDay) -> Unit
) {
    val dayOfWeekFormatter = remember { SimpleDateFormat("EEE", Locale.getDefault()) }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(days, key = { it.toDateKey() }) { day ->
            val isSelected = day == selectedDate
            val isToday = day == today
            val dayLabel = dayOfWeekFormatter.format(day.toCalendar().time)

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .width(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectDate(day) }
                    .testTag("week_strip_${day.toDateKey()}"),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surface
                },
                shape = RoundedCornerShape(16.dp),
                tonalElevation = if (isSelected) 4.dp else 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (isToday) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.primary
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDayCard(
    hasAnyMedications: Boolean,
    selectedDate: CalendarDay,
    onAddMedication: () -> Unit
) {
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
                    .fillMaxWidth(0.75f)
                    .height(150.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (hasAnyMedications) {
                    "Nothing scheduled for ${selectedDate.formatShort()}"
                } else {
                    "Your medicine schedule is clear"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Add your prescriptions or daily vitamins to get timely push alerts and pill tracking.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAddMedication,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("empty_add_med_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Medication")
            }
        }
    }
}
