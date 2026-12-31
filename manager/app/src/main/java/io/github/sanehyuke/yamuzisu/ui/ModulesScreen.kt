package io.github.sanehyuke.yamuzisu.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sanehyuke.yamuzisu.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL

enum class ModuleFilter(val label: String) {
    All("All"),
    Enabled("Enabled"),
    Disabled("Disabled")
}

/**
 * Modules screen: list, toggle, remove, and install modules from
 * /data/adb/yamuzisu/modules.
 */
@Composable
fun ModulesScreen(
    modules: List<ModuleInfo>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenReboot: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ModuleFilter.All) }
    var installing by remember { mutableStateOf(false) }
    var installLog by remember { mutableStateOf<String?>(null) }
    var showLog by remember { mutableStateOf(false) }
    var showInstallMenu by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlText by remember { mutableStateOf("") }
    var showRemoveDialog by remember { mutableStateOf<ModuleInfo?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            installing = true
            val path = withContext(Dispatchers.IO) { copyUriToCache(context, uri) }
            val result = if (path == null) {
                "Failed to read selected file."
            } else {
                withContext(Dispatchers.IO) { Backend.installModule(path) }
            }
            installLog = result
            showLog = true
            installing = false
            onRefresh()
        }
    }

    val filtered = remember(modules, query, filter) {
        val q = query.trim().lowercase()
        modules.filter { mod ->
            val matchTab = when (filter) {
                ModuleFilter.All -> true
                ModuleFilter.Enabled -> mod.enabled
                ModuleFilter.Disabled -> !mod.enabled
            }
            val matchQuery = q.isEmpty() ||
                mod.name.lowercase().contains(q) ||
                mod.id.lowercase().contains(q) ||
                mod.description.lowercase().contains(q)
            matchTab && matchQuery
        }
    }

    /* ---- Dialogs ---- */

    if (showInstallMenu) {
        AlertDialog(
            onDismissRequest = { showInstallMenu = false },
            title = { Text("Install module") },
            text = { Text("Choose the source of a compatible .zip module package.") },
            confirmButton = {
                TextButton(onClick = {
                    showInstallMenu = false
                    picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                }) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Local file")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showInstallMenu = false
                    showUrlDialog = true
                }) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("From URL")
                }
            }
        )
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = { Text("Download module ZIP") },
            text = {
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text("URL (.zip)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showUrlDialog = false
                    val url = urlText.trim()
                    if (url.isNotEmpty()) {
                        scope.launch {
                            installing = true
                            val path = withContext(Dispatchers.IO) {
                                try {
                                    val outFile = File(context.cacheDir, "module_dl.zip")
                                    val conn = URL(url).openConnection()
                                    conn.connectTimeout = 15000
                                    conn.readTimeout = 30000
                                    conn.getInputStream().use { input ->
                                        FileOutputStream(outFile).use { out -> input.copyTo(out) }
                                    }
                                    outFile.absolutePath
                                } catch (_: Throwable) {
                                    null
                                }
                            }
                            installLog = if (path == null) {
                                "Download failed."
                            } else {
                                withContext(Dispatchers.IO) { Backend.installModule(path) }
                            }
                            showLog = true
                            installing = false
                            onRefresh()
                        }
                    }
                }) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download & install")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLog && installLog != null) {
        AlertDialog(
            onDismissRequest = { showLog = false },
            title = { Text("Install log") },
            text = {
                Text(
                    installLog ?: "",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLog = false
                    onOpenReboot()
                }) { Text(stringResource(R.string.reboot)) }
            },
            dismissButton = {
                TextButton(onClick = { showLog = false }) { Text("Close") }
            }
        )
    }

    showRemoveDialog?.let { mod ->
        AlertDialog(
            onDismissRequest = { showRemoveDialog = null },
            title = { Text("Remove module") },
            text = { Text("Remove ${mod.name} (${mod.id}) from the device?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        Backend.removeModule(mod.id)
                    }
                    showRemoveDialog = null
                    onRefresh()
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = null }) { Text("Cancel") }
            }
        )
    }

    /* ---- Main layout ---- */

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search modules…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty())
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.width(180.dp)
                )
                ModuleFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            Backend.umountModules()
                        }
                        onRefresh()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Umount all", maxLines = 1) }
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            Backend.remountModules()
                        }
                        onRefresh()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Remount all", maxLines = 1) }
            }

            when {
                loading || installing -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                filtered.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.modules_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 92.dp)
                    ) {
                        items(filtered, key = { it.id }) { mod ->
                            ModuleCard(
                                module = mod,
                                onToggle = { enabled ->
                                    scope.launch(Dispatchers.IO) {
                                        Backend.toggleModule(mod.id, enabled)
                                    }
                                    onRefresh()
                                },
                                onRemove = { showRemoveDialog = mod }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showInstallMenu = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Install module")
        }
    }
}

/* --------------------------------------------------------------------
 * Module card
 * -------------------------------------------------------------------- */

@Composable
private fun ModuleCard(
    module: ModuleInfo,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    module.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (module.enabled) "Enabled" else "Disabled",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (module.enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Text(
                listOf(module.id, module.version).filter { it.isNotBlank() }.joinToString(" · "),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (module.description.isNotBlank()) {
                Text(
                    module.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = module.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Remove module",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/* --------------------------------------------------------------------
 * Helpers
 * -------------------------------------------------------------------- */

private fun copyUriToCache(context: Context, uri: Uri): String? {
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val outFile = File(context.cacheDir, "module_install.zip")
        FileOutputStream(outFile).use { out -> input.use { it.copyTo(out) } }
        outFile.absolutePath
    } catch (_: Throwable) {
        null
    }
}
