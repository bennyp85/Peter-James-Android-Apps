package com.webuilt.app.ui.drawer

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.webuilt.app.data.local.entity.MapSessionEntity
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import com.webuilt.app.ui.theme.WeBuiltThemeMode
import com.webuilt.app.util.KioskModeUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VolunteerDrawerSheet(
    isOpen: Boolean,
    activeSession: MapSessionEntity?,
    allSessions: List<MapSessionEntity>,
    themeMode: WeBuiltThemeMode,
    onClose: () -> Unit,
    onSelectTheme: (WeBuiltThemeMode) -> Unit,
    onUpdateAlias: (String) -> Unit,
    onNewSession: (String) -> Unit,
    onSelectSession: (MapSessionEntity) -> Unit,
    onPurgeAllPatientData: () -> Unit
) {
    val colors = LocalWeBuiltColors.current
    val activity = LocalContext.current as? Activity

    var aliasDraft by remember(activeSession?.sessionId) {
        mutableStateOf(activeSession?.patientAlias ?: "Bedside Safe Bubble")
    }
    var confirmPurgeArmed by remember { mutableStateOf(false) }
    var isKioskLocked by remember(isOpen) {
        mutableStateOf(activity?.let { KioskModeUtil.isInLockTaskMode(it) } ?: false)
    }

    LaunchedEffect(isOpen) {
        if (!isOpen) confirmPurgeArmed = false
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.drawerScrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                )
        )
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = slideInHorizontally { -it },
        exit = slideOutHorizontally { -it }
    ) {
        Surface(
            modifier = Modifier
                .width(460.dp)
                .fillMaxHeight()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            color = colors.background,
            border = BorderStroke(3.dp, colors.border),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Volunteer & Caregiver",
                        color = colors.onBackground,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = onClose,
                        border = BorderStroke(2.dp, colors.border)
                    ) {
                        Text("Close", color = colors.onBackground, fontSize = 16.sp)
                    }
                }

                HorizontalDivider(color = colors.subtleDashedBorder)

                // Theme Switcher
                Text(
                    text = "Clinical Lighting Theme",
                    color = colors.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (mode in WeBuiltThemeMode.entries) {
                        val selected = mode == themeMode
                        Button(
                            onClick = { onSelectTheme(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) colors.buttonContainer else colors.surface,
                                contentColor = if (selected) colors.buttonContent else colors.onBackground
                            ),
                            border = BorderStroke(2.dp, colors.border)
                        ) {
                            Text(
                                text = if (mode == WeBuiltThemeMode.PARCHMENT) "Warm Parchment" else "Slate Calming",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Session Alias & New Session
                Text(
                    text = "Current Session Label",
                    color = colors.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = aliasDraft,
                        onValueChange = { aliasDraft = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onUpdateAlias(aliasDraft) },
                        modifier = Modifier.height(54.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.buttonContainer,
                            contentColor = colors.buttonContent
                        )
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = { onNewSession("Bedside Safe Bubble") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.buttonContainer,
                        contentColor = colors.buttonContent
                    )
                ) {
                    Text(
                        text = "Start Clean New Session",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Session History
                Text(
                    text = "Session History",
                    color = colors.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allSessions, key = { it.sessionId }) { session ->
                        val isCurrent = session.sessionId == activeSession?.sessionId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSession(session) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) colors.surface else colors.cardSurface,
                            border = BorderStroke(
                                if (isCurrent) 3.dp else 1.5.dp,
                                if (isCurrent) colors.accentGold else colors.subtleDashedBorder
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = session.patientAlias,
                                    color = colors.onBackground,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = formatSessionTimestamp(session.createdAt),
                                    color = colors.secondaryText,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                // Kiosk / HyperOS App Pinning Guardrail
                if (activity != null) {
                    OutlinedButton(
                        onClick = {
                            if (isKioskLocked) {
                                KioskModeUtil.stopLockTaskMode(activity)
                            } else {
                                KioskModeUtil.startLockTaskMode(activity)
                            }
                            isKioskLocked = KioskModeUtil.isInLockTaskMode(activity)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, colors.border)
                    ) {
                        Text(
                            text = if (isKioskLocked) "Release Ward Lock Pinning" else "Activate Ward Lock (Screen Pinning)",
                            color = colors.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Discharge Sanitization (Two-Step Atomic Purge)
                if (!confirmPurgeArmed) {
                    OutlinedButton(
                        onClick = { confirmPurgeArmed = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.5.dp, Color(0xFFB91C1C))
                    ) {
                        Text(
                            text = "Clear Patient Data (Discharge Purge)",
                            color = if (colors.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (colors.isDark) Color(0xFF450A0A) else Color(0xFFFEE2E2),
                        border = BorderStroke(2.dp, Color(0xFFB91C1C))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Erase all patient photos, voice notes, and sessions from this tablet?",
                                color = if (colors.isDark) Color(0xFFFEE2E2) else Color(0xFF7F1D1D),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        confirmPurgeArmed = false
                                        onPurgeAllPatientData()
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFB91C1C),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Confirm Purge", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { confirmPurgeArmed = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = colors.onBackground)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSessionTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return formatter.format(Date(millis))
}
