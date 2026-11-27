package com.example.ui.office

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.OfficeFileCategory
import com.example.data.OfficeFileRecord
import com.example.data.StaffProfile
import com.example.data.UiState
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.VaultEmeraldContainer
import com.example.ui.theme.WarmAmberBright
import com.example.ui.theme.WarmAmberContainer
import com.example.ui.vault.formatFileSize
import com.example.ui.vault.formatVaultDate

@Composable
fun OfficeFilesTab(
    profile: StaffProfile,
    filesState: UiState<List<OfficeFileRecord>>,
    canUpload: Boolean,
    canDelete: Boolean,
    onUploadPhotos: () -> Unit,
    onUploadDocument: () -> Unit,
    onOpenPreview: (OfficeFileRecord) -> Unit,
    onExportFile: (OfficeFileRecord) -> Unit,
    onDeleteFile: (OfficeFileRecord) -> Unit
) {
    val copy = LocalAppCopy.current
    var pendingDelete by remember { mutableStateOf<OfficeFileRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Transparent Sync & Folder Identity Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = VaultEmeraldContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderShared,
                    contentDescription = null,
                    tint = VaultEmeraldBright,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${copy.text(AppCopyKeys.FOLDER_BANNER_PREFIX)}: ${profile.phoneNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${profile.department} • ${copy.text(AppCopyKeys.FOLDER_BANNER_STATUS)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultEmeraldBright
                    )
                }
            }
        }

        // Quick Upload Bar (controlled by Admin policy)
        if (canUpload) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onUploadPhotos,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultEmerald,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_photo_button")
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(copy.text(AppCopyKeys.UPLOAD_PHOTO_BTN), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onUploadDocument,
                    border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_doc_button")
                ) {
                    Icon(
                        Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = VaultEmeraldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        copy.text(AppCopyKeys.UPLOAD_DOC_BTN),
                        color = VaultEmeraldBright,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        when (filesState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VaultEmeraldBright)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = filesState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val files = filesState.data
                if (files.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_vault_shield_1795797681933),
                            contentDescription = null,
                            modifier = Modifier.size(150.dp).clip(RoundedCornerShape(22.dp))
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = copy.text(AppCopyKeys.EMPTY_FILES_TITLE),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = copy.text(AppCopyKeys.EMPTY_FILES_DESC),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(files, key = { it.id }) { file ->
                            OfficeFileItemCard(
                                record = file,
                                onClick = { onOpenPreview(file) },
                                onExport = { onExportFile(file) },
                                onDelete = if (canDelete) ({ pendingDelete = file }) else null
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = ObsidianSurface,
            title = { Text("ফাইলটি মুছে ফেলবেন?") },
            text = { Text("‘${record.fileName}’ অফিস ক্লাউড ব্যাকআপ থেকে মুছে ফেলা হবে।") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFile(record)
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun OfficeFileItemCard(
    record: OfficeFileRecord,
    onClick: () -> Unit,
    onExport: () -> Unit,
    onDelete: (() -> Unit)? = null,
    exportLabel: String? = null
) {
    val copy = LocalAppCopy.current
    val icon = when (record.parsedCategory()) {
        OfficeFileCategory.PHOTO -> Icons.Outlined.Image
        OfficeFileCategory.DOCUMENT -> if (record.mimeType.contains("pdf")) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description
        OfficeFileCategory.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }
    val dateMs = (record.createdAt ?: record.updatedAt)?.toDate()?.time ?: 0L

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("office_file_${record.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (record.cloudSynced) VaultEmeraldContainer else WarmAmberContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (record.cloudSynced) VaultEmeraldBright else WarmAmberBright,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (record.cloudSynced) Icons.Filled.CloudDone else Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = if (record.cloudSynced) VaultEmeraldBright else WarmAmberBright,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (record.cloudSynced) {
                            "${copy.text(AppCopyKeys.CLOUD_SYNCED_BADGE)} • ${formatFileSize(record.sizeBytes)}"
                        } else {
                            "${copy.text(AppCopyKeys.LOCAL_ENCRYPTED_BADGE)} • ${formatFileSize(record.sizeBytes)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (record.cloudSynced) VaultEmeraldBright else WarmAmberBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (dateMs > 0L) {
                    Text(
                        text = formatVaultDate(dateMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onExport,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = exportLabel ?: stringResource(R.string.export),
                    tint = VaultEmeraldBright
                )
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun OfficeFilePreviewDialog(
    record: OfficeFileRecord,
    bitmap: Bitmap?,
    isLoading: Boolean,
    isAdminRecovery: Boolean,
    onDismiss: () -> Unit,
    onExport: (OfficeFileRecord) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = ObsidianBg) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurface)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন")
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(
                            text = record.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${record.ownerName} (${record.ownerPhone}) • ${formatFileSize(record.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultEmeraldBright
                        )
                    }
                    Button(
                        onClick = { onExport(record) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultEmerald,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isAdminRecovery) "রিকভার" else "এক্সপোর্ট")
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> CircularProgressIndicator(color = VaultEmeraldBright)
                        bitmap != null -> {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = record.fileName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = VaultEmeraldBright,
                                    modifier = Modifier.size(64.dp)
                                )
                                Text(
                                    text = if (record.cloudSynced) {
                                        "এই ডকুমেন্টটি ক্লাউডে সুরক্ষিতভাবে সংরক্ষিত আছে। সংরক্ষণ বা রিকভার করতে উপরের বাটনে ট্যাপ করুন।"
                                    } else {
                                        "বড় ফাইল হওয়ায় এটি মূল ডিভাইসে AES-256 এনক্রিপ্টেড অবস্থায় আছে এবং ক্লাউডে এর মেটাডেটা সিঙ্কড রয়েছে।"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
