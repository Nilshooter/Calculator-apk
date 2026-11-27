package com.example.ui.office

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenshotMonitor
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.RecoveryLogRecord
import com.example.data.StaffProfile
import com.example.security.VaultCryptoManager
import com.example.security.VaultSecurityConfig
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.VaultEmeraldContainer
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberBright
import com.example.ui.vault.formatVaultDate

@Composable
fun OfficeSettingsTab(
    profile: StaffProfile,
    isAdmin: Boolean,
    config: VaultSecurityConfig,
    isBiometricAvailable: Boolean,
    myRecoveryLogs: List<RecoveryLogRecord>,
    onUpdateProfile: (name: String, phone: String, department: String) -> Unit,
    onLockCalculatorVault: () -> Unit,
    onChangeAutoLockMinutes: (Int) -> Unit,
    onChangeCalculatorPin: (newPin: String) -> Unit,
    onResetCalculatorPin: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onToggleScreenshotBlock: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val copy = LocalAppCopy.current
    var showEditProfile by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showResetPinConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Profile Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VaultEmeraldContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = VaultEmeraldBright,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${profile.phoneNumber} • ${profile.department}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultEmeraldBright
                        )
                        Text(
                            text = "${profile.email} • ${if (isAdmin) copy.text(AppCopyKeys.ROLE_BADGE_ADMIN) else copy.text(AppCopyKeys.ROLE_BADGE_STAFF)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showEditProfile = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("সম্পাদনা")
                    }
                }
            }
        }

        // Calculator Vault PIN & Lock Controls
        item {
            Text(
                text = "ক্যালকুলেটর ভল্ট পাসওয়ার্ড ও অটো-লক",
                style = MaterialTheme.typography.labelLarge,
                color = WarmAmberBright,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, tint = WarmAmberBright, modifier = Modifier.size(20.dp))
                        Text("অটো-লক সময়", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val options = listOf(0 to "বন্ধ", 1 to "১ মি.", 5 to "৫ মি.", 15 to "১৫ মি.")
                        options.forEach { (mins, label) ->
                            FilterChip(
                                selected = config.autoLockMinutes == mins,
                                onClick = { onChangeAutoLockMinutes(mins) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WarmAmber,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { showChangePinDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("পিন পরিবর্তন")
                        }
                        OutlinedButton(
                            onClick = { showResetPinConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("পিন রিসেট")
                        }
                    }

                    Button(
                        onClick = onLockCalculatorVault,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmAmber,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("এখনই লক করুন (ক্যালকুলেটরে ফিরুন)", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        // Device Privacy Controls
        item {
            Text(
                text = copy.text(AppCopyKeys.SETTINGS_SECURITY_HEADER),
                style = MaterialTheme.typography.labelLarge,
                color = VaultEmeraldBright,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }

        item {
            OfficeToggleRow(
                icon = Icons.Outlined.Fingerprint,
                title = copy.text(AppCopyKeys.BIOMETRIC_TITLE),
                subtitle = if (isBiometricAvailable) {
                    copy.text(AppCopyKeys.BIOMETRIC_SUBTITLE)
                } else {
                    "এই ডিভাইসে ফিঙ্গারপ্রিন্ট সেট করা নেই"
                },
                checked = config.biometricEnabled && isBiometricAvailable,
                enabled = isBiometricAvailable,
                testTag = "office_switch_biometric",
                onCheckedChange = onToggleBiometric
            )
        }

        item {
            OfficeToggleRow(
                icon = Icons.Outlined.PhonelinkLock,
                title = copy.text(AppCopyKeys.AUTOLOCK_TITLE),
                subtitle = copy.text(AppCopyKeys.AUTOLOCK_SUBTITLE),
                checked = config.autoLockOnBackground,
                enabled = true,
                testTag = "office_switch_autolock",
                onCheckedChange = onToggleAutoLock
            )
        }

        item {
            OfficeToggleRow(
                icon = Icons.Outlined.ScreenshotMonitor,
                title = copy.text(AppCopyKeys.SCREENSHOT_TITLE),
                subtitle = copy.text(AppCopyKeys.SCREENSHOT_SUBTITLE),
                checked = config.blockScreenshots,
                enabled = true,
                testTag = "office_switch_screenshot",
                onCheckedChange = onToggleScreenshotBlock
            )
        }

        // Staff Transparency Audit Trail
        if (!isAdmin && myRecoveryLogs.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = VaultEmeraldBright, modifier = Modifier.size(18.dp))
                    Text(
                        text = "আপনার ফাইলের অ্যাডমিন রিকভারি ইতিহাস",
                        style = MaterialTheme.typography.labelLarge,
                        color = VaultEmeraldBright
                    )
                }
            }
            items(myRecoveryLogs.take(10), key = { it.id }) { log ->
                val dateMs = log.createdAt?.toDate()?.time ?: 0L
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("ফাইল: ${log.fileName}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "অ্যাডমিন: ${log.adminEmail} • ${formatVaultDate(dateMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Sign Out
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(copy.text(AppCopyKeys.AUTH_SIGN_OUT_BTN), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditProfile = false },
            onSave = { n, p, d ->
                showEditProfile = false
                onUpdateProfile(n, p, d)
            }
        )
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            config = config,
            onDismiss = { showChangePinDialog = false },
            onPinChanged = { newPin ->
                showChangePinDialog = false
                onChangeCalculatorPin(newPin)
            }
        )
    }

    if (showResetPinConfirm) {
        AlertDialog(
            onDismissRequest = { showResetPinConfirm = false },
            containerColor = ObsidianSurface,
            title = { Text("ক্যালকুলেটর পিন রিসেট করবেন?") },
            text = {
                Text("পিন রিসেট করলে বর্তমান পাসওয়ার্ড মুছে যাবে এবং ক্যালকুলেটরে গিয়ে নতুন ৪ বা ৬ সংখ্যার পিন সেট করতে হবে।")
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetPinConfirm = false
                    onResetCalculatorPin()
                }) {
                    Text("রিসেট করুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetPinConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ChangePinDialog(
    config: VaultSecurityConfig,
    onDismiss: () -> Unit,
    onPinChanged: (String) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("পাসওয়ার্ড পরিবর্তন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) currentPin = it; errorMsg = null },
                    label = { Text("বর্তমান পিন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it; errorMsg = null },
                    label = { Text("নতুন পিন (৪ বা ৬ সংখ্যা)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it; errorMsg = null },
                    label = { Text("নতুন পিন পুনরায় দিন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!VaultCryptoManager.verifyPin(currentPin, config.pinHash, config.pinSalt)) {
                    errorMsg = "বর্তমান পিন সঠিক নয়"
                } else if (newPin.length != 4 && newPin.length != 6) {
                    errorMsg = "নতুন পিন অবশ্যই ৪ বা ৬ সংখ্যার হতে হবে"
                } else if (newPin != confirmPin) {
                    errorMsg = "নতুন পিন দুটো মেলেনি"
                } else {
                    onPinChanged(newPin)
                }
            }) {
                Text(stringResource(R.string.save), color = VaultEmeraldBright)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun OfficeToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) VaultEmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                    checkedTrackColor = VaultEmerald
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: StaffProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember(profile) { mutableStateOf(profile.displayName) }
    var phone by remember(profile) { mutableStateOf(profile.phoneNumber) }
    var department by remember(profile) { mutableStateOf(profile.department) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("প্রোফাইল আপডেট") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("পূর্ণ নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 25) phone = it },
                    label = { Text("সক্রিয় মোবাইল নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = department,
                    onValueChange = { if (it.length <= 60) department = it },
                    label = { Text("বিভাগ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, phone, department) }) {
                Text(stringResource(R.string.save), color = VaultEmeraldBright)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
