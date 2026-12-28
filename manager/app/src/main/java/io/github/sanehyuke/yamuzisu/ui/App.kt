package io.github.sanehyuke.yamuzisu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.content.Context
import io.github.sanehyuke.yamuzisu.BuildConfig
import io.github.sanehyuke.yamuzisu.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Home(R.string.home, Icons.Filled.Home),
    Superuser(R.string.superuser, Icons.Filled.Security),
    Modules(R.string.modules, Icons.Filled.Extension),
    Settings(R.string.settings, Icons.Filled.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YamuziApp() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(Tab.Home) }
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(SystemStatus(managerVersion = BuildConfig.VERSION_NAME)) }
    var modules by remember { mutableStateOf<List<ModuleInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    var otaInfo by remember { mutableStateOf<OtaInfo?>(null) }
    var otaFile by remember { mutableStateOf<File?>(null) }
    var otaDownloading by remember { mutableStateOf(false) }
    var otaMessage by remember { mutableStateOf<String?>(null) }

    fun checkOta(force: Boolean = false) {
        scope.launch {
            if (!force && !shouldCheckOta(context)) return@launch
            markOtaChecked(context)
            val info = withContext(Dispatchers.IO) { fetchLatestRelease(BuildConfig.VERSION_NAME) }
            if (info == null) {
                if (force) otaMessage = "No updates available."
                return@launch
            }
            otaInfo = info
            otaDownloading = true
            val file = withContext(Dispatchers.IO) { downloadApk(context, info.apkUrl, info.apkName) }
            otaFile = file
            otaDownloading = false
            if (file == null) otaMessage = "Update found but download failed."
        }
    }

    fun refresh() {
        scope.launch {
            loading = true
            val s = withContext(Dispatchers.IO) { Backend.getStatus(BuildConfig.VERSION_NAME) }
            val m = withContext(Dispatchers.IO) { Backend.listModules() }
            status = s
            modules = m
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        checkOta(force = false) // automatic daily OTA check
    }

    if (otaInfo != null) {
        AlertDialog(
            onDismissRequest = { if (!otaDownloading) otaInfo = null },
            title = { Text("Atualização disponível: ${otaInfo!!.tag}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Versão atual: ${BuildConfig.VERSION_NAME} → nova: ${otaInfo!!.tag}")
                    if (otaDownloading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Baixando APK...")
                        }
                    } else if (otaFile != null) {
                        Text("APK baixado e pronto para instalar.", color = NeonCyan)
                    }
                    if (otaInfo!!.notes.isNotBlank()) {
                        Text(
                            otaInfo!!.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 8
                        )
                    }
                }
            },
            confirmButton = {
                if (otaFile != null) {
                    TextButton(onClick = {
                        installApk(context, otaFile!!)
                        otaInfo = null
                    }) { Text("Instalar agora") }
                }
            },
            dismissButton = {
                TextButton(onClick = { otaInfo = null }) { Text("Agora não") }
            }
        )
    }

    if (otaMessage != null) {
        AlertDialog(
            onDismissRequest = { otaMessage = null },
            title = { Text("OTA") },
            text = { Text(otaMessage ?: "") },
            confirmButton = { TextButton(onClick = { otaMessage = null }) { Text("OK") } }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    IconButton(onClick = { refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (selected) {
                Tab.Home -> HomeScreen(status = status, loading = loading)
                Tab.Superuser -> SuperuserScreen(status = status)
                Tab.Modules -> ModulesScreen(modules = modules, loading = loading)
                Tab.Settings -> SettingsScreen(status = status, onCheckUpdate = { checkOta(force = true) })
            }
        }
    }
}

@Composable
private fun HomeScreen(status: SystemStatus, loading: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HeroCard(status = status, loading = loading)
        }
        item {
            InfoCard(title = stringResource(R.string.kernel_version), value = status.kernelVersion)
        }
        item {
            InfoCard(title = stringResource(R.string.manager_version), value = status.managerVersion)
        }
        item {
            InfoCard(title = stringResource(R.string.selinux_status), value = status.selinux)
        }
        item {
            InfoCard(title = stringResource(R.string.android_version), value = status.androidVersion)
        }
        item {
            InfoCard(title = stringResource(R.string.device), value = status.device)
        }
        if (status.safeMode) {
            item { InfoCard(title = stringResource(R.string.safe_mode), value = "ON", highlight = true) }
        }
    }
}

