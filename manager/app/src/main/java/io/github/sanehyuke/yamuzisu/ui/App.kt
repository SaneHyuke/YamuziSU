package io.github.sanehyuke.yamuzisu.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Home(R.string.home, Icons.Filled.Home),
    Superuser(R.string.superuser, Icons.Filled.Security),
    Modules(R.string.modules, Icons.Filled.Extension),
    Settings(R.string.settings, Icons.Filled.Settings)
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
    var otaChecking by remember { mutableStateOf(false) }

    fun launchValidatedInstall() {
        val file = otaFile ?: return
        val info = otaInfo ?: return
        val error = validateOta(context, file, info.tag)
        if (error != null) {
            otaMessage = error
            return
        }
        try {
            installApk(context, file)
            otaInfo = null
        } catch (_: Exception) {
            otaMessage = "Não foi possível abrir o instalador do Android."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (canInstallOta(context)) launchValidatedInstall()
        else otaMessage = "Autorize a instalação de apps desconhecidos para continuar."
    }

    fun checkOta(force: Boolean = false) {
        scope.launch {
            if (otaChecking) return@launch
            if (!force && !shouldCheckOta(context)) return@launch
            otaChecking = true
            otaFile = null
            markOtaChecked(context)
            val info = withContext(Dispatchers.IO) { fetchLatestRelease(BuildConfig.VERSION_NAME) }
            if (info == null) {
                otaChecking = false
                if (force) otaMessage = "Nenhuma atualização disponível."
                return@launch
            }
            otaInfo = info
            otaDownloading = true
            val file = withContext(Dispatchers.IO) { downloadApk(context, info.apkUrl, info.apkName) }
            otaFile = file
            otaDownloading = false
            otaChecking = false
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
                        if (canInstallOta(context)) launchValidatedInstall()
                        else try {
                            permissionLauncher.launch(otaPermissionIntent(context))
                        } catch (_: Exception) {
                            otaMessage = "Não foi possível abrir a permissão de instalação."
                        }
                    }) { Text("Instalar agora") }
                }
            },
            dismissButton = {
                TextButton(onClick = { otaInfo = null }, enabled = !otaDownloading) { Text("Agora não") }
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
                Tab.Superuser -> SuperuserScreen(status = status, onRefresh = { refresh() })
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
                    onOpenTerminal = { showTerminalDialog = true },
                    onRefresh = { refresh() }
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
                    if (status.driverVersion >= 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatusChip(label = "Driver", value = "v${status.driverVersion}",
                                     active = true, accent = MaterialTheme.colorScheme.primary)
                            StatusChip(label = "Mode", value = status.mode,
                                     active = status.mode != "unknown",
                                     accent = MaterialTheme.colorScheme.primary)
                            StatusChip(label = "SELinux", value = status.selinux,
                                     active = status.selinuxState != 2,
                                     accent = MaterialTheme.colorScheme.secondary)
                            StatusChip(label = "UIDs", value = status.allowedUids.toString(),
                                     active = status.allowedUids > 0,
                                     accent = MaterialTheme.colorScheme.tertiary)
                        }
                    }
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

/**
 * Small labelled status chip used in the Home dashboard.
 */
@Composable
private fun StatusChip(
    label: String,
    value: String,
    active: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val chipBg = if (active) {
        accent.copy(alpha = 0.15f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val chipBorder = if (active) accent else MaterialTheme.colorScheme.outline
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = chipBg,
        border = BorderStroke(1.dp, chipBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp
            )
            Text(
                value,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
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
