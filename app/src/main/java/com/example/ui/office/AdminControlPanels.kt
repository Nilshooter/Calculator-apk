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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminRecord
import com.example.data.AppConfigRecord
import com.example.data.AppCopyCatalog
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.OfficeRepository
import com.example.data.RecoveryLogRecord
import com.example.data.StaffProfile
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.VaultEmeraldContainer
import com.example.ui.theme.WarmAmberBright
import com.example.ui.theme.WarmAmberContainer
import com.example.ui.vault.formatVaultDate

@Composable
fun AdminLiveTextEditorPanel(
    currentConfig: AppConfigRecord,
    onSaveConfig: (AppConfigRecord) -> Unit,
    onResetAll: () -> Unit
) {
    val draftStrings = remember { mutableStateMapOf<String, String>() }
    var searchQuery by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(currentConfig.strings) {
        draftStrings.clear()
        AppCopyCatalog.fields.forEach { spec ->
            draftStrings[spec.key] = currentConfig.text(spec.key)
        }
    }

    val filteredFields = remember(searchQuery) {
        if (searchQuery.isBlank()) AppCopyCatalog.fields
        else {
            val q = searchQuery.trim().lowercase()
            AppCopyCatalog.fields.filter {
                it.label.lowercase().contains(q) ||
                    it.section.lowercase().contains(q) ||
                    it.key.lowercase().contains(q) ||
                    (draftStrings[it.key]?.lowercase()?.contains(q) == true)
            }
        }
    }

    val grouped = remember(filteredFields) {
        filteredFields.groupBy { it.section }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky Action Header
        Surface(
            color = ObsidianSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "লাইভ টেক্সট এডিটর — অ্যাপের প্রতিটি অক্ষর এখান থেকে পরিবর্তন করুন",
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmAmberBright
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("টেক্সট বা সেকশন খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "মুছুন")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurfaceElevated,
                        unfocusedContainerColor = ObsidianSurfaceElevated,
                        focusedBorderColor = VaultEmerald
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("admin_text_editor_search")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val overrides = mutableMapOf<String, String>()
                            AppCopyCatalog.fields.forEach { spec ->
                                val currentVal = draftStrings[spec.key].orEmpty()
                                if (currentVal.isNotEmpty() && currentVal != spec.defaultValue) {
                                    overrides[spec.key] = currentVal
                                }
                            }
                            onSaveConfig(currentConfig.copy(strings = overrides))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultEmerald,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_save_all_texts_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সব পরিবর্তন লাইভ সেভ")
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        border = BorderStroke(1.dp, ObsidianOutline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("admin_reset_all_texts_button")
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ডিফল্ট")
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            grouped.forEach { (section, specs) ->
                item(key = "section_$section") {
                    Text(
                        text = section,
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultEmeraldBright,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(specs, key = { it.key }) { spec ->
                    val value = draftStrings[spec.key] ?: spec.defaultValue
                    val isModified = value != spec.defaultValue
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isModified) WarmAmberBright.copy(alpha = 0.65f) else ObsidianOutline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = spec.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isModified) WarmAmberBright else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isModified) {
                                    TextButton(onClick = { draftStrings[spec.key] = spec.defaultValue }) {
                                        Text("রিসেট", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = value,
                                onValueChange = { if (it.length <= 1000) draftStrings[spec.key] = it },
                                singleLine = !spec.multiLine,
                                minLines = if (spec.multiLine) 2 else 1,
                                maxLines = if (spec.multiLine) 5 else 1,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VaultEmerald
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("text_edit_${spec.key}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ObsidianSurface,
            title = { Text("সব টেক্সট ও সেটিংস ডিফল্ট করবেন?") },
            text = { Text("অ্যাপের সকল কাস্টম টেক্সট এবং সিস্টেম কন্ট্রোল পূর্বের ডিফল্ট অবস্থায় ফিরে যাবে।") },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onResetAll()
                }) {
                    Text("রিসেট করুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun AdminSystemControlsPanel(
    currentConfig: AppConfigRecord,
    onSaveConfig: (AppConfigRecord) -> Unit
) {
    var allowUploads by remember(currentConfig) { mutableStateOf(currentConfig.allowStaffUploads) }
    var allowDelete by remember(currentConfig) { mutableStateOf(currentConfig.allowStaffDeleteFiles) }
    var allowNotes by remember(currentConfig) { mutableStateOf(currentConfig.allowStaffNotes) }
    var maintenanceMode by remember(currentConfig) { mutableStateOf(currentConfig.maintenanceMode) }
    var maintenanceMessage by remember(currentConfig) { mutableStateOf(currentConfig.maintenanceMessage) }
    var announcementBanner by remember(currentConfig) { mutableStateOf(currentConfig.announcementBanner) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = WarmAmberBright)
                        Text("অফিস নোটিশ ব্যানার (সবার স্ক্রিনে লাইভ দেখাবে)", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = announcementBanner,
                        onValueChange = { if (it.length <= 500) announcementBanner = it },
                        placeholder = { Text("খালি রাখলে কোনো নোটিশ ব্যানার দেখাবে না...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("admin_announcement_input")
                    )
                }
            }
        }

        item {
            AdminPolicyToggleCard(
                title = "স্টাফ ফাইল ও ছবি আপলোড",
                subtitle = "বন্ধ করলে স্টাফরা নতুন ছবি বা ডকুমেন্ট আপলোড করতে পারবেন না",
                checked = allowUploads,
                onCheckedChange = { allowUploads = it },
                testTag = "admin_toggle_uploads"
            )
        }
        item {
            AdminPolicyToggleCard(
                title = "স্টাফকে ফাইল মুছার অনুমতি",
                subtitle = "বন্ধ করলে স্টাফরা আপলোডকৃত অফিস ফাইল ডিলিট করতে পারবেন না (শুধু অ্যাডমিন পারবেন)",
                checked = allowDelete,
                onCheckedChange = { allowDelete = it },
                testTag = "admin_toggle_delete"
            )
        }
        item {
            AdminPolicyToggleCard(
                title = "স্টাফ অফিস নোট তৈরি",
                subtitle = "বন্ধ করলে স্টাফরা নতুন নোট যোগ করতে পারবেন না",
                checked = allowNotes,
                onCheckedChange = { allowNotes = it },
                testTag = "admin_toggle_notes"
            )
        }
        item {
            AdminPolicyToggleCard(
                title = "মেইনটেন্যান্স মোড (অ্যাপ লক)",
                subtitle = "চালু করলে অ্যাডমিন ছাড়া সকল স্টাফের জন্য অ্যাপটি সাময়িকভাবে বন্ধ দেখাবে",
                checked = maintenanceMode,
                onCheckedChange = { maintenanceMode = it },
                testTag = "admin_toggle_maintenance"
            )
        }

        if (maintenanceMode) {
            item {
                OutlinedTextField(
                    value = maintenanceMessage,
                    onValueChange = { if (it.length <= 500) maintenanceMessage = it },
                    label = { Text("মেইনটেন্যান্স বার্তা") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_maintenance_msg_input")
                )
            }
        }

        item {
            Button(
                onClick = {
                    onSaveConfig(
                        currentConfig.copy(
                            allowStaffUploads = allowUploads,
                            allowStaffDeleteFiles = allowDelete,
                            allowStaffNotes = allowNotes,
                            maintenanceMode = maintenanceMode,
                            maintenanceMessage = maintenanceMessage,
                            announcementBanner = announcementBanner
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultEmerald,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_save_controls_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("সিস্টেম কন্ট্রোল সেভ করুন", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun AdminPolicyToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = checked,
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
fun AdminRolesAndAuditPanel(
    staffList: List<StaffProfile>,
    extraAdmins: List<AdminRecord>,
    logs: List<RecoveryLogRecord>,
    onGrantAdmin: (StaffProfile) -> Unit,
    onRevokeAdmin: (AdminRecord) -> Unit
) {
    val copy = LocalAppCopy.current
    val extraAdminIds = remember(extraAdmins) { extraAdmins.map { it.id }.toSet() }
    val promotableStaff = remember(staffList, extraAdminIds) {
        staffList.filter { staff ->
            staff.email.lowercase() !in OfficeRepository.BOOTSTRAPPED_ADMIN_EMAILS &&
                staff.userId !in extraAdminIds
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Permanent Super Admins
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WarmAmberContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, WarmAmberBright.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = WarmAmberBright)
                        Text("স্থায়ী সুপার অ্যাডমিন অ্যাকাউন্ট (৩ জন)", style = MaterialTheme.typography.titleMedium)
                    }
                    OfficeRepository.BOOTSTRAPPED_ADMIN_EMAILS.sorted().forEach { email ->
                        Text(
                            text = "• $email",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Dynamic Additional Admins
        if (extraAdmins.isNotEmpty()) {
            item {
                Text(
                    text = "অতিরিক্ত অনুমোদিত অ্যাডমিন (${extraAdmins.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultEmeraldBright
                )
            }
            items(extraAdmins, key = { it.id }) { admin ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = VaultEmeraldBright)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = admin.email,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onRevokeAdmin(admin) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "অ্যাডমিন বাতিল",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Promote Registered Staff to Admin
        if (promotableStaff.isNotEmpty()) {
            item {
                Text(
                    text = "স্টাফকে অ্যাডমিন অনুমতি দিন",
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultEmeraldBright
                )
            }
            items(promotableStaff, key = { "promote_${it.userId}" }) { staff ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(staff.displayName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${staff.email} • ${staff.phoneNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onGrantAdmin(staff) }) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("অ্যাডমিন করুন")
                        }
                    }
                }
            }
        }

        // Audit Logs
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = VaultEmeraldBright, modifier = Modifier.size(18.dp))
                Text(
                    text = copy.text(AppCopyKeys.ADMIN_RECOVERY_LOGS),
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultEmeraldBright
                )
            }
        }
        if (logs.isEmpty()) {
            item {
                Text(
                    text = "এখনো কোনো ফাইল রিকভারি অডিট লগ রেকর্ড হয়নি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(logs.take(25), key = { it.id }) { log ->
                val dateMs = log.createdAt?.toDate()?.time ?: 0L
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "রিকভারকৃত ফাইল: ${log.fileName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "স্টাফ ফোল্ডার: ${log.staffPhone} • অ্যাডমিন: ${log.adminEmail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultEmeraldBright
                        )
                        if (dateMs > 0L) {
                            Text(
                                text = formatVaultDate(dateMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
