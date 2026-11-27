package com.example.ui.office

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminRecord
import com.example.data.AppConfigRecord
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.OfficeFileRecord
import com.example.data.OfficeNoteRecord
import com.example.data.RecoveryLogRecord
import com.example.data.StaffProfile
import com.example.data.UiState
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.VaultEmeraldContainer
import com.example.ui.theme.WarmAmberBright
import com.example.ui.theme.WarmAmberContainer
import com.example.viewmodel.AdminSubTab

@Composable
fun AdminRecoveryTab(
    activeSubTab: AdminSubTab,
    appConfig: AppConfigRecord,
    staffListState: UiState<List<StaffProfile>>,
    allFilesState: UiState<List<OfficeFileRecord>>,
    allNotesState: UiState<List<OfficeNoteRecord>>,
    adminListState: UiState<List<AdminRecord>>,
    recoveryLogsState: UiState<List<RecoveryLogRecord>>,
    searchQuery: String,
    selectedStaffUid: String?,
    onSelectSubTab: (AdminSubTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectStaff: (String?) -> Unit,
    onPreviewFile: (OfficeFileRecord) -> Unit,
    onRecoverExportFile: (OfficeFileRecord) -> Unit,
    onRenameFile: (OfficeFileRecord, String) -> Unit,
    onDeleteFile: (OfficeFileRecord) -> Unit,
    onCreateNoteForStaff: (StaffProfile) -> Unit,
    onEditStaffNote: (OfficeNoteRecord, StaffProfile) -> Unit,
    onUpdateStaff: (staffUid: String, name: String, phone: String, dept: String, suspended: Boolean) -> Unit,
    onDeleteStaff: (staffUid: String) -> Unit,
    onSaveAppConfig: (AppConfigRecord) -> Unit,
    onResetAppConfig: () -> Unit,
    onGrantAdmin: (StaffProfile) -> Unit,
    onRevokeAdmin: (AdminRecord) -> Unit
) {
    val copy = LocalAppCopy.current
    val staffList = (staffListState as? UiState.Success)?.data.orEmpty()
    val allFiles = (allFilesState as? UiState.Success)?.data.orEmpty()
    val allNotes = (allNotesState as? UiState.Success)?.data.orEmpty()
    val extraAdmins = (adminListState as? UiState.Success)?.data.orEmpty()
    val logs = (recoveryLogsState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        // Admin Mode Sub-Navigation Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminSubTabChip("স্টাফ ও ফাইল", activeSubTab == AdminSubTab.STAFF_DATA, "admin_subtab_staff") {
                onSelectSubTab(AdminSubTab.STAFF_DATA)
            }
            AdminSubTabChip("টেক্সট এডিটর", activeSubTab == AdminSubTab.TEXT_EDITOR, "admin_subtab_text") {
                onSelectSubTab(AdminSubTab.TEXT_EDITOR)
            }
            AdminSubTabChip("সিস্টেম কন্ট্রোল", activeSubTab == AdminSubTab.SYSTEM_CONTROLS, "admin_subtab_controls") {
                onSelectSubTab(AdminSubTab.SYSTEM_CONTROLS)
            }
            AdminSubTabChip("অ্যাডমিন ও অডিট", activeSubTab == AdminSubTab.ADMINS_AUDIT, "admin_subtab_audit") {
                onSelectSubTab(AdminSubTab.ADMINS_AUDIT)
            }
        }

        when (activeSubTab) {
            AdminSubTab.TEXT_EDITOR -> {
                AdminLiveTextEditorPanel(
                    currentConfig = appConfig,
                    onSaveConfig = onSaveAppConfig,
                    onResetAll = onResetAppConfig
                )
            }

            AdminSubTab.SYSTEM_CONTROLS -> {
                AdminSystemControlsPanel(
                    currentConfig = appConfig,
                    onSaveConfig = onSaveAppConfig
                )
            }

            AdminSubTab.ADMINS_AUDIT -> {
                AdminRolesAndAuditPanel(
                    staffList = staffList,
                    extraAdmins = extraAdmins,
                    logs = logs,
                    onGrantAdmin = onGrantAdmin,
                    onRevokeAdmin = onRevokeAdmin
                )
            }

            AdminSubTab.STAFF_DATA -> {
                AdminStaffDataSection(
                    staffListState = staffListState,
                    staffList = staffList,
                    allFiles = allFiles,
                    allNotes = allNotes,
                    searchQuery = searchQuery,
                    selectedStaffUid = selectedStaffUid,
                    panelTitle = copy.text(AppCopyKeys.ADMIN_PANEL_TITLE),
                    searchHint = copy.text(AppCopyKeys.ADMIN_SEARCH_HINT),
                    staffFoldersHeader = copy.text(AppCopyKeys.ADMIN_STAFF_FOLDERS),
                    recoverLabel = copy.text(AppCopyKeys.ADMIN_RECOVER_EXPORT),
                    onSearchChange = onSearchChange,
                    onSelectStaff = onSelectStaff,
                    onPreviewFile = onPreviewFile,
                    onRecoverExportFile = onRecoverExportFile,
                    onRenameFile = onRenameFile,
                    onDeleteFile = onDeleteFile,
                    onCreateNoteForStaff = onCreateNoteForStaff,
                    onEditStaffNote = onEditStaffNote,
                    onUpdateStaff = onUpdateStaff,
                    onDeleteStaff = onDeleteStaff
                )
            }
        }
    }
}

