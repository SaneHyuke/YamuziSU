package io.github.sanehyuke.yamuzisu.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sanehyuke.yamuzisu.BuildConfig
import io.github.sanehyuke.yamuzisu.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Home(R.string.home, Icons.Filled.Home),
    Superuser(R.string.superuser, Icons.Filled.Security),
    Modules(R.string.modules, Icons.Filled.Extension),
    Settings(R.string.settings, Icons.Filled.Settings)
}

private enum class ModuleFilter(val label: String) {
    All("Todos"),
    Enabled("Ativos"),
    Disabled("Inativos")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YamuziApp(
    darkTheme: Boolean = true,
    onToggleTheme: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(Tab.Home) }
    var status by remember { mutableStateOf(SystemStatus(managerVersion = BuildConfig.VERSION_NAME)) }
    var modules by remember { mutableStateOf<List<ModuleInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showRebootDialog by remember { mutableStateOf(false) }
    var showTerminalDialog by remember { mutableStateOf(false) }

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
                if (force) otaMessage = "Nenhuma atualização disponível."
                return@launch
            }
            otaInfo = info
            otaDownloading = true
            val file = withContext(Dispatchers.IO) { downloadApk(context, info.apkUrl, info.apkName) }
            otaFile = file
            otaDownloading = false
            if (file == null) otaMessage = "Atualização encontrada, mas o download falhou."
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
        checkOta(force = false)
    }

    if (showRebootDialog) {
        RebootDialog(
            onDismiss = { showRebootDialog = false },
            onSelect = { reason ->
                showRebootDialog = false
                scope.launch(Dispatchers.IO) { Backend.reboot(reason) }
            }
        )
    }

    if (showTerminalDialog) {
        TerminalDialog(onDismiss = { showTerminalDialog = false })
    }

    if (otaInfo != null) {
        AlertDialog(
            onDismissRequest = { if (!otaDownloading) otaInfo = null },
            title = { Text("Atualização disponível: ${otaInfo!!.tag}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "v${BuildConfig.VERSION_NAME} → ${otaInfo!!.tag}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (otaDownloading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Baixando APK...")
                        }
                    } else if (otaFile != null) {
                        Text(
                            "APK baixado e pronto para instalar.",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp
                    )
                },
                actions = {
                    IconButton(onClick = { refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        Tab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selected == tab,
                                onClick = { selected = tab },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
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
                Tab.Home -> HomeScreen(
                    status = status,
                    loading = loading,
                    activeModules = modules.count { it.enabled },
                    onOpenReboot = { showRebootDialog = true },
                    onOpenTerminal = { showTerminalDialog = true },
                    onNavigateModules = { selected = Tab.Modules }
                )
                Tab.Superuser -> SuperuserScreen(status = status)
                Tab.Modules -> ModulesScreen(
                    modules = modules,
                    loading = loading,
                    onRefresh = { refresh() },
                    onOpenReboot = { showRebootDialog = true }
                )
                Tab.Settings -> SettingsScreen(
                    status = status,
                    darkTheme = darkTheme,
                    onToggleTheme = onToggleTheme,
                    onCheckUpdate = { checkOta(force = true) },
                    onOpenReboot = { showRebootDialog = true },
                    onOpenTerminal = { showTerminalDialog = true }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    status: SystemStatus,
    loading: Boolean,
    activeModules: Int,
    onOpenReboot: () -> Unit,
    onOpenTerminal: () -> Unit,
    onNavigateModules: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val accent = when {
        status.safeMode -> Color(0xFFF59E0B)
        status.kernelSupported -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
    val statusText = when {
        loading -> "Verificando…"
        status.safeMode -> "Modo seguro"
        status.kernelSupported -> stringResource(R.string.status_active)
        else -> stringResource(R.string.status_inactive)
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "$statusText · ${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Text(
                        text = status.device.ifBlank { "Android Device" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = status.kernelVersion,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!status.kernelSupported && !loading) {
                        Text(
                            text = stringResource(R.string.no_root),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenTerminal,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Terminal", maxLines = 1)
                        }
                        Button(
                            onClick = onOpenReboot,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.reboot), maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Gerenciador",
                    value = "v${status.managerVersion}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Módulos ativos",
                    value = activeModules.toString(),
                    modifier = Modifier.weight(1f).clickable { onNavigateModules() }
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Ambiente do dispositivo",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SpecRow(stringResource(R.string.selinux_status), status.selinux)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SpecRow(stringResource(R.string.android_version), "Android ${status.androidVersion}")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SpecRow(stringResource(R.string.safe_mode), if (status.safeMode) "Ativado" else "Desativado")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { clipboard.setText(AnnotatedString("adb shell cat /proc/yamuzisu")) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "adb shell cat /proc/yamuzisu",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "Copiar comando",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SuperuserScreen(status: SystemStatus) {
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
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Gerenciamento de Superusuário",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (status.kernelSupported) {
                            "Kernel ativo. Os aplicativos autorizados via allowlist do kernel serão exibidos aqui."
                        } else {
                            stringResource(R.string.superuser_empty)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
private fun ModulesScreen(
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

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            installing = true
            val path = withContext(Dispatchers.IO) { copyUriToCache(context, uri) }
            val result = if (path == null) {
                "Falha ao ler o arquivo selecionado."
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

    if (showInstallMenu) {
        AlertDialog(
            onDismissRequest = { showInstallMenu = false },
            title = { Text("Instalar módulo") },
            text = { Text("Escolha a origem do pacote .zip compatível com ksud.") },
            confirmButton = {
                TextButton(onClick = {
                    showInstallMenu = false
                    picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                }) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Arquivo local")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showInstallMenu = false
                    showUrlDialog = true
                }) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Por URL")
                }
            }
        )
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = { Text("Baixar módulo ZIP") },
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
                                "Falha no download."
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
                    Text("Baixar e instalar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showLog && installLog != null) {
        AlertDialog(
            onDismissRequest = { showLog = false },
            title = { Text("Log de instalação") },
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
                TextButton(onClick = { showLog = false }) { Text("Fechar") }
            }
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar módulo ou ID...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                                            mod.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (mod.enabled) "Ativo" else "Inativo",
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (mod.enabled) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Text(
                                        listOf(mod.id, mod.version).filter { it.isNotBlank() }.joinToString(" · "),
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (mod.description.isNotBlank()) {
                                        Text(
                                            mod.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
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
            Icon(Icons.Filled.Add, contentDescription = "Instalar módulo")
        }
    }
}

@Composable
private fun SettingsScreen(
    status: SystemStatus,
    darkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenReboot: () -> Unit,
    onOpenTerminal: () -> Unit
) {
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tema escuro", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Alterne entre o tema escuro e o tema claro.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = darkTheme, onCheckedChange = onToggleTheme)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Atualização automática (OTA)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Verifica novas versões em SaneHyuke/YamuziSU uma vez por dia e prepara o APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onCheckUpdate,
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Verificar agora") }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ferramentas rápidas", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenTerminal,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) { Text("Terminal root", maxLines = 1) }
                        OutlinedButton(
                            onClick = onOpenReboot,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) { Text("Reiniciar", maxLines = 1) }
                    }
                }
            }
        }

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
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.about), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = stringResource(R.string.about_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "v${status.managerVersion} · Mantido por SANE HYUKE · GPL-3.0",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun RebootDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val options = listOf(
        "Reiniciar sistema" to "",
        "Modo Recovery" to "recovery",
        "Bootloader / Download" to "bootloader",
        "Fastbootd" to "fastboot",
        "EDL (9008)" to "edl"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reiniciar dispositivo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (label, reason) ->
                    TextButton(
                        onClick = { onSelect(reason) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(label, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun TerminalDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("cat /proc/yamuzisu") }
    var output by remember { mutableStateOf("Toque em Executar para consultar o kernel.") }
    var running by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terminal root") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("Comando (su -c)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF06090F),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = output,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCFFAFE),
                        modifier = Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !running && command.isNotBlank(),
                onClick = {
                    val cmd = command.trim()
                    scope.launch {
                        running = true
                        output = withContext(Dispatchers.IO) { Backend.runShell(cmd) }
                            .ifBlank { "(sem saída)" }
                        running = false
                    }
                }
            ) { Text(if (running) "Executando..." else "Executar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
