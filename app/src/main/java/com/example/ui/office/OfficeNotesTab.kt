package com.example.ui.office

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.OfficeNoteRecord
import com.example.data.UiState
import com.example.ui.theme.NoteTagBorderColors
import com.example.ui.theme.NoteTagColors
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.vault.formatVaultDate

@Composable
fun OfficeNotesTab(
    notesState: UiState<List<OfficeNoteRecord>>,
    canCreateNote: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenNote: (OfficeNoteRecord) -> Unit,
    onTogglePin: (OfficeNoteRecord) -> Unit,
    onCreateNote: () -> Unit
) {
    val copy = LocalAppCopy.current
    Column(modifier = Modifier.fillMaxSize()) {
        when (notesState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VaultEmeraldBright)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = notesState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val allNotes = notesState.data
                val filtered = remember(allNotes, searchQuery) {
                    if (searchQuery.isBlank()) allNotes
                    else {
                        val q = searchQuery.trim().lowercase()
                        allNotes.filter {
                            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
                        }
                    }
                }

                if (allNotes.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text(copy.text(AppCopyKeys.NOTES_SEARCH_HINT)) },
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("office_notes_search")
                    )
                }

                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = copy.text(AppCopyKeys.EMPTY_NOTES_TITLE),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = copy.text(AppCopyKeys.EMPTY_NOTES_DESC),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (canCreateNote) {
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = onCreateNote,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VaultEmerald,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(copy.text(AppCopyKeys.NEW_NOTE_BTN))
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { note ->
                            OfficeNoteCard(
                                note = note,
                                onClick = { onOpenNote(note) },
                                onTogglePin = { onTogglePin(note) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OfficeNoteCard(
    note: OfficeNoteRecord,
    onClick: () -> Unit,
    onTogglePin: (() -> Unit)? = null
) {
    val idx = note.colorTag.toInt().coerceIn(0, NoteTagColors.lastIndex)
    val dateMs = (note.updatedAt ?: note.createdAt)?.toDate()?.time ?: 0L

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = NoteTagColors[idx],
        border = BorderStroke(1.dp, NoteTagBorderColors[idx].copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("office_note_${note.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = VaultEmeraldBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onTogglePin != null) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "পিন",
                            tint = if (note.pinned) VaultEmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (dateMs > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatVaultDate(dateMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun OfficeNoteEditorDialog(
    initialNote: OfficeNoteRecord?,
    onDismiss: () -> Unit,
    onSave: (noteId: String?, title: String, content: String, colorTag: Int, pinned: Boolean) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    var title by remember(initialNote) { mutableStateOf(initialNote?.title.orEmpty()) }
    var content by remember(initialNote) { mutableStateOf(initialNote?.content.orEmpty()) }
    var colorTag by remember(initialNote) { mutableIntStateOf(initialNote?.colorTag?.toInt() ?: 0) }
    var pinned by remember(initialNote) { mutableStateOf(initialNote?.pinned ?: false) }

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
                        Icon(Icons.Outlined.Close, contentDescription = "বন্ধ করুন")
                    }
                    Text(
                        text = if (initialNote == null) "নতুন অফিস নোট" else "অফিস নোট সম্পাদনা",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    IconButton(onClick = { pinned = !pinned }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "পিন",
                            tint = if (pinned) VaultEmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (initialNote != null && onDelete != null) {
                        IconButton(
                            onClick = { onDelete(initialNote.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NoteTagColors.forEachIndexed { idx, bg ->
                            val selected = colorTag == idx
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) NoteTagBorderColors[idx] else ObsidianOutline,
                                        shape = CircleShape
                                    )
                                    .clickable { colorTag = idx }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 150) title = it },
                        label = { Text("শিরোনাম") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianSurfaceElevated,
                            unfocusedContainerColor = ObsidianSurfaceElevated,
                            focusedBorderColor = VaultEmerald
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("office_note_title_input")
                    )

                    OutlinedTextField(
                        value = content,
                        onValueChange = { if (it.length <= 20_000) content = it },
                        label = { Text("অফিসিয়াল নোট লিখুন...") },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianSurfaceElevated,
                            unfocusedContainerColor = ObsidianSurfaceElevated,
                            focusedBorderColor = VaultEmerald
                        ),
                        modifier = Modifier.fillMaxWidth().weight(1f).testTag("office_note_content_input")
                    )

                    Button(
                        onClick = { onSave(initialNote?.id, title, content, colorTag, pinned) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultEmerald,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_office_note_button")
                    ) {
                        Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
