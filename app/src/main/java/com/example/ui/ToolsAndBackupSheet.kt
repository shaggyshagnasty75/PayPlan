package com.example.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.MessagesLaunchOutcome
import com.example.util.MessagesTextFormatter
import com.example.widget.PayPlanWidgetReceiver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsAndBackupSheet(
    uiState: PayPlanUiState,
    onPhoneNumberChange: (String) -> Unit,
    onLaunchMessagesFeedback: (MessagesLaunchOutcome) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (replaceAll: Boolean) -> Unit,
    onWidgetPinFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val payPlanColors = LocalPayPlanColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var replaceOnImport by remember { mutableStateOf(true) }

    val formattedMessage = remember(
        uiState.viewedYear,
        uiState.viewedMonth,
        uiState.monthTally,
        uiState.allPaydayRules,
        uiState.monthMergedItems,
    ) {
        MessagesTextFormatter.buildSummaryMessage(
            viewedYear = uiState.viewedYear,
            viewedMonth = uiState.viewedMonth,
            monthTally = uiState.monthTally,
            rules = uiState.allPaydayRules,
            monthMergedItems = uiState.monthMergedItems,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Backup, Text/Share & Widget",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // 1. One-Tap JSON Backup & Restore Card (with Replace All vs Merge choice)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = payPlanColors.todoBlue,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "JSON Backup & Restore",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = "Saved locally: ${uiState.allPaydayRules.size} recurring rules • ${uiState.allPaydayBills.size} payday bills • ${uiState.rawCalendarItemsCount} entries (including shopping quantities & unit costs).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = replaceOnImport,
                            onClick = { replaceOnImport = true },
                            label = { Text("Replace All Data") },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = !replaceOnImport,
                            onClick = { replaceOnImport = false },
                            label = { Text("Merge with Existing") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onExportBackup,
                            enabled = !uiState.isMutating,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = payPlanColors.todoBlue,
                                contentColor = Color(0xFF061B30),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_backup_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export .json", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onImportBackup(replaceOnImport) },
                            enabled = !uiState.isMutating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_backup_button"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .json", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Text to Google Messages / Share Summary Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = payPlanColors.payday,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Text or Share Monthly Summary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedTextField(
                        value = uiState.savedPhoneNumber,
                        onValueChange = onPhoneNumberChange,
                        label = { Text("Saved recipient number (optional)") },
                        placeholder = { Text("+1 555-014-8920") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("messages_phone_input"),
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = formattedMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val outcome = MessagesTextFormatter.launchGoogleMessages(
                                    context = context,
                                    phoneNumber = uiState.savedPhoneNumber,
                                    messageBody = formattedMessage,
                                )
                                onLaunchMessagesFeedback(outcome)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = payPlanColors.payday,
                                contentColor = Color(0xFF003824),
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("send_google_messages_button"),
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Text SMS", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                val outcome = MessagesTextFormatter.shareTextAnywhere(
                                    context = context,
                                    messageBody = formattedMessage,
                                )
                                onLaunchMessagesFeedback(outcome)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_summary_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 3. Dark-Mode Monthly Calendar Home-Screen Widget Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = payPlanColors.payday,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Dark Monthly Calendar Widget",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = "Place the 4x4 dark-mode monthly calendar grid on your home screen. Tap any date cell on the widget to open a translucent floating Day Popup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val mgr = context.getSystemService(AppWidgetManager::class.java)
                                if (mgr != null && mgr.isRequestPinAppWidgetSupported) {
                                    val provider = ComponentName(context, PayPlanWidgetReceiver::class.java)
                                    val requested = mgr.requestPinAppWidget(provider, null, null)
                                    if (requested) {
                                        onWidgetPinFeedback("Follow the launcher prompt to place the PayPlan calendar widget.")
                                    } else {
                                        onWidgetPinFeedback("Long-press your home screen -> Widgets -> PayPlan to add.")
                                    }
                                } else {
                                    onWidgetPinFeedback("Long-press your home screen -> Widgets -> PayPlan to add.")
                                }
                            } else {
                                onWidgetPinFeedback("Long-press your home screen -> Widgets -> PayPlan to add.")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pin_widget_button"),
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add Calendar Widget to Home Screen", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