@Composable
private fun AdminSubTabChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = VaultEmeraldContainer,
            selectedLabelColor = VaultEmeraldBright
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun AdminStaffDataSection(
    staffListState: UiState<List<StaffProfile>>,
    staffList: List<StaffProfile>,
    allFiles: List<OfficeFileRecord>,
    allNotes: List<OfficeNoteRecord>,
    searchQuery: String,
    selectedStaffUid: String?,
    panelTitle: String,
    searchHint: String,
    staffFoldersHeader: String,
    recoverLabel: String,
    onSearchChange: (String) -> Unit,
    onSelectStaff: (String?) -> Unit,
    onPreviewFile: (OfficeFileRecord) -> Unit,
    onRecoverExportFile: (OfficeFileRecord) -> Unit,
    onRenameFile: (OfficeFileRecord, String) -> Unit,
    onDeleteFile: (OfficeFileRecord) -> Unit,
    onCreateNoteForStaff: (StaffProfile) -> Unit,
    onEditStaffNote: (OfficeNoteRecord, StaffProfile) -> Unit,
    onUpdateStaff: (staffUid: String, name: String, phone: String, dept: String, suspended: Boolean) -> Unit,
    onDeleteStaff: (staffUid: String) -> Unit
) {
    val selectedStaff = remember(staffList, selectedStaffUid) {
        staffList.firstOrNull { it.userId == selectedStaffUid }
    }

    var editingStaff by remember { mutableStateOf<StaffProfile?>(null) }
    var deletingStaff by remember { mutableStateOf<StaffProfile?>(null) }
    var renamingFile by remember { mutableStateOf<OfficeFileRecord?>(null) }
    var deletingFile by remember { mutableStateOf<OfficeFileRecord?>(null) }

    if (selectedStaff != null) {
        val staffFiles = remember(allFiles, selectedStaff.userId) {
            allFiles.filter { it.ownerUid == selectedStaff.userId }
        }
        val staffNotes = remember(allNotes, selectedStaff.userId) {
            allNotes.filter { it.ownerUid == selectedStaff.userId }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = VaultEmeraldContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onSelectStaff(null) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_back_to_staff")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পেছনে")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedStaff.displayName} (${selectedStaff.phoneNumber})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${selectedStaff.department} • ${if (selectedStaff.suspended) "স্থগিত" else "সক্রিয়"} • ${staffFiles.size} ফাইল • ${staffNotes.size} নোট",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedStaff.suspended) MaterialTheme.colorScheme.error else VaultEmeraldBright
                        )
                    }
                    IconButton(
                        onClick = { editingStaff = selectedStaff },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_edit_staff_button")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "স্টাফ সম্পাদনা", tint = WarmAmberBright)
                    }
                    IconButton(
                        onClick = { deletingStaff = selectedStaff },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_delete_staff_button")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "স্টাফ মুছুন", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        text = "অফিস ফাইলসমূহ (${staffFiles.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = VaultEmeraldBright
                    )
                }
                if (staffFiles.isEmpty()) {
                    item {
                        Text(
                            text = "এই স্টাফের কোনো ফাইল এখনো ক্লাউডে নেই।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(staffFiles, key = { it.id }) { file ->
                        Column {
                            OfficeFileItemCard(
                                record = file,
                                onClick = { onPreviewFile(file) },
                                onExport = { onRecoverExportFile(file) },
                                onDelete = { deletingFile = file },
                                exportLabel = recoverLabel
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { renamingFile = file }) {
                                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("নাম পরিবর্তন", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "অফিস নোটসমূহ (${staffNotes.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultEmeraldBright
                        )
                        TextButton(onClick = { onCreateNoteForStaff(selectedStaff) }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("নোট যোগ করুন")
                        }
                    }
                }
                if (staffNotes.isEmpty()) {
                    item {
                        Text(
                            text = "এই স্টাফের কোনো অফিস নোট নেই।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(staffNotes, key = { it.id }) { note ->
                        OfficeNoteCard(
                            note = note,
                            onClick = { onEditStaffNote(note, selectedStaff) }
                        )
                    }
                }
            }
        }
    } else {
        val filteredStaff = remember(staffList, searchQuery) {
            if (searchQuery.isBlank()) staffList
            else {
                val q = searchQuery.trim().lowercase()
                staffList.filter {
                    it.phoneNumber.lowercase().contains(q) ||
                        it.displayName.lowercase().contains(q) ||
                        it.department.lowercase().contains(q) ||
                        it.email.lowercase().contains(q)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = WarmAmberContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, WarmAmberBright.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = WarmAmberBright,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = panelTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AdminStatPill("মোট স্টাফ", staffList.size.toString())
                            AdminStatPill("ক্লাউড ফাইল", allFiles.size.toString())
                            AdminStatPill("অফিস নোট", allNotes.size.toString())
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(searchHint) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "মুছুন")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurfaceElevated,
                        unfocusedContainerColor = ObsidianSurfaceElevated,
                        focusedBorderColor = VaultEmerald
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("admin_search_input")
                )
            }

            item {
                Text(
                    text = staffFoldersHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultEmeraldBright
                )
            }

            if (staffListState is UiState.Loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = VaultEmeraldBright)
                    }
                }
            } else if (filteredStaff.isEmpty()) {
                item {
                    Text(
                        text = "কোনো নিবন্ধিত স্টাফ ফোল্ডার পাওয়া যায়নি।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(filteredStaff, key = { it.userId }) { staff ->
                    val countFiles = allFiles.count { it.ownerUid == staff.userId }
                    val countNotes = allNotes.count { it.ownerUid == staff.userId }
                    Surface(
                        onClick = { onSelectStaff(staff.userId) },
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (staff.suspended) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                            else ObsidianOutline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("staff_folder_${staff.userId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (staff.suspended) MaterialTheme.colorScheme.errorContainer else VaultEmeraldContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (staff.suspended) MaterialTheme.colorScheme.error else VaultEmeraldBright,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Phone,
                                        contentDescription = null,
                                        tint = VaultEmeraldBright,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = staff.phoneNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (staff.suspended) {
                                        Text(
                                            text = "• স্থগিত",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Text(
                                    text = "${staff.displayName} • ${staff.department}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$countFiles ফাইল • $countNotes নোট",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultEmeraldBright
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Admin Edit Staff Modal
    editingStaff?.let { staff ->
        var name by remember(staff) { mutableStateOf(staff.displayName) }
        var phone by remember(staff) { mutableStateOf(staff.phoneNumber) }
        var dept by remember(staff) { mutableStateOf(staff.department) }
        var suspended by remember(staff) { mutableStateOf(staff.suspended) }

        AlertDialog(
            onDismissRequest = { editingStaff = null },
            containerColor = ObsidianSurface,
            title = { Text("স্টাফ প্রোফাইল কন্ট্রোল") },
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
                        label = { Text("মোবাইল নম্বর") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dept,
                        onValueChange = { if (it.length <= 60) dept = it },
                        label = { Text("বিভাগ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("অ্যাকাউন্ট স্থগিত (Suspend)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = suspended, onCheckedChange = { suspended = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    editingStaff = null
                    onUpdateStaff(staff.userId, name, phone, dept, suspended)
                }) {
                    Text("সংরক্ষণ", color = VaultEmeraldBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingStaff = null }) { Text("বাতিল") }
            }
        )
    }

    // Delete Staff Confirmation
    deletingStaff?.let { staff ->
        AlertDialog(
            onDismissRequest = { deletingStaff = null },
            containerColor = ObsidianSurface,
            title = { Text("স্টাফ প্রোফাইল মুছে ফেলবেন?") },
            text = { Text("‘${staff.displayName}’ (${staff.phoneNumber}) এর প্রোফাইল মুছে ফেলা হবে।") },
            confirmButton = {
                TextButton(onClick = {
                    deletingStaff = null
                    onDeleteStaff(staff.userId)
                }) {
                    Text("মুছে ফেলুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStaff = null }) { Text("বাতিল") }
            }
        )
    }

    // Rename File Dialog
    renamingFile?.let { file ->
        var newName by remember(file) { mutableStateOf(file.fileName) }
        AlertDialog(
            onDismissRequest = { renamingFile = null },
            containerColor = ObsidianSurface,
            title = { Text("ফাইলের নাম পরিবর্তন") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 160) newName = it },
                    label = { Text("নতুন নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renamingFile = null
                    onRenameFile(file, newName)
                }) {
                    Text("সংরক্ষণ", color = VaultEmeraldBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingFile = null }) { Text("বাতিল") }
            }
        )
    }

    // Delete File Confirmation
    deletingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { deletingFile = null },
            containerColor = ObsidianSurface,
            title = { Text("ফাইলটি মুছে ফেলবেন?") },
            text = { Text("‘${file.fileName}’ ক্লাউড স্টোরেজ থেকে স্থায়ীভাবে মুছে যাবে।") },
            confirmButton = {
                TextButton(onClick = {
                    deletingFile = null
                    onDeleteFile(file)
                }) {
                    Text("মুছে ফেলুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFile = null }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
private fun AdminStatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = WarmAmberBright
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
