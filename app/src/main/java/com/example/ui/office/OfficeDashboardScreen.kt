package com.example.ui.office

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.OfficeFileRecord
import com.example.data.StaffProfile
import com.example.data.UiState
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.VaultEmeraldContainer
import com.example.ui.theme.WarmAmberBright
import com.example.ui.theme.WarmAmberContainer
import com.example.viewmodel.OfficeTab
import com.example.viewmodel.OfficeViewModel

private data class OfficeNavDestination(
    val tab: OfficeTab,
    val labelKey: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficeDashboardScreen(
    profile: StaffProfile,
    viewModel: OfficeViewModel,
    isBiometricAvailable: Boolean,
    onLockVault: () -> Unit,
    onSignOut: () -> Unit
) {
    val copy = LocalAppCopy.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val securityConfig by viewModel.securityConfig.collectAsStateWithLifecycle()
    val myFilesState by viewModel.myFilesState.collectAsStateWithLifecycle()
    val myNotesState by viewModel.myNotesState.collectAsStateWithLifecycle()
    val adminStaffListState by viewModel.adminStaffListState.collectAsStateWithLifecycle()
    val adminAllFilesState by viewModel.adminAllFilesState.collectAsStateWithLifecycle()
    val adminAllNotesState by viewModel.adminAllNotesState.collectAsStateWithLifecycle()
    val adminListState by viewModel.adminListState.collectAsStateWithLifecycle()
    val recoveryLogsState by viewModel.recoveryLogsState.collectAsStateWithLifecycle()

    val canUpload = uiState.isAdmin || copy.allowStaffUploads
    val canDeleteFiles = uiState.isAdmin || copy.allowStaffDeleteFiles
    val canCreateNotes = uiState.isAdmin || copy.allowStaffNotes

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    var pendingExportRecord by remember { mutableStateOf<OfficeFileRecord?>(null) }
    var pendingExportIsAdminRecovery by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.uploadFiles(uris)
        }
    }

    // Zero-permission Storage Access Framework document picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadFiles(listOf(uri))
        }
    }

    // Zero-permission SAF export/recovery saver
    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val record = pendingExportRecord
        val isAdminRecovery = pendingExportIsAdminRecovery
        pendingExportRecord = null
        pendingExportIsAdminRecovery = false
        if (destUri != null && record != null) {
            viewModel.exportFile(record, destUri, isAdminRecovery)
        }
    }

    val startExport: (OfficeFileRecord, Boolean) -> Unit = { record, isAdminRecovery ->
        pendingExportRecord = record
        pendingExportIsAdminRecovery = isAdminRecovery
        exportDocumentLauncher.launch(record.fileName.ifBlank { "office_backup_file" })
    }

    BackHandler(
        enabled = uiState.previewFile != null ||
            uiState.isCreatingNote ||
            uiState.editingNote != null ||
            uiState.selectedAdminStaffUid != null ||
            uiState.activeTab != OfficeTab.FILES
    ) {
        when {
            uiState.previewFile != null -> viewModel.closeFilePreview()
            uiState.isCreatingNote || uiState.editingNote != null -> viewModel.closeNoteEditor()
            uiState.selectedAdminStaffUid != null -> viewModel.selectAdminStaff(null)
            else -> viewModel.selectTab(OfficeTab.FILES)
        }
    }

    val destinations = remember(uiState.isAdmin) {
        buildList {
            add(
                OfficeNavDestination(
                    tab = OfficeTab.FILES,
                    labelKey = AppCopyKeys.NAV_FILES,
                    selectedIcon = Icons.Filled.FolderShared,
                    unselectedIcon = Icons.Outlined.FolderShared,
                    testTag = "nav_tab_files"
                )
            )
            add(
                OfficeNavDestination(
                    tab = OfficeTab.NOTES,
                    labelKey = AppCopyKeys.NAV_NOTES,
                    selectedIcon = Icons.Filled.Description,
                    unselectedIcon = Icons.Outlined.Description,
                    testTag = "nav_tab_notes"
                )
            )
            if (uiState.isAdmin) {
                add(
                    OfficeNavDestination(
                        tab = OfficeTab.ADMIN,
                        labelKey = AppCopyKeys.NAV_ADMIN,
                        selectedIcon = Icons.Filled.AdminPanelSettings,
                        unselectedIcon = Icons.Outlined.AdminPanelSettings,
                        testTag = "nav_tab_admin"
                    )
                )
            }
            add(
                OfficeNavDestination(
                    tab = OfficeTab.SETTINGS,
                    labelKey = AppCopyKeys.NAV_SETTINGS,
                    selectedIcon = Icons.Filled.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    testTag = "nav_tab_settings"
                )
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.weight(0.15f))
                    destinations.forEach { dest ->
                        val selected = uiState.activeTab == dest.tab
                        val label = copy.text(dest.labelKey)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(dest.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label, maxLines = 1) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = VaultEmeraldBright,
                                selectedTextColor = VaultEmeraldBright,
                                indicatorColor = VaultEmeraldContainer
                            ),
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = ObsidianSurface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = copy.text(AppCopyKeys.APP_TITLE),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (uiState.isAdmin) WarmAmberContainer else VaultEmeraldContainer
                                ) {
                                    Text(
                                        text = if (uiState.isAdmin) {
                                            copy.text(AppCopyKeys.ROLE_BADGE_ADMIN)
                                        } else {
                                            copy.text(AppCopyKeys.ROLE_BADGE_STAFF)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (uiState.isAdmin) WarmAmberBright else VaultEmeraldBright,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onLockVault,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("lock_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "ভল্ট লক করুন",
                                    tint = WarmAmberBright
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(containerColor = ObsidianSurface) {
                            destinations.forEach { dest ->
                                val selected = uiState.activeTab == dest.tab
                                val label = copy.text(dest.labelKey)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = VaultEmeraldBright,
                                        selectedTextColor = VaultEmeraldBright,
                                        indicatorColor = VaultEmeraldContainer
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    when {
                        uiState.activeTab == OfficeTab.FILES && canUpload -> {
                            FloatingActionButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                containerColor = VaultEmerald,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.testTag("fab_upload_photo")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = copy.text(AppCopyKeys.UPLOAD_PHOTO_BTN))
                            }
                        }
                        uiState.activeTab == OfficeTab.NOTES && canCreateNotes -> {
                            FloatingActionButton(
                                onClick = { viewModel.startNewNote() },
                                containerColor = VaultEmerald,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.testTag("fab_new_note")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = copy.text(AppCopyKeys.NEW_NOTE_BTN))
                            }
                        }
                        else -> Unit
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Live Admin Office Announcement Banner
                        if (copy.announcementBanner.isNotBlank()) {
                            Surface(
                                color = WarmAmberContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, WarmAmberBright.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = WarmAmberBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = copy.announcementBanner,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            when (uiState.activeTab) {
                                OfficeTab.FILES -> {
                                    OfficeFilesTab(
                                        profile = profile,
                                        filesState = myFilesState,
                                        canUpload = canUpload,
                                        canDelete = canDeleteFiles,
                                        onUploadPhotos = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onUploadDocument = {
                                            documentPickerLauncher.launch(arrayOf("*/*"))
                                        },
                                        onOpenPreview = { viewModel.openFilePreview(it) },
                                        onExportFile = { record -> startExport(record, false) },
                                        onDeleteFile = { viewModel.deleteFile(it) }
                                    )
                                }

                                OfficeTab.NOTES -> {
                                    OfficeNotesTab(
                                        notesState = myNotesState,
                                        canCreateNote = canCreateNotes,
                                        searchQuery = uiState.noteSearchQuery,
                                        onSearchChange = viewModel::setNoteSearchQuery,
                                        onOpenNote = viewModel::openNote,
                                        onTogglePin = viewModel::toggleNotePin,
                                        onCreateNote = viewModel::startNewNote
                                    )
                                }

                                OfficeTab.ADMIN -> {
                                    if (uiState.isAdmin) {
                                        AdminRecoveryTab(
                                            activeSubTab = uiState.activeAdminSubTab,
                                            appConfig = copy,
                                            staffListState = adminStaffListState,
                                            allFilesState = adminAllFilesState,
                                            allNotesState = adminAllNotesState,
                                            adminListState = adminListState,
                                            recoveryLogsState = recoveryLogsState,
                                            searchQuery = uiState.adminSearchQuery,
                                            selectedStaffUid = uiState.selectedAdminStaffUid,
                                            onSelectSubTab = viewModel::selectAdminSubTab,
                                            onSearchChange = viewModel::setAdminSearchQuery,
                                            onSelectStaff = viewModel::selectAdminStaff,
                                            onPreviewFile = { viewModel.openFilePreview(it) },
                                            onRecoverExportFile = { record -> startExport(record, true) },
                                            onRenameFile = viewModel::renameFile,
                                            onDeleteFile = viewModel::deleteFile,
                                            onCreateNoteForStaff = viewModel::startAdminNoteForStaff,
                                            onEditStaffNote = viewModel::openAdminNote,
                                            onUpdateStaff = viewModel::adminUpdateStaff,
                                            onDeleteStaff = viewModel::adminDeleteStaff,
                                            onSaveAppConfig = viewModel::saveAppConfig,
                                            onResetAppConfig = viewModel::resetAppConfig,
                                            onGrantAdmin = viewModel::grantAdmin,
                                            onRevokeAdmin = viewModel::revokeAdmin
                                        )
                                    } else {
                                        viewModel.selectTab(OfficeTab.FILES)
                                    }
                                }

                                OfficeTab.SETTINGS -> {
                                    val myLogs = (recoveryLogsState as? UiState.Success)?.data.orEmpty()
                                    OfficeSettingsTab(
                                        profile = profile,
                                        isAdmin = uiState.isAdmin,
                                        config = securityConfig,
                                        isBiometricAvailable = isBiometricAvailable,
                                        myRecoveryLogs = myLogs,
                                        onUpdateProfile = { name, phone, dept ->
                                            viewModel.saveStaffProfile(
                                                displayName = name,
                                                phoneNumber = phone,
                                                department = dept,
                                                consentAccepted = true,
                                                isExisting = true
                                            )
                                        },
                                        onLockCalculatorVault = onLockVault,
                                        onChangeAutoLockMinutes = viewModel::setAutoLockMinutes,
                                        onChangeCalculatorPin = viewModel::changeCalculatorPin,
                                        onResetCalculatorPin = {
                                            viewModel.resetCalculatorPin()
                                            onLockVault()
                                        },
                                        onToggleBiometric = viewModel::setBiometricEnabled,
                                        onToggleAutoLock = viewModel::setAutoLockEnabled,
                                        onToggleScreenshotBlock = viewModel::setBlockScreenshots,
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isBusy) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianSurfaceElevated
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = VaultEmeraldBright,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = uiState.busyMessage.ifBlank { "প্রক্রিয়াকরণ চলছে..." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // File Preview Modal
    uiState.previewFile?.let { record ->
        val isAdminRecovery = uiState.activeTab == OfficeTab.ADMIN
        OfficeFilePreviewDialog(
            record = record,
            bitmap = uiState.previewBitmap,
            isLoading = uiState.isLoadingPreview,
            isAdminRecovery = isAdminRecovery,
            onDismiss = viewModel::closeFilePreview,
            onExport = { startExport(it, isAdminRecovery) }
        )
    }

    // Note Editor Modal
    if (uiState.isCreatingNote || uiState.editingNote != null) {
        OfficeNoteEditorDialog(
            initialNote = uiState.editingNote,
            onDismiss = viewModel::closeNoteEditor,
            onSave = viewModel::saveNote,
            onDelete = { noteId -> viewModel.deleteNote(noteId) }
        )
    }
}
