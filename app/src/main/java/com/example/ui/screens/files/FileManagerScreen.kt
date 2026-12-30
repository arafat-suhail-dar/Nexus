package com.example.ui.screens.files

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.example.core.SecurityCrypto
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSearchBar
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

private enum class FileSort(val label: String) { NAME("Name"), SIZE("Size"), DATE("Date") }
private enum class FileTypeFilter(val label: String) { ALL("All"), PDF("PDF"), TEXT("Text"), ZIP("ZIP"), IMAGE("Images"), OTHER("Other") }

private data class FileEntry(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val docFile: DocumentFile
) {
    val category: FileTypeFilter
        get() = when {
            isDirectory -> FileTypeFilter.OTHER
            mimeType == "application/pdf" || name.endsWith(".pdf", true) -> FileTypeFilter.PDF
            mimeType.startsWith("image/") -> FileTypeFilter.IMAGE
            mimeType.contains("zip") || name.endsWith(".zip", true) -> FileTypeFilter.ZIP
            mimeType.startsWith("text/") || name.endsWith(".txt", true) || name.endsWith(".md", true) ||
                name.endsWith(".json", true) || name.endsWith(".kt", true) || name.endsWith(".xml", true) -> FileTypeFilter.TEXT
            else -> FileTypeFilter.OTHER
        }
}

private data class ZipItem(val name: String, val sizeBytes: Long)

