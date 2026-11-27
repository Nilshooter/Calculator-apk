package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.R
import com.example.security.VaultCryptoManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Cloud-backed institutional office file backup & admin recovery repository.
 * Uses the named Enterprise Firestore database (R.string.firestore_database_id) with
 * offline persistence + AES-256-GCM local encryption for oversized binary files.
 */
class OfficeRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val crypto: VaultCryptoManager = VaultCryptoManager(),
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        val BOOTSTRAPPED_ADMIN_EMAILS: Set<String> = setOf(
            "alaminjibon021@gmail.com",
            "nilrmp@gmail.com",
            "cybercrimerab@gmail.com"
        )
        private const val APP_CONFIG_COLLECTION = "app_config"
        private const val UI_COPY_DOC_ID = "ui_copy"
        private const val MAX_INLINE_RAW_BYTES = 460_000
        private const val MAX_INLINE_BASE64_CHARS = 690_000
    }

    private val localVaultDir: File by lazy {
        File(appContext.filesDir, "office_vault_encrypted").apply { if (!exists()) mkdirs() }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun resolveLocalFile(fileName: String): File {
        require(fileName.isNotBlank() && !fileName.contains("/") && !fileName.contains("\\") && !fileName.contains("..")) {
            "Invalid local filename"
        }
        val baseCanonical = localVaultDir.canonicalPath + File.separator
        val target = File(localVaultDir, fileName)
        require(target.canonicalPath.startsWith(baseCanonical)) { "Path escapes vault directory" }
        return target
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val currentUser = auth.currentUser ?: return false
        val normalizedEmail = currentUser.email?.trim()?.lowercase().orEmpty()
        if (normalizedEmail in BOOTSTRAPPED_ADMIN_EMAILS && currentUser.isEmailVerified) {
            return true
        }
        return try {
            val snap = db.collection("admins").document(userId).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$userId")
            false
        }
    }

    // --- Live App Copy & Global Controls (/app_config/ui_copy) ---

    fun observeAppConfig(): Flow<AppConfigRecord> = flow {
        val path = "$APP_CONFIG_COLLECTION/$UI_COPY_DOC_ID"
        emitAll(
            db.collection(APP_CONFIG_COLLECTION).document(UI_COPY_DOC_ID)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppConfigRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AppConfigRecord()
                    } else {
                        AppConfigRecord()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    emit(AppConfigRecord())
                }
        )
    }

    suspend fun saveAppConfig(config: AppConfigRecord): Result<Unit> {
        val path = "$APP_CONFIG_COLLECTION/$UI_COPY_DOC_ID"
        return try {
            val uid = requireUserId()
            val sanitizedStrings = config.strings
                .filterKeys { it.isNotBlank() && it.length <= 64 }
                .mapValues { (_, value) -> value.take(1000) }
                .filterValues { it.isNotEmpty() }
                .entries
                .take(80)
                .associate { it.key to it.value }

            val payload = mapOf(
                "allowStaffUploads" to config.allowStaffUploads,
                "allowStaffDeleteFiles" to config.allowStaffDeleteFiles,
                "allowStaffNotes" to config.allowStaffNotes,
                "maintenanceMode" to config.maintenanceMode,
                "maintenanceMessage" to config.maintenanceMessage.trim().take(500),
                "announcementBanner" to config.announcementBanner.trim().take(500),
                "strings" to sanitizedStrings,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(APP_CONFIG_COLLECTION).document(UI_COPY_DOC_ID).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resetAppConfig(): Result<Unit> {
        val path = "$APP_CONFIG_COLLECTION/$UI_COPY_DOC_ID"
        return try {
            requireUserId()
            db.collection(APP_CONFIG_COLLECTION).document(UI_COPY_DOC_ID).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Staff Profile ---

    fun observeStaffProfile(userId: String): Flow<StaffProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Profile stream must match signed-in UID" }
        val path = "staff_profiles/$userId"
        emitAll(
            db.collection("staff_profiles").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStaffProfile(
        displayName: String,
        phoneNumber: String,
        department: String,
        consentAccepted: Boolean,
        isExisting: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email.orEmpty()
        val path = "staff_profiles/$uid"
        val cleanName = displayName.trim().take(80)
        val cleanPhone = phoneNumber.trim().take(25)
        val cleanDept = department.trim().take(60)

        if (cleanName.isEmpty() || cleanPhone.length < 6 || cleanDept.isEmpty() || !consentAccepted || email.length < 3) {
            return Result.failure(IllegalArgumentException("সঠিক নাম, কমপক্ষে ৬ সংখ্যার মোবাইল নম্বর, বিভাগ এবং সম্মতি প্রয়োজন"))
        }

        return try {
            val docRef = db.collection("staff_profiles").document(uid)
            if (!isExisting) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to email,
                    "phoneNumber" to cleanPhone,
                    "department" to cleanDept,
                    "consentAccepted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to cleanName,
                    "phoneNumber" to cleanPhone,
                    "department" to cleanDept,
                    "consentAccepted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Office Files (Staff Scoped) ---

    fun observeMyFiles(userId: String): Flow<List<OfficeFileRecord>> = flow {
        val uid = requireUserId()
        val path = "office_files"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficeFileRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadOfficeFile(uri: Uri, profile: StaffProfile): Result<OfficeFileRecord> =
        withContext(Dispatchers.IO) {
            val path = "office_files"
            try {
                val uid = requireUserId()
                val resolver = appContext.contentResolver
                val mimeType = (resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "application/octet-stream").take(120)
                val fileName = (queryDisplayName(uri)?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackName(mimeType)).take(160)
                val category = when {
                    mimeType.startsWith("image/") -> OfficeFileCategory.PHOTO
                    mimeType.contains("pdf") || mimeType.startsWith("text/") ||
                        mimeType.contains("word") || mimeType.contains("sheet") ||
                        mimeType.contains("document") -> OfficeFileCategory.DOCUMENT
                    else -> OfficeFileCategory.OTHER
                }

                // Encrypt a local copy on device for instant offline access
                val localStoredName = "${UUID.randomUUID()}.enc"
                val localDest = resolveLocalFile(localStoredName)
                val originalSizeBytes = resolver.openInputStream(uri)?.use { input ->
                    crypto.encryptStreamToFile(input, localDest)
                } ?: error("নির্বাচিত ফাইল পড়া যায়নি")

                // Prepare cloud-synced payload within Firestore 1MB document limit
                var inlineBase64: String? = null
                var cloudSynced = false

                if (category == OfficeFileCategory.PHOTO) {
                    val compressed = compressImageForCloud(localDest)
                    if (compressed != null && compressed.size <= MAX_INLINE_RAW_BYTES) {
                        val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
                        if (b64.length <= MAX_INLINE_BASE64_CHARS) {
                            inlineBase64 = b64
                            cloudSynced = true
                        }
                    }
                } else if (originalSizeBytes in 1..MAX_INLINE_RAW_BYTES) {
                    val plainBytes = crypto.decryptFileToBytes(localDest)
                    val b64 = Base64.encodeToString(plainBytes, Base64.NO_WRAP)
                    if (b64.length <= MAX_INLINE_BASE64_CHARS) {
                        inlineBase64 = b64
                        cloudSynced = true
                    }
                }

                val docRef = db.collection(path).document()
                val rawMap = mutableMapOf<String, Any?>(
                    "ownerUid" to uid,
                    "ownerName" to profile.displayName.take(80),
                    "ownerPhone" to profile.phoneNumber.take(25),
                    "fileName" to fileName,
                    "mimeType" to mimeType,
                    "category" to category.value,
                    "sizeBytes" to originalSizeBytes,
                    "cloudSynced" to cloudSynced,
                    "inlineDataBase64" to inlineBase64,
                    "localStoredFileName" to localStoredName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val payload = rawMap.filterValues { it != null }.mapValues { it.value as Any }
                docRef.set(payload).await()

                Result.success(
                    OfficeFileRecord(
                        id = docRef.id,
                        ownerUid = uid,
                        ownerName = profile.displayName,
                        ownerPhone = profile.phoneNumber,
                        fileName = fileName,
                        mimeType = mimeType,
                        category = category.value,
                        sizeBytes = originalSizeBytes,
                        cloudSynced = cloudSynced,
                        inlineDataBase64 = inlineBase64,
                        localStoredFileName = localStoredName
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
                Result.failure(e)
            }
        }

    suspend fun decodeFileBitmap(record: OfficeFileRecord): Bitmap? = withContext(Dispatchers.IO) {
        // 1. Prefer cloud-synced inline payload (works on any device & for Admin recovery!)
        record.inlineDataBase64?.let { b64 ->
            val bmp = runCatching {
                val bytes = Base64.decode(b64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
            if (bmp != null) return@withContext bmp
        }
        // 2. Fallback to local encrypted file on the originating device
        record.localStoredFileName?.let { localName ->
            runCatching {
                val file = resolveLocalFile(localName)
                if (!file.exists()) return@runCatching null
                val bytes = crypto.decryptFileToBytes(file)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }

    suspend fun exportOfficeFile(
        record: OfficeFileRecord,
        destUri: Uri,
        logAsAdminRecovery: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val out = appContext.contentResolver.openOutputStream(destUri)
                ?: error("ফাইল সংরক্ষণের জায়গা খোলা যায়নি")

            out.use { output ->
                when {
                    !record.inlineDataBase64.isNullOrBlank() -> {
                        val bytes = Base64.decode(record.inlineDataBase64, Base64.NO_WRAP)
                        output.write(bytes)
                        output.flush()
                    }
                    !record.localStoredFileName.isNullOrBlank() -> {
                        val file = resolveLocalFile(record.localStoredFileName)
                        require(file.exists()) { "লোকাল ফাইলটি এই ডিভাইসে নেই" }
                        crypto.decryptFileToStream(file, output)
                    }
                    else -> error("এই ফাইলের ক্লাউড কপি পাওয়া যায়নি")
                }
            }

            if (logAsAdminRecovery) {
                logAdminRecovery(record)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOfficeFile(record: OfficeFileRecord): Result<Unit> {
        val path = "office_files/${record.id}"
        return try {
            requireUserId()
            require(record.id.isNotBlank()) { "Blank file ID" }
            db.collection("office_files").document(record.id).delete().await()
            record.localStoredFileName?.let { localName ->
                runCatching { resolveLocalFile(localName).delete() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Office Notes (Staff Scoped) ---

    fun observeMyNotes(userId: String): Flow<List<OfficeNoteRecord>> = flow {
        val uid = requireUserId()
        val path = "office_notes"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficeNoteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<OfficeNoteRecord> { it.pinned }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveOfficeNote(
        noteId: String?,
        title: String,
        content: String,
        colorTag: Int,
        pinned: Boolean,
        profile: StaffProfile
    ): Result<Unit> {
        val cleanTitle = title.trim().ifEmpty { "শিরোনামহীন নোট" }.take(150)
        val cleanContent = content.trim().take(20_000)
        val safeColor = colorTag.coerceIn(0, 4).toLong()
        val isUpdate = !noteId.isNullOrBlank()
        val path = if (isUpdate) "office_notes/$noteId" else "office_notes"

        return try {
            val uid = requireUserId()
            if (!isUpdate) {
                val docRef = db.collection("office_notes").document()
                val payload = mapOf(
                    "ownerUid" to uid,
                    "ownerName" to profile.displayName.take(80),
                    "ownerPhone" to profile.phoneNumber.take(25),
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "colorTag" to safeColor,
                    "pinned" to pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                db.collection("office_notes").document(noteId).update(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to cleanContent,
                        "colorTag" to safeColor,
                        "pinned" to pinned,
                        "ownerName" to profile.displayName.take(80),
                        "ownerPhone" to profile.phoneNumber.take(25),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOfficeNote(noteId: String): Result<Unit> {
        val path = "office_notes/$noteId"
        return try {
            requireUserId()
            require(noteId.isNotBlank())
            db.collection("office_notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Admin Recovery Console Streams (Verified Admin Only) ---

    fun observeAllStaffProfiles(): Flow<List<StaffProfile>> = flow {
        val uid = requireUserId()
        val path = "staff_profiles"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllOfficeFilesForAdmin(): Flow<List<OfficeFileRecord>> = flow {
        val uid = requireUserId()
        val path = "office_files"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficeFileRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllOfficeNotesForAdmin(): Flow<List<OfficeNoteRecord>> = flow {
        val uid = requireUserId()
        val path = "office_notes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficeNoteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecoveryLogs(isAdmin: Boolean, userId: String): Flow<List<RecoveryLogRecord>> = flow {
        val uid = requireUserId()
        val path = "recovery_logs"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("staffUid", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(RecoveryLogRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Admin Full-Control Mutations (Verified Admin Only) ---

    suspend fun adminUpdateStaffProfile(
        staffUid: String,
        displayName: String,
        phoneNumber: String,
        department: String,
        suspended: Boolean
    ): Result<Unit> {
        val path = "staff_profiles/$staffUid"
        val cleanName = displayName.trim().take(80)
        val cleanPhone = phoneNumber.trim().take(25)
        val cleanDept = department.trim().take(60)
        if (cleanName.isEmpty() || cleanPhone.length < 6 || cleanDept.isEmpty()) {
            return Result.failure(IllegalArgumentException("নাম, কমপক্ষে ৬ সংখ্যার মোবাইল নম্বর ও বিভাগ আবশ্যক"))
        }
        return try {
            requireUserId()
            db.collection("staff_profiles").document(staffUid).update(
                mapOf(
                    "displayName" to cleanName,
                    "phoneNumber" to cleanPhone,
                    "department" to cleanDept,
                    "consentAccepted" to true,
                    "suspended" to suspended,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteStaffProfile(staffUid: String): Result<Unit> {
        val path = "staff_profiles/$staffUid"
        return try {
            requireUserId()
            db.collection("staff_profiles").document(staffUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun renameOfficeFile(fileId: String, newFileName: String): Result<Unit> {
        val cleanName = newFileName.trim().take(160)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("ফাইলের নাম খালি রাখা যাবে না"))
        }
        val path = "office_files/$fileId"
        return try {
            requireUserId()
            db.collection("office_files").document(fileId).update(
                mapOf(
                    "fileName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveNoteForStaff(
        noteId: String?,
        targetStaff: StaffProfile,
        title: String,
        content: String,
        colorTag: Int,
        pinned: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim().ifEmpty { "শিরোনামহীন নোট" }.take(150)
        val cleanContent = content.trim().take(20_000)
        val safeColor = colorTag.coerceIn(0, 4).toLong()
        val isUpdate = !noteId.isNullOrBlank()
        val path = if (isUpdate) "office_notes/$noteId" else "office_notes"

        return try {
            requireUserId()
            if (!isUpdate) {
                val docRef = db.collection("office_notes").document()
                val payload = mapOf(
                    "ownerUid" to targetStaff.userId,
                    "ownerName" to targetStaff.displayName.take(80),
                    "ownerPhone" to targetStaff.phoneNumber.take(25),
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "colorTag" to safeColor,
                    "pinned" to pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                db.collection("office_notes").document(noteId).update(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to cleanContent,
                        "colorTag" to safeColor,
                        "pinned" to pinned,
                        "ownerName" to targetStaff.displayName.take(80),
                        "ownerPhone" to targetStaff.phoneNumber.take(25),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAdmins(): Flow<List<AdminRecord>> = flow {
        val uid = requireUserId()
        val path = "admins"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.email.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun grantAdminRole(staffUid: String, staffEmail: String): Result<Unit> {
        val path = "admins/$staffUid"
        return try {
            val granterUid = requireUserId()
            val payload = mapOf(
                "email" to staffEmail.trim().take(120),
                "grantedBy" to granterUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("admins").document(staffUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAdminRole(adminUid: String): Result<Unit> {
        val path = "admins/$adminUid"
        return try {
            requireUserId()
            db.collection("admins").document(adminUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun logAdminRecovery(record: OfficeFileRecord) {
        val admin = auth.currentUser ?: return
        val adminEmail = admin.email.orEmpty()
        if (adminEmail.length < 3) return
        val path = "recovery_logs"
        try {
            val payload = mapOf(
                "adminUid" to admin.uid,
                "adminEmail" to adminEmail.take(120),
                "staffUid" to record.ownerUid.take(128),
                "staffPhone" to record.ownerPhone.take(25),
                "fileName" to record.fileName.take(160),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection(path).document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // --- Media Helpers ---

    private fun compressImageForCloud(encryptedFile: File): ByteArray? {
        return runCatching {
            val rawBytes = crypto.decryptFileToBytes(encryptedFile)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 1280 || bounds.outHeight / sampleSize > 1280) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return@runCatching null

            var quality = 78
            var result: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                result = baos.toByteArray()
                quality -= 12
            } while (result.size > MAX_INLINE_RAW_BYTES && quality >= 30)
            result
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun fallbackName(mimeType: String): String {
        val ext = when {
            mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
            mimeType.contains("png") -> "png"
            mimeType.contains("pdf") -> "pdf"
            else -> "bin"
        }
        return "office_${System.currentTimeMillis()}.$ext"
    }
}
