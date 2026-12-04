package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ScheduledDose
import com.example.data.local.DoseStatus
import com.example.data.local.MealInstruction
import com.example.data.local.PillForm
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.CoralMissed
import com.example.ui.theme.CoralMissedContainer
import com.example.ui.theme.EmeraldTaken
import com.example.ui.theme.EmeraldTakenContainer

val MedicationColorSwatches = listOf(
    0xFF0C6A6CL,
    0xFF1B8E68L,
    0xFFD85A46L,
    0xFFD98A1AL,
    0xFF3267A8L,
    0xFF7B5EA7L
)

fun pillFormIcon(form: PillForm): ImageVector = when (form) {
    PillForm.TABLET -> Icons.Rounded.Medication
    PillForm.CAPSULE -> Icons.Rounded.Medication
    PillForm.LIQUID -> Icons.Rounded.LocalDrink
    PillForm.DROPS -> Icons.Rounded.WaterDrop
    PillForm.INHALER -> Icons.Rounded.Air
    PillForm.INJECTION -> Icons.Rounded.Vaccines
}

@Composable
fun DoseCard(
    dose: ScheduledDose,
    onMarkTaken: () -> Unit,
    onMarkSkipped: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val med = dose.medication
    val form = PillForm.fromRaw(med.form)
    val instruction = MealInstruction.fromRaw(med.instruction)
    val accentColor = Color(med.colorHex)
    val isTaken = dose.status == DoseStatus.TAKEN
    val isSkipped = dose.status == DoseStatus.SKIPPED

    val containerColor by animateColorAsState(
        targetValue = when (dose.status) {
            DoseStatus.TAKEN -> MaterialTheme.colorScheme.surfaceContainerLow
            DoseStatus.SKIPPED -> MaterialTheme.colorScheme.surfaceContainer
            DoseStatus.PENDING -> MaterialTheme.colorScheme.surface
        },
        label = "doseCardContainer"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dose_card_${med.id}_${dose.reminderTime.toTimeKey()}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(
            width = 1.dp,
            color = when (dose.status) {
                DoseStatus.TAKEN -> EmeraldTaken.copy(alpha = 0.35f)
                DoseStatus.SKIPPED -> CoralMissed.copy(alpha = 0.25f)
                DoseStatus.PENDING -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (dose.status == DoseStatus.PENDING) 2.dp else 0.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isTaken) EmeraldTaken
                        else if (isSkipped) CoralMissed.copy(alpha = 0.6f)
                        else accentColor
                    )
            )
            Spacer(modifier = Modifier.width(14.dp))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = pillFormIcon(form),
                    contentDescription = form.label,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = dose.reminderTime.format12Hour(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (isTaken) {
                        StatusChip(label = "Taken", bg = EmeraldTakenContainer, fg = EmeraldTaken)
                    } else if (isSkipped) {
                        StatusChip(label = "Skipped", bg = CoralMissedContainer, fg = CoralMissed)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = med.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (isTaken) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val unit = if (med.doseAmount == 1) form.unitSingular else form.unitPlural
                val detailLine = buildString {
                    append("${med.dosage} · ${med.doseAmount} $unit")
                    if (instruction != MealInstruction.ANY_TIME) {
                        append(" · ${instruction.label}")
                    }
                }
                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (dose.status == DoseStatus.PENDING) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onMarkSkipped)
                            .testTag("skip_dose_button_${med.id}"),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Skip ${med.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onMarkTaken,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("take_dose_button_${med.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Take")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onUndo,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("undo_dose_button_${med.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Undo")
                }
            }
        }
    }
}

@Composable
fun StatusChip(label: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun NotificationPermissionBanner(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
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
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = AmberPending,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Push Reminders",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF472C00)
                )
                Text(
                    text = "Allow notifications so PillPulse alerts you on time for every dose.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF5E3C00)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onRequestPermission,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("enable_notifications_button")
            ) {
                Text("Allow")
            }
        }
    }
}