@Composable
private fun HeroCard(status: SystemStatus, loading: Boolean) {
    val accent = if (status.kernelSupported) NeonCyan else Color(0xFFFF6B6B)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.25f), NeonViolet.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
                .padding(24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Next-Gen Kernel Root • by SANE HYUKE",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val label = when {
                    loading -> "…"
                    status.kernelSupported -> stringResource(R.string.status_active)
                    else -> stringResource(R.string.status_inactive)
                }
                AssistChip(
                    onClick = {},
                    label = { Text(label, fontWeight = FontWeight.SemiBold) },
                    colors = AssistChipDefaults.assistChipColors(
                        labelColor = accent,
                        containerColor = accent.copy(alpha = 0.12f)
                    )
                )
                if (!status.kernelSupported && !loading) {
                    Text(
                        text = stringResource(R.string.no_root),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, value: String, highlight: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SuperuserScreen(status: SystemStatus) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.superuser_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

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

@Composable
private fun ModulesScreen(modules: List<ModuleInfo>, loading: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var installing by remember { mutableStateOf(false) }
    var installLog by remember { mutableStateOf<String?>(null) }
    var showLog by remember { mutableStateOf(false) }

    var showInstallMenu by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlText by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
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
        }
    }

    if (showInstallMenu) {
        AlertDialog(
            onDismissRequest = { showInstallMenu = false },
            title = { Text("Install module") },
            text = { Text("Choose install source") },
            confirmButton = {
                TextButton(onClick = { showInstallMenu = false; picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text("From storage") }
            },
            dismissButton = {
                TextButton(onClick = { showInstallMenu = false; showUrlDialog = true }) { Text("From URL") }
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
                    singleLine = true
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
                                    val conn = java.net.URL(url).openConnection()
                                    conn.connectTimeout = 15000
                                    conn.readTimeout = 30000
                                    conn.getInputStream().use { input -> FileOutputStream(outFile).use { out -> input.copyTo(out) } }
                                    outFile.absolutePath
                                } catch (_: Throwable) { null }
                            }
                            val result = if (path == null) {
                                "Download failed."
                            } else {
                                withContext(Dispatchers.IO) { Backend.installModule(path) }
                            }
                            installLog = result
                            showLog = true
                            installing = false
                        }
                    }
                }) { Text("Download & install") }
            },
            dismissButton = { TextButton(onClick = { showUrlDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLog && installLog != null) {
        AlertDialog(
            onDismissRequest = { showLog = false },
            confirmButton = {
                TextButton(onClick = {
                    showLog = false
                    scope.launch(Dispatchers.IO) { Backend.reboot("") }
                }) { Text("Reboot") }
            },
            dismissButton = {
                TextButton(onClick = { showLog = false }) { Text("Close") }
            },
            title = { Text("Module install") },
            text = { Text(installLog ?: "", style = MaterialTheme.typography.bodySmall) }
        )
    }

    Box(Modifier.fillMaxSize()) {
        when {
            loading || installing -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        if (installing) {
                            Spacer(Modifier.height(12.dp))
                            Text("Installing module...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            modules.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Icon(Icons.Filled.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.modules_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text("Tap + to install a module ZIP.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(modules, key = { it.id }) { mod ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(mod.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        if (mod.enabled) "ON" else "OFF",
                                        color = if (mod.enabled) NeonCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(mod.id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (mod.version.isNotBlank()) Text(mod.version, style = MaterialTheme.typography.bodySmall, color = NeonViolet)
                                if (mod.description.isNotBlank()) Text(mod.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showInstallMenu = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Install module")
        }
    }
}

@Composable
private fun SettingsScreen(status: SystemStatus, onCheckUpdate: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.about), fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = stringResource(R.string.about_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "v${status.managerVersion} • Maintained by SANE HYUKE",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonViolet
                    )
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Atualização automática (OTA)", fontWeight = FontWeight.Bold)
                    Text(
                        "Verifica novas versões no GitHub uma vez por dia e baixa o APK automaticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onCheckUpdate) { Text("Verificar agora") }
                }
            }
        }
        item {
            Text(
                "YamuziSU is an independent manager UI. It works with KernelSU-family kernels when installed on device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
