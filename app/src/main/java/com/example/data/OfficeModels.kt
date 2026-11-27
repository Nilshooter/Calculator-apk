package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OfficeFileCategory(val value: String) {
    PHOTO("PHOTO"),
    DOCUMENT("DOCUMENT"),
    OTHER("OTHER");

    companion object {
        fun fromRaw(raw: String?): OfficeFileCategory =
            entries.firstOrNull { it.value == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val email: String = "",
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val department: String = "",
    val consentAccepted: Boolean = false,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OfficeFileRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val category: String = OfficeFileCategory.OTHER.value,
    val sizeBytes: Long = 0L,
    val cloudSynced: Boolean = false,
    val inlineDataBase64: String? = null,
    val localStoredFileName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedCategory(): OfficeFileCategory = OfficeFileCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class OfficeNoteRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val title: String = "",
    val content: String = "",
    val colorTag: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecoveryLogRecord(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val staffUid: String = "",
    val staffPhone: String = "",
    val fileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
