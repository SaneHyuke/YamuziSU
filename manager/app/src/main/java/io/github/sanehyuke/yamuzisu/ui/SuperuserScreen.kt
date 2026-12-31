package io.github.sanehyuke.yamuzisu.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Process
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sanehyuke.yamuzisu.R
import kotlinx.coroutines.delay

/**
 * Represents an installed app eligible for root access management.
 */
data class AppEntry(
    val uid: Int,
    val packageName: String,
    val name: String,
    val isSystem: Boolean,
    val allowed: Boolean
)

/**
 * Superuser screen: list installed apps with functional root grant/revoke
 * switches synced to the kernel allowlist.
 */
@Composable
fun SuperuserScreen(
    status: SystemStatus,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showAllowedOnly by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(true) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(status.kernelSupported) {
        if (status.kernelSupported) {
            loadingApps = true
            val loaded = appsFromPackageManager(context)
            val allowSet = loadedAllowedUids()
            apps = loaded.map { it.copy(allowed = allowSet.contains(it.uid)) }
            loadingApps = false
        } else {
            apps = emptyList()
            loadingApps = false
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(3000L)
            toastMsg = null
        }
    }

    fun grantRoot(entry: AppEntry) {
        val rc = Backend.allowUid(entry.uid)
        apps = apps.map { if (it.uid == entry.uid) it.copy(allowed = true) else it }
        toastMsg = if (rc == 0 || rc == -17) "Root granted to ${entry.name}" else "Failed (code $rc)"
    }

    fun revokeRoot(entry: AppEntry) {
        val rc = Backend.denyUid(entry.uid)
        apps = apps.map { if (it.uid == entry.uid) it.copy(allowed = false) else it }
        toastMsg = if (rc == 0) "Root revoked from ${entry.name}" else "Failed (code $rc)"
    }

    val filtered = remember(apps, query, showAllowedOnly) {
        val q = query.trim().lowercase()
        apps.filter { app ->
            val matchesQuery = q.isEmpty() ||
                app.name.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            val matchesFilter = if (showAllowedOnly) app.allowed else true
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Superuser", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (status.kernelSupported)
                            "Kernel active. ${status.allowedUids} UID(s) in allowlist."
                        else
                            stringResource(R.string.superuser_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (toastMsg != null) {
                        Text(
                            text = toastMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search apps…") },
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
                FilterChip(
                    selected = !showAllowedOnly,
                    onClick = { showAllowedOnly = false },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
                FilterChip(
                    selected = showAllowedOnly,
                    onClick = { showAllowedOnly = true },
                    label = { Text("Allowed only") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        if (loadingApps) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            items(filtered, key = { it.uid }) { entry ->
                AppRow(
                    entry = entry,
                    onToggle = { e -> if (e.allowed) revokeRoot(e) else grantRoot(e) }
                )
            }

            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No apps found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/* --------------------------------------------------------------------
 * Row composable
 * -------------------------------------------------------------------- */

@Composable
private fun AppRow(
    entry: AppEntry,
    onToggle: (AppEntry) -> Unit
) {
    val context = LocalContext.current
    val label = remember(entry.uid, entry.packageName) {
        try {
            val ai = context.packageManager.getApplicationInfo(entry.packageName, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            entry.name
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.packageName,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = entry.allowed,
                onCheckedChange = { onToggle(entry) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

/* --------------------------------------------------------------------
 * Helpers
 * -------------------------------------------------------------------- */

private fun loadedAllowedUids(): Set<Int> {
    val arr = IntArray(256)
    val n = NativeBridge.getAllowlist(arr, arr.size)
    return if (n > 0) arr.copyOf(n).toSet() else emptySet()
}

private fun appsFromPackageManager(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val packages = pm.getInstalledPackages(0)
    val entries = mutableListOf<AppEntry>()

    for (pkg in packages) {
        val ai0 = pkg.applicationInfo ?: continue
        val label = try {
            pm.getApplicationLabel(ai0).toString()
        } catch (_: Throwable) {
            pkg.packageName
        }
        val uid = pkg.applicationInfo?.uid ?: continue
        if (uid < 10000) continue  // skip system UIDs below 10000

        val ai = pkg.applicationInfo ?: continue
        val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM != 0) ||
            (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0)

        entries.add(
            AppEntry(
                uid = uid,
                packageName = pkg.packageName,
                name = label,
                isSystem = isSystem,
                allowed = false
            )
        )
    }

    return entries.sortedBy { it.name.lowercase() }
}