@Composable
fun FileManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rootTreeUri by remember { mutableStateOf<Uri?>(null) }
    var currentEntries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    val recentFiles = remember { mutableStateListOf<FileEntry>() }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(FileSort.NAME) }
    var typeFilter by remember { mutableStateOf(FileTypeFilter.ALL) }

    var showStorageAnalyzer by remember { mutableStateOf(false) }
    var duplicateGroups by remember { mutableStateOf<List<List<FileEntry>>?>(null) }
    var viewingText by remember { mutableStateOf<Pair<String, String>?>(null) }
    var viewingZip by remember { mutableStateOf<Pair<String, List<ZipItem>>?>(null) }
    var viewingPdf by remember { mutableStateOf<Pair<String, Uri>?>(null) }
    var renamingEntry by remember { mutableStateOf<FileEntry?>(null) }

    fun loadTree(uri: Uri) {
        scope.launch {
            loading = true
            errorMsg = null
            runCatching {
                withContext(Dispatchers.IO) {
                    val doc = DocumentFile.fromTreeUri(context, uri)
                        ?: throw IllegalStateException("Cannot access selected folder.")
                    doc.listFiles().map { f ->
                        FileEntry(
                            uri = f.uri,
                            name = f.name.orEmpty().ifBlank { "Unnamed" },
                            mimeType = f.type.orEmpty(),
                            sizeBytes = f.length(),
                            lastModified = f.lastModified(),
                            isDirectory = f.isDirectory,
                            docFile = f
                        )
                    }
                }
            }.onSuccess { currentEntries = it }
                .onFailure { errorMsg = it.localizedMessage ?: "Failed to read folder." }
            loading = false
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            rootTreeUri = uri
            duplicateGroups = null
            loadTree(uri)
        }
    }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val f = DocumentFile.fromSingleUri(context, uri)
            if (f != null) {
                val entry = FileEntry(
                    uri = uri,
                    name = f.name.orEmpty().ifBlank { "File" },
                    mimeType = f.type.orEmpty(),
                    sizeBytes = f.length(),
                    lastModified = f.lastModified(),
                    isDirectory = false,
                    docFile = f
                )
                recentFiles.removeAll { it.uri == uri }
                recentFiles.add(0, entry)
                openEntry(context, entry, scope, { viewingText = it }, { viewingZip = it }, { viewingPdf = it }) { errorMsg = it }
            }
        }
    }

    val filtered = remember(currentEntries, search, sort, typeFilter) {
        val base = currentEntries.filter { entry ->
            val matchSearch = search.isBlank() || entry.name.contains(search, ignoreCase = true)
            val matchType = typeFilter == FileTypeFilter.ALL || entry.category == typeFilter
            matchSearch && matchType
        }
        when (sort) {
            FileSort.NAME -> base.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            FileSort.SIZE -> base.sortedByDescending { it.sizeBytes }
            FileSort.DATE -> base.sortedByDescending { it.lastModified }
        }
    }

    val statFs = remember {
        runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    }
    val totalInternal = statFs?.totalBytes ?: 0L
    val freeInternal = statFs?.availableBytes ?: 0L
    val usedInternal = (totalInternal - freeInternal).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NexusSubTopBar(
            title = "File Manager",
            subtitle = "Scoped storage · Zero broad permissions",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showStorageAnalyzer = !showStorageAnalyzer }) {
                    Icon(Icons.Outlined.Storage, contentDescription = "Storage analyzer")
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Action buttons
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { folderLauncher.launch(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Folder")
                    }
                    OutlinedButton(
                        onClick = { singleFileLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open File")
                    }
                }
            }

            if (showStorageAnalyzer || rootTreeUri == null) {
                item {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Internal Storage Overview", style = MaterialTheme.typography.titleMedium)
                            val pct = if (totalInternal > 0) (usedInternal.toFloat() / totalInternal).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                "${Formatter.formatFileSize(context, usedInternal)} used of ${Formatter.formatFileSize(context, totalInternal)} · ${Formatter.formatFileSize(context, freeInternal)} free",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (currentEntries.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Folder Breakdown", style = MaterialTheme.typography.labelLarge)
                                val byCat = currentEntries.filter { !it.isDirectory }.groupBy { it.category }
                                byCat.forEach { (cat, list) ->
                                    val bytes = list.sumOf { it.sizeBytes }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${cat.label} (${list.size})", style = MaterialTheme.typography.bodySmall)
                                        Text(Formatter.formatFileSize(context, bytes), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    NexusCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            if (currentEntries.isNotEmpty()) {
                item {
                    NexusSearchBar(query = search, onQueryChange = { search = it }, placeholder = "Search files...")
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FileTypeFilter.entries) { f ->
                            NexusFilterPill(f.label, typeFilter == f, { typeFilter = f })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FileSort.entries.forEach { s ->
                            NexusFilterPill(s.label, sort == s, { sort = s })
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                loading = true
                                duplicateGroups = findDuplicates(context, currentEntries)
                                loading = false
                            }
                        }) { Text("Duplicates") }
                    }
                }
            }

            if (duplicateGroups != null) {
                item {
                    val groups = duplicateGroups.orEmpty()
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Duplicate Check (SHA-256)", style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { duplicateGroups = null }) { Text("Close") }
                            }
                            if (groups.isEmpty()) {
                                Text("No duplicate files detected in this folder.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                groups.forEachIndexed { idx, group ->
                                    Text("Group ${idx + 1}: ${group.joinToString { it.name }}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            if (loading) {
                item {
                    Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (rootTreeUri == null) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.Folder,
                        title = "Browse securely with Scoped Storage",
                        message = "Tap \"Pick Folder\" to browse, sort, inspect PDFs/ZIPs/text files, find duplicates, rename, or share files — or \"Open File\" for any single document."
                    )
                }
            } else if (filtered.isEmpty()) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.Folder,
                        title = "No matching files",
                        message = "Adjust your search query or file type filter."
                    )
                }
            } else {
                items(filtered, key = { it.uri.toString() }) { entry ->
                    NexusCard(
                        onClick = {
                            if (entry.isDirectory) {
                                rootTreeUri = entry.uri
                                loadTree(entry.uri)
                            } else {
                                recentFiles.removeAll { it.uri == entry.uri }
                                recentFiles.add(0, entry)
                                openEntry(context, entry, scope, { viewingText = it }, { viewingZip = it }, { viewingPdf = it }) { errorMsg = it }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    entry.isDirectory -> Icons.Outlined.Folder
                                    entry.category == FileTypeFilter.PDF -> Icons.Outlined.PictureAsPdf
                                    entry.category == FileTypeFilter.ZIP -> Icons.Outlined.FolderZip
                                    entry.category == FileTypeFilter.IMAGE -> Icons.Outlined.Image
                                    else -> Icons.Outlined.Description
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (entry.isDirectory) "Folder" else Formatter.formatFileSize(context, entry.sizeBytes),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!entry.isDirectory) {
                                IconButton(onClick = { renamingEntry = entry }) {
                                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = entry.mimeType.ifBlank { "*/*" }
                                        putExtra(Intent.EXTRA_STREAM, entry.uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share ${entry.name}"))
                                }) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (recentFiles.isNotEmpty()) {
                item { Text("Recent Files", style = MaterialTheme.typography.titleMedium) }
                items(recentFiles.take(5), key = { "recent_${it.uri}" }) { rf ->
                    NexusCard(
                        onClick = { openEntry(context, rf, scope, { viewingText = it }, { viewingZip = it }, { viewingPdf = it }) { errorMsg = it } },
                        elevation = 0.5.dp
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            NexusStatusBadge(rf.category.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(rf.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    renamingEntry?.let { entry ->
        var newName by remember(entry.uri) { mutableStateOf(entry.name) }
        AlertDialog(
            onDismissRequest = { renamingEntry = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(newName, { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = {
                    val ok = runCatching { entry.docFile.renameTo(newName.trim()) }.getOrDefault(false)
                    if (!ok) errorMsg = "Rename not supported by this storage provider."
                    else rootTreeUri?.let { loadTree(it) }
                    renamingEntry = null
                }, enabled = newName.isNotBlank()) { Text("Rename") }
            },
            dismissButton = { TextButton({ renamingEntry = null }) { Text("Cancel") } }
        )
    }

    viewingText?.let { (name, text) ->
        AlertDialog(
            onDismissRequest = { viewingText = null },
            title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.height(320.dp).horizontalScroll(rememberScrollState())) {
                    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                }
            },
            confirmButton = { TextButton({ viewingText = null }) { Text("Close") } }
        )
    }

    viewingZip?.let { (name, entries) ->
        AlertDialog(
            onDismissRequest = { viewingZip = null },
            title = { Text("ZIP: $name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                LazyColumn(Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (entries.isEmpty()) {
                        item { Text("Archive is empty or could not be read.") }
                    } else {
                        items(entries) { zi ->
                            Text(
                                "${zi.name} (${Formatter.formatFileSize(context, zi.sizeBytes.coerceAtLeast(0))})",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton({ viewingZip = null }) { Text("Close") } }
        )
    }

    viewingPdf?.let { (name, uri) ->
        PdfPreviewDialog(name = name, uri = uri, onDismiss = { viewingPdf = null })
    }
}

private fun openEntry(
    context: Context,
    entry: FileEntry,
    scope: kotlinx.coroutines.CoroutineScope,
    onText: (Pair<String, String>) -> Unit,
    onZip: (Pair<String, List<ZipItem>>) -> Unit,
    onPdf: (Pair<String, Uri>) -> Unit,
    onError: (String) -> Unit
) {
    when (entry.category) {
        FileTypeFilter.PDF -> onPdf(entry.name to entry.uri)
        FileTypeFilter.ZIP -> scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val items = mutableListOf<ZipItem>()
                    context.contentResolver.openInputStream(entry.uri)?.use { raw ->
                        ZipInputStream(raw).use { zis ->
                            var ze = zis.nextEntry
                            while (ze != null && items.size < 200) {
                                items.add(ZipItem(ze.name, ze.size))
                                zis.closeEntry()
                                ze = zis.nextEntry
                            }
                        }
                    }
                    items
                }
            }.onSuccess { onZip(entry.name to it) }
                .onFailure { onError("Could not inspect ZIP archive.") }
        }
        FileTypeFilter.TEXT -> scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val maxBytes = 64 * 1024
                    context.contentResolver.openInputStream(entry.uri)?.use { input ->
                        val buf = ByteArray(maxBytes)
                        val read = input.read(buf)
                        if (read <= 0) "" else String(buf, 0, read, Charsets.UTF_8)
                    } ?: ""
                }
            }.onSuccess { onText(entry.name to it) }
                .onFailure { onError("Could not open text file.") }
        }
        else -> {
            runCatching {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(entry.uri, entry.mimeType.ifBlank { "*/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(viewIntent)
            }.onFailure { onError("No app available to preview this file type.") }
        }
    }
}

private suspend fun findDuplicates(context: Context, entries: List<FileEntry>): List<List<FileEntry>> =
    withContext(Dispatchers.IO) {
        val candidates = entries.filter { !it.isDirectory && it.sizeBytes in 1..(15L * 1024 * 1024) }
        val bySize = candidates.groupBy { it.sizeBytes }.filter { it.value.size > 1 }
        val result = mutableListOf<List<FileEntry>>()
        for ((_, group) in bySize) {
            val byHash = group.mapNotNull { entry ->
                val hash = runCatching {
                    context.contentResolver.openInputStream(entry.uri)?.use { stream ->
                        SecurityCrypto.sha256Hex(stream.readBytes())
                    }
                }.getOrNull()
                if (hash != null) hash to entry else null
            }.groupBy({ it.first }, { it.second })
            byHash.values.filter { it.size > 1 }.forEach { result.add(it) }
        }
        result
    }

@Composable
private fun PdfPreviewDialog(name: String, uri: Uri, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val rendererHolder = remember(uri) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Cannot open PDF.")
            pfd to PdfRenderer(pfd)
        }.onSuccess { (_, r) -> pageCount = r.pageCount }
            .onFailure { error = it.localizedMessage ?: "Unable to render PDF." }
            .getOrNull()
    }

    DisposableEffect(rendererHolder, pageIndex) {
        val renderer = rendererHolder?.second
        if (renderer != null && pageCount > 0) {
            val idx = pageIndex.coerceIn(0, pageCount - 1)
            val page = renderer.openPage(idx)
            val bmp = Bitmap.createBitmap(
                (page.width * 1.5f).toInt().coerceAtMost(1200),
                (page.height * 1.5f).toInt().coerceAtMost(1600),
                Bitmap.Config.ARGB_8888
            )
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            bitmap = bmp
        }
        onDispose { }
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$name (${if (pageCount > 0) "${pageIndex + 1}/$pageCount" else "PDF"})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                } else if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "PDF page",
                        modifier = Modifier.fillMaxWidth().height(340.dp)
                    )
                }
                if (pageCount > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) }, enabled = pageIndex > 0) { Text("Prev") }
                        OutlinedButton(onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) }, enabled = pageIndex < pageCount - 1) { Text("Next") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
