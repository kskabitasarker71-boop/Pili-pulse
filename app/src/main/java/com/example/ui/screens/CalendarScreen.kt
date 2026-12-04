package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DayAdherenceState
import com.example.data.ScheduledDose
import com.example.ui.PillPulseUiState
import com.example.ui.components.DoseCard
import com.example.ui.theme.AmberPending
import com.example.ui.theme.CoralMissed
import com.example.ui.theme.EmeraldTaken
import com.example.util.CalendarDay

@Composable
fun CalendarScreen(
    uiState: PillPulseUiState,
    onSelectDay: (CalendarDay) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onMarkTaken: (ScheduledDose) -> Unit,
    onMarkSkipped: (ScheduledDose) -> Unit,
    onUndoDose: (ScheduledDose) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { CalendarDay.today() }
    val month = uiState.calendarMonth
    val firstOffset = remember(month) { month.firstDayOffsetMonday() }
    val daysInMonth = remember(month) { month.lengthOfMonth() }
    val weeks = remember(month, firstOffset, daysInMonth) {
        val cells = mutableListOf<CalendarDay?>()
        repeat(firstOffset) { cells += null }
        for (d in 1..daysInMonth) {
            cells += CalendarDay(month.year, month.month, d)
        }
        while (cells.size % 7 != 0) {
            cells += null
        }
        cells.chunked(7)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "calendar_card") {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(id = R.string.cd_previous_month)
                            )
                        }

                        Text(
                            text = month.formatTitle(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onJumpToday,
                                modifier = Modifier.testTag("calendar_today_button")
                            ) {
                                Text("Today")
                            }
                            IconButton(
                                onClick = { onShiftMonth(1) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("calendar_next_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(id = R.string.cd_next_month)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                week.forEach { day ->
                                    if (day == null) {
                                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                    } else {
                                        val adherence = uiState.monthAdherenceMap[day]
                                            ?: DayAdherenceState.NONE
                                        CalendarDayCell(
                                            day = day,
                                            isSelected = day == uiState.calendarSelectedDay,
                                            isToday = day == today,
                                            adherence = adherence,
                                            onClick = { onSelectDay(day) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LegendDot(color = EmeraldTaken, label = "All Taken")
                        LegendDot(color = AmberPending, label = "Partial")
                        LegendDot(color = CoralMissed, label = "Missed")
                        LegendDot(color = MaterialTheme.colorScheme.primary, label = "Planned")
                    }
                }
            }
        }

        item(key = "selected_day_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.calendarSelectedDay.formatFull(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${uiState.calendarDayDoses.size} scheduled",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.calendarDayDoses.isEmpty()) {
            item(key = "calendar_empty_day") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No medications scheduled on ${uiState.calendarSelectedDay.formatShort()}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.calendarDayDoses,
                key = { "cal_${it.medication.id}_${it.dateKey}_${it.reminderTime.toTimeKey()}" }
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

@Composable
private fun CalendarDayCell(
    day: CalendarDay,
    isSelected: Boolean,
    isToday: Boolean,
    adherence: DayAdherenceState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when (adherence) {
        DayAdherenceState.ALL_TAKEN -> EmeraldTaken
        DayAdherenceState.PARTIAL -> AmberPending
        DayAdherenceState.MISSED -> CoralMissed
        DayAdherenceState.UPCOMING -> MaterialTheme.colorScheme.primary
        DayAdherenceState.NONE -> Color.Transparent
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("calendar_day_${day.toDateKey()}"),
        shape = RoundedCornerShape(12.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            else -> Color.Transparent
        },
        border = if (isToday && !isSelected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        } else null
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                ),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isSelected && dotColor != Color.Transparent) Color.White else dotColor)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
