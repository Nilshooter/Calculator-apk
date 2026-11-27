package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRecord
import com.example.data.AppConfigRecord
import com.example.data.OfficeFileRecord
import com.example.data.OfficeNoteRecord
import com.example.data.OfficeRepository
import com.example.data.RecoveryLogRecord
import com.example.data.StaffProfile
import com.example.data.UiState
import com.example.security.VaultPreferences
import com.example.security.VaultSecurityConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OfficeTab {
    FILES,
    NOTES,
    ADMIN,
    SETTINGS
}

enum class AdminSubTab {
    STAFF_DATA,
    TEXT_EDITOR,
    SYSTEM_CONTROLS,
    ADMINS_AUDIT
}

data class OfficeUiState(
    val activeTab: OfficeTab = OfficeTab.FILES,
    val activeAdminSubTab: AdminSubTab = AdminSubTab.STAFF_DATA,
    val isAdmin: Boolean = false,
    val adminCheckDone: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val noteSearchQuery: String = "",
    val adminSearchQuery: String = "",
    val selectedAdminStaffUid: String? = null,
    val previewFile: OfficeFileRecord? = null,
    val previewBitmap: Bitmap? = null,
    val isLoadingPreview: Boolean = false,
    val editingNote: OfficeNoteRecord? = null,
    val editingNoteTargetStaff: StaffProfile? = null,
    val isCreatingNote: Boolean = false,
    val isBiometricLocked: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class OfficeViewModel(
    private val repository: OfficeRepository,
    private val preferences: VaultPreferences,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private companion object {
        const val TAG = "OfficeVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _uiState = MutableStateFlow(OfficeUiState())
    val uiState: StateFlow<OfficeUiState> = _uiState.asStateFlow()

    val securityConfig: StateFlow<VaultSecurityConfig> = preferences.configFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = VaultSecurityConfig()
        )

    private val _isAdminFlow = MutableStateFlow(false)

    // Live admin-controlled UI copy & app policy settings (cached locally for pre-auth screen)
    val appConfigState: StateFlow<AppConfigRecord> = repository.observeAppConfig()
        .onEach { cfg ->
            runCatching { preferences.cacheUiCopyStrings(cfg.strings) }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing app config", firestoreError ?: error)
            emit(AppConfigRecord())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppConfigRecord())

    val staffProfileState: StateFlow<UiState<StaffProfile?>> = repository.observeStaffProfile(currentUserId)
        .map<StaffProfile?, UiState<StaffProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing staff profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "প্রোফাইল লোড করা যায়নি"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myFilesState: StateFlow<UiState<List<OfficeFileRecord>>> = repository.observeMyFiles(currentUserId)
        .map<List<OfficeFileRecord>, UiState<List<OfficeFileRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing my files", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "ফাইল লোড করা যায়নি"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myNotesState: StateFlow<UiState<List<OfficeNoteRecord>>> = repository.observeMyNotes(currentUserId)
        .map<List<OfficeNoteRecord>, UiState<List<OfficeNoteRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing my notes", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "নোট লোড করা যায়নি"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Admin-only streams: strictly gated behind _isAdminFlow == true so non-admin clients NEVER query admin collections!
    val adminStaffListState: StateFlow<UiState<List<StaffProfile>>> = _isAdminFlow
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllStaffProfiles()
                .map<List<StaffProfile>, UiState<List<StaffProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "স্টাফ তালিকা লোড করা যায়নি"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminAllFilesState: StateFlow<UiState<List<OfficeFileRecord>>> = _isAdminFlow
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllOfficeFilesForAdmin()
                .map<List<OfficeFileRecord>, UiState<List<OfficeFileRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "অফিস ফাইল লোড করা যায়নি"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminAllNotesState: StateFlow<UiState<List<OfficeNoteRecord>>> = _isAdminFlow
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllOfficeNotesForAdmin()
                .map<List<OfficeNoteRecord>, UiState<List<OfficeNoteRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "অফিস নোট লোড করা যায়নি"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminListState: StateFlow<UiState<List<AdminRecord>>> = _isAdminFlow
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAdmins()
                .map<List<AdminRecord>, UiState<List<AdminRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "অ্যাডমিন তালিকা লোড করা যায়নি"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val recoveryLogsState: StateFlow<UiState<List<RecoveryLogRecord>>> = _isAdminFlow
        .flatMapLatest { admin ->
            repository.observeRecoveryLogs(isAdmin = admin, userId = currentUserId)
                .map<List<RecoveryLogRecord>, UiState<List<RecoveryLogRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "অডিট লগ লোড করা যায়নি"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            val admin = repository.checkIsAdmin(currentUserId)
            _isAdminFlow.value = admin
            _uiState.update { it.copy(isAdmin = admin, adminCheckDone = true) }
        }
    }

    fun selectTab(tab: OfficeTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectAdminSubTab(subTab: AdminSubTab) {
        _uiState.update { it.copy(activeAdminSubTab = subTab, selectedAdminStaffUid = null) }
    }

    fun setNoteSearchQuery(query: String) {
        _uiState.update { it.copy(noteSearchQuery = query) }
    }

    fun setAdminSearchQuery(query: String) {
        _uiState.update { it.copy(adminSearchQuery = query) }
    }

    fun selectAdminStaff(uid: String?) {
        _uiState.update { it.copy(selectedAdminStaffUid = uid) }
    }

    fun setBiometricLocked(locked: Boolean) {
        _uiState.update { it.copy(isBiometricLocked = locked) }
    }

    fun onAppBackgrounded() {
        if (securityConfig.value.biometricEnabled && securityConfig.value.autoLockOnBackground) {
            _uiState.update { it.copy(isBiometricLocked = true) }
        }
    }

    // --- Profile ---

    fun saveStaffProfile(
        displayName: String,
        phoneNumber: String,
        department: String,
        consentAccepted: Boolean,
        isExisting: Boolean,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "প্রোফাইল সংরক্ষণ হচ্ছে...") }
            val result = repository.saveStaffProfile(
                displayName = displayName,
                phoneNumber = phoneNumber,
                department = department,
                consentAccepted = consentAccepted,
                isExisting = isExisting
            )
            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
            result.onSuccess {
                showSnackbar("অফিস প্রোফাইল ও মোবাইল নম্বর সফলভাবে সংরক্ষিত হয়েছে")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "প্রোফাইল সংরক্ষণ ব্যর্থ হয়েছে"
                onError(msg)
                showSnackbar(msg)
            }
        }
    }

    // --- Files ---

    fun uploadFiles(uris: List<Uri>) {
        if (!_uiState.value.isAdmin && !appConfigState.value.allowStaffUploads) {
            showSnackbar("অ্যাডমিন সাময়িকভাবে নতুন ফাইল আপলোড বন্ধ রেখেছেন")
            return
        }
        val profile = (staffProfileState.value as? UiState.Success)?.data ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "অফিস ক্লাউডে আপলোড ও সিঙ্ক হচ্ছে...") }
            var cloudCount = 0
            var localOnlyCount = 0
            for (uri in uris) {
                val res = repository.uploadOfficeFile(uri, profile)
                res.onSuccess { rec ->
                    if (rec.cloudSynced) cloudCount++ else localOnlyCount++
                }
            }
            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
            val msg = when {
                cloudCount > 0 && localOnlyCount > 0 ->
                    "$cloudCount টি ক্লাউডে সিঙ্ক ও $localOnlyCount টি বড় ফাইল লোকাল এনক্রিপ্টেড হয়েছে"
                cloudCount > 0 ->
                    "$cloudCount টি ফাইল অফিস ক্লাউডে সিঙ্কড হয়েছে (অ্যাডমিন রিকভারিযোগ্য)"
                localOnlyCount > 0 ->
                    "$localOnlyCount টি বড় ফাইল লোকাল এনক্রিপ্ট ও মেটাডেটা সিঙ্কড হয়েছে"
                else -> "ফাইল আপলোড করা যায়নি"
            }
            showSnackbar(msg)
        }
    }

    fun openFilePreview(record: OfficeFileRecord) {
        _uiState.update {
            it.copy(previewFile = record, previewBitmap = null, isLoadingPreview = true)
        }
        viewModelScope.launch {
            val bmp = repository.decodeFileBitmap(record)
            _uiState.update { it.copy(previewBitmap = bmp, isLoadingPreview = false) }
        }
    }

    fun closeFilePreview() {
        _uiState.update { it.copy(previewFile = null, previewBitmap = null, isLoadingPreview = false) }
    }

    fun exportFile(record: OfficeFileRecord, destUri: Uri, isAdminRecovery: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "ফাইল রিকভার ও এক্সপোর্ট হচ্ছে...") }
            val result = repository.exportOfficeFile(record, destUri, logAsAdminRecovery = isAdminRecovery)
            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
            result.onSuccess {
                showSnackbar(
                    if (isAdminRecovery) "‘${record.fileName}’ সফলভাবে রিকভার ও অডিট লগড হয়েছে"
                    else "‘${record.fileName}’ সফলভাবে এক্সপোর্ট হয়েছে"
                )
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "এক্সপোর্ট ব্যর্থ হয়েছে")
            }
        }
    }

    fun renameFile(record: OfficeFileRecord, newName: String) {
        viewModelScope.launch {
            val result = repository.renameOfficeFile(record.id, newName)
            result.onSuccess {
                showSnackbar("ফাইলের নাম পরিবর্তন করা হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "নাম পরিবর্তন ব্যর্থ হয়েছে")
            }
        }
    }

    fun deleteFile(record: OfficeFileRecord) {
        if (!_uiState.value.isAdmin && !appConfigState.value.allowStaffDeleteFiles) {
            showSnackbar("অ্যাডমিন নীতিমালা অনুযায়ী স্টাফ ফাইল মুছতে পারবেন না")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteOfficeFile(record)
            result.onSuccess {
                if (_uiState.value.previewFile?.id == record.id) closeFilePreview()
                showSnackbar("ফাইলটি মুছে ফেলা হয়েছে")
            }.onFailure {
                showSnackbar("ফাইল মুছতে সমস্যা হয়েছে")
            }
        }
    }

    // --- Notes ---

    fun startNewNote() {
        if (!_uiState.value.isAdmin && !appConfigState.value.allowStaffNotes) {
            showSnackbar("অ্যাডমিন সাময়িকভাবে নোট তৈরি বন্ধ রেখেছেন")
            return
        }
        _uiState.update {
            it.copy(isCreatingNote = true, editingNote = null, editingNoteTargetStaff = null)
        }
    }

    fun startAdminNoteForStaff(staff: StaffProfile) {
        _uiState.update {
            it.copy(isCreatingNote = true, editingNote = null, editingNoteTargetStaff = staff)
        }
    }

    fun openNote(note: OfficeNoteRecord) {
        _uiState.update {
            it.copy(editingNote = note, isCreatingNote = false, editingNoteTargetStaff = null)
        }
    }

    fun openAdminNote(note: OfficeNoteRecord, staff: StaffProfile) {
        _uiState.update {
            it.copy(editingNote = note, isCreatingNote = false, editingNoteTargetStaff = staff)
        }
    }

    fun closeNoteEditor() {
        _uiState.update {
            it.copy(editingNote = null, isCreatingNote = false, editingNoteTargetStaff = null)
        }
    }

    fun saveNote(noteId: String?, title: String, content: String, colorTag: Int, pinned: Boolean) {
        val targetStaff = _uiState.value.editingNoteTargetStaff
        val myProfile = (staffProfileState.value as? UiState.Success)?.data
        if (title.isBlank() && content.isBlank()) {
            closeNoteEditor()
            return
        }
        viewModelScope.launch {
            val result = if (targetStaff != null && _uiState.value.isAdmin) {
                repository.adminSaveNoteForStaff(noteId, targetStaff, title, content, colorTag, pinned)
            } else {
                val profile = myProfile ?: return@launch
                repository.saveOfficeNote(noteId, title, content, colorTag, pinned, profile)
            }
            result.onSuccess {
                closeNoteEditor()
                showSnackbar("অফিস নোট ক্লাউডে সংরক্ষিত হয়েছে")
            }.onFailure {
                showSnackbar("নোট সংরক্ষণ ব্যর্থ হয়েছে")
            }
        }
    }

    fun toggleNotePin(note: OfficeNoteRecord) {
        val profile = (staffProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.saveOfficeNote(
                noteId = note.id,
                title = note.title,
                content = note.content,
                colorTag = note.colorTag.toInt(),
                pinned = !note.pinned,
                profile = profile
            )
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val result = repository.deleteOfficeNote(noteId)
            result.onSuccess {
                closeNoteEditor()
                showSnackbar("নোটটি মুছে ফেলা হয়েছে")
            }.onFailure {
                showSnackbar("নোট মুছতে সমস্যা হয়েছে")
            }
        }
    }

    // --- Admin Full Control (App Copy, Policy Flags, Staff & Roles) ---

    fun saveAppConfig(updatedConfig: AppConfigRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "অ্যাপের পরিবর্তন লাইভ সেভ হচ্ছে...") }
            val result = repository.saveAppConfig(updatedConfig)
            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
            result.onSuccess {
                showSnackbar("অ্যাপের সকল পরিবর্তন লাইভ আপডেট হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "পরিবর্তন সেভ করা যায়নি")
            }
        }
    }

    fun resetAppConfig() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "ডিফল্ট কনফিগারেশনে ফেরানো হচ্ছে...") }
            val result = repository.resetAppConfig()
            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
            result.onSuccess {
                preferences.cacheUiCopyStrings(emptyMap())
                showSnackbar("অ্যাপের সব টেক্সট ও সেটিংস ডিফল্টে ফিরিয়ে আনা হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "রিসেট ব্যর্থ হয়েছে")
            }
        }
    }

    fun adminUpdateStaff(
        staffUid: String,
        displayName: String,
        phoneNumber: String,
        department: String,
        suspended: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "স্টাফ তথ্য আপডেট হচ্ছে...") }
            val result = repository.adminUpdateStaffProfile(staffUid, displayName, phoneNumber, department, suspended)
            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
            result.onSuccess {
                showSnackbar("স্টাফ প্রোফাইল আপডেট হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "স্টাফ আপডেট ব্যর্থ হয়েছে")
            }
        }
    }

    fun adminDeleteStaff(staffUid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "স্টাফ প্রোফাইল মুছে ফেলা হচ্ছে...") }
            val result = repository.adminDeleteStaffProfile(staffUid)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    busyMessage = "",
                    selectedAdminStaffUid = if (it.selectedAdminStaffUid == staffUid) null else it.selectedAdminStaffUid
                )
            }
            result.onSuccess {
                showSnackbar("স্টাফ প্রোফাইল মুছে ফেলা হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "স্টাফ মুছতে ব্যর্থ হয়েছে")
            }
        }
    }

    fun grantAdmin(staff: StaffProfile) {
        viewModelScope.launch {
            val result = repository.grantAdminRole(staff.userId, staff.email)
            result.onSuccess {
                showSnackbar("‘${staff.displayName}’ কে অ্যাডমিন অনুমতি দেওয়া হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "অ্যাডমিন যোগ করা যায়নি")
            }
        }
    }

    fun revokeAdmin(admin: AdminRecord) {
        viewModelScope.launch {
            val result = repository.revokeAdminRole(admin.id)
            result.onSuccess {
                showSnackbar("‘${admin.email}’ এর অ্যাডমিন অনুমতি বাতিল করা হয়েছে")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "অ্যাডমিন বাতিল করা যায়নি")
            }
        }
    }

    // --- Preferences ---

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch {
            preferences.setAutoLockMinutes(minutes)
            showSnackbar(if (minutes == 0) "অটো-লক বন্ধ করা হয়েছে" else "অটো-লক সময় $minutes মিনিট সেট হয়েছে")
        }
    }

    fun changeCalculatorPin(newPin: String) {
        viewModelScope.launch {
            val (hash, salt) = com.example.security.VaultCryptoManager.createPinHash(newPin)
            preferences.savePin(hash, salt, newPin.length)
            showSnackbar("ক্যালকুলেটর পিন সফলভাবে পরিবর্তন হয়েছে")
        }
    }

    fun resetCalculatorPin() {
        viewModelScope.launch {
            preferences.resetPin()
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBiometricEnabled(enabled)
            showSnackbar(if (enabled) "ফিঙ্গারপ্রিন্ট লক চালু হয়েছে" else "ফিঙ্গারপ্রিন্ট লক বন্ধ করা হয়েছে")
        }
    }

    fun setAutoLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoLockEnabled(enabled) }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        viewModelScope.launch { preferences.setBlockScreenshots(enabled) }
    }

    fun showSnackbar(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
