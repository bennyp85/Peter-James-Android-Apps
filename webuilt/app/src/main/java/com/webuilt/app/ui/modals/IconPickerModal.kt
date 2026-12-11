package com.webuilt.app.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.webuilt.app.domain.model.SafeBubbleIcon
import com.webuilt.app.ui.canvas.components.SafeBubbleVectorIcon
import com.webuilt.app.ui.theme.LocalWeBuiltColors

@Composable
fun IconPickerModal(
    onIconSelected: (SafeBubbleIcon) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalWeBuiltColors.current
    val icons = SafeBubbleIcon.entries

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.drawerScrim)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(4.dp, colors.border),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Choose a Bedside Anchor",
                    color = colors.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap the symbol that matches what you see nearby",
                    color = colors.secondaryText,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val rows = icons.chunked(3)
                    for (rowIcons in rows) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            for (icon in rowIcons) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { onIconSelected(icon) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = colors.cardSurface,
                                    border = BorderStroke(3.5.dp, colors.border),
                                    shadowElevation = 4.dp
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        SafeBubbleVectorIcon(
                                            icon = icon,
                                            tint = colors.onBackground,
                                            accent = colors.accentGold,
                                            modifier = Modifier.size(64.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = icon.displayLabel,
                                            color = colors.onBackground,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .width(220.dp)
                        .height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.5.dp, colors.border)
                ) {
                    Text(
                        text = "Back to Canvas",
                        color = colors.onBackground,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
