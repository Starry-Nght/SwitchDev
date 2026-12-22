package com.devmodeswitch

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SHORTCUT_TOGGLE_DEV = "com.devmodeswitch.SHORTCUT_TOGGLE_DEV"
private const val SHORTCUT_TOGGLE_USB = "com.devmodeswitch.SHORTCUT_TOGGLE_USB"
private const val SHORTCUT_OPEN_DEV_SETTINGS = "com.devmodeswitch.SHORTCUT_OPEN_DEV_SETTINGS"

private val FallbackLightColors = lightColorScheme(
    primary = Color(0xFF0F6B5B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEEE5),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF455A64),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E9EC),
    onSecondaryContainer = Color(0xFF1A252A),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

private val FallbackDarkColors = darkColorScheme(
    primary = Color(0xFF6ED8C0),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF0A4F43),
    onPrimaryContainer = Color(0xFFCDEEE5),
    secondary = Color(0xFFB0BEC5),
    onSecondary = Color(0xFF1C272D),
    secondaryContainer = Color(0xFF2C3A41),
    onSecondaryContainer = Color(0xFFDDE5E9),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcutIntent(intent)
        setContent {
            DevModeTheme {
                DevModeScreen()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            SHORTCUT_TOGGLE_DEV -> {
                val res = DevModeManager.toggle(this)
                val msg = when (res) {
                    is ToggleResult.Success -> res.message ?: "Updated"
                    is ToggleResult.Failure -> res.reason
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                intent.action = null
            }
            SHORTCUT_TOGGLE_USB -> {
                val res = DevModeManager.setUsbDebugging(this, !DevModeManager.isAdbEnabled(this))
                val msg = when (res) {
                    is ToggleResult.Success -> res.message ?: "Updated"
                    is ToggleResult.Failure -> res.reason
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                intent.action = null
            }
            SHORTCUT_OPEN_DEV_SETTINGS -> {
                DevModeManager.openDeveloperSettings(this)
                intent.action = null
            }
        }
    }
}

@Composable
private fun DevModeTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> FallbackDarkColors
        else -> FallbackLightColors
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DevModeScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf(DevModeManager.readSnapshot(context)) }
    var inlineError by remember { mutableStateOf<String?>(null) }
    var pendingTimerMinutes by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }

    val grantCmd = remember(context.packageName) {
        DevModeManager.grantCommand(context.packageName)
    }

    fun refresh() {
        val next = DevModeManager.readSnapshot(context)
        snapshot = next
        if (next.hasSecureSettings && inlineError?.contains("WRITE_SECURE_SETTINGS") == true) {
            inlineError = null
        }
    }

    fun showResult(result: ToggleResult) {
        refresh()
        when (result) {
            is ToggleResult.Success -> {
                inlineError = null
                result.message?.let { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
            is ToggleResult.Failure -> {
                inlineError = result.reason
                scope.launch {
                    if (result.needsWriteSettings) {
                        val action = snackbarHostState.showSnackbar(
                            message = result.reason,
                            actionLabel = "Grant",
                            duration = SnackbarDuration.Long
                        )
                        if (action == SnackbarResult.ActionPerformed) {
                            DevModeManager.openWriteSettingsAccess(context)
                        }
                    } else {
                        snackbarHostState.showSnackbar(result.reason)
                    }
                }
            }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val minutes = pendingTimerMinutes
        pendingTimerMinutes = 0
        if (minutes > 0) {
            AutoOffReceiver.schedule(context, minutes)
            refresh()
            scope.launch { snackbarHostState.showSnackbar("Auto-off set for ${minutes}m") }
        }
    }

    fun scheduleTimer(minutes: Int) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!snapshot.hasSecureSettings) {
            inlineError = "Grant WRITE_SECURE_SETTINGS before scheduling auto-off."
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingTimerMinutes = minutes
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            AutoOffReceiver.schedule(context, minutes)
            refresh()
            scope.launch { snackbarHostState.showSnackbar("Auto-off set for ${minutes}m") }
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refresh()
            }
        }
        val uris = listOf(
            Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
            Settings.Global.getUriFor(Settings.Global.STAY_ON_WHILE_PLUGGED_IN),
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            Settings.System.getUriFor("show_touches")
        )
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    uris.forEach { uri ->
                        if (uri != null) {
                            context.contentResolver.registerContentObserver(uri, false, observer)
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> refresh()
                Lifecycle.Event.ON_STOP -> context.contentResolver.unregisterContentObserver(observer)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            context.contentResolver.unregisterContentObserver(observer)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "DevMode Switch",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!DevModeManager.openDeveloperSettings(context)) {
                                scope.launch { snackbarHostState.showSnackbar("Could not open Developer Options") }
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = "Open Developer Options"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 600.dp
            val containerWidth = if (isWide) 720.dp else maxWidth

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = containerWidth)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isWide) 24.dp else 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HeroStatusCard(
                        snapshot = snapshot,
                        onToggle = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showResult(DevModeManager.toggle(context))
                        }
                    )

                    if (!snapshot.hasSecureSettings) {
                        PermissionBanner(
                            command = grantCmd,
                            copied = copied,
                            shizukuInstalled = snapshot.hasShizukuInstalled,
                            onCopy = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                copyToClipboard(context, grantCmd)
                                copied = true
                                scope.launch { snackbarHostState.showSnackbar("ADB command copied") }
                            },
                            onRecheck = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                refresh()
                                val msg = if (snapshot.hasSecureSettings) "Permission granted" else "Permission still missing"
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onOpenShizuku = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!DevModeManager.openShizuku(context)) {
                                    scope.launch { snackbarHostState.showSnackbar("Could not open Shizuku") }
                                }
                            }
                        )
                    }

                    if (inlineError != null) {
                        ErrorBanner(message = inlineError!!)
                    }

                    Text(
                        text = "Quick toggles",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    val toggleItems: List<@Composable (Modifier) -> Unit> = listOf(
                        { mod ->
                            ToggleRowCard(
                                modifier = mod,
                                iconRes = R.drawable.ic_usb,
                                title = "USB Debugging",
                                subtitle = if (snapshot.usbDebugOn) "Active (ADB_ENABLED)" else "Off",
                                checked = snapshot.usbDebugOn,
                                enabled = snapshot.hasSecureSettings,
                                onCheckedChange = { enabled ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showResult(DevModeManager.setUsbDebugging(context, enabled))
                                }
                            )
                        },
                        { mod ->
                            ToggleRowCard(
                                modifier = mod,
                                iconRes = R.drawable.ic_touch,
                                title = "Show Taps",
                                subtitle = when {
                                    snapshot.showTapsOn -> "Visual touch feedback on"
                                    !snapshot.hasWriteSettings -> "Needs Modify System Settings"
                                    else -> "Off"
                                },
                                checked = snapshot.showTapsOn,
                                enabled = true,
                                onCheckedChange = { enabled ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showResult(DevModeManager.setShowTaps(context, enabled))
                                }
                            )
                        },
                        { mod ->
                            ToggleRowCard(
                                modifier = mod,
                                iconRes = R.drawable.ic_screen,
                                title = "Stay Awake",
                                subtitle = if (snapshot.stayAwakeOn) "Screen stays on while charging" else "Off",
                                checked = snapshot.stayAwakeOn,
                                enabled = snapshot.hasSecureSettings,
                                onCheckedChange = { enabled ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showResult(DevModeManager.setStayAwake(context, enabled))
                                }
                            )
                        }
                    )

                    if (isWide) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            toggleItems.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair[0](Modifier.weight(1f))
                                    if (pair.size > 1) {
                                        pair[1](Modifier.weight(1f))
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            toggleItems.forEach { item -> item(Modifier.fillMaxWidth()) }
                        }
                    }

                    AnimatorScaleCard(
                        currentScale = snapshot.animatorScale,
                        enabled = snapshot.hasSecureSettings,
                        onSelect = { scale ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showResult(DevModeManager.setAnimatorScale(context, scale))
                        }
                    )

                    AutoOffTimerCard(
                        autoOffAtMillis = snapshot.autoOffAtMillis,
                        enabled = snapshot.hasSecureSettings,
                        onSchedule = ::scheduleTimer,
                        onCancel = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            AutoOffReceiver.cancel(context, notifyUser = false)
                            refresh()
                            scope.launch { snackbarHostState.showSnackbar("Auto-off timer canceled") }
                        }
                    )

                    Text(
                        text = "System shortcuts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!DevModeManager.openDeveloperSettings(context)) {
                                    scope.launch { snackbarHostState.showSnackbar("Could not open Developer Options") }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Developer Options")
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            OutlinedButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!DevModeManager.openWirelessDebugging(context)) {
                                        scope.launch { snackbarHostState.showSnackbar("Could not open Wireless Debugging") }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_wifi),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Wireless Debugging")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    snapshot: DevSnapshot,
    onToggle: () -> Unit
) {
    val state = snapshot.overall
    val targetContainer = when (state) {
        DevModeState.On -> MaterialTheme.colorScheme.primaryContainer
        DevModeState.Off -> MaterialTheme.colorScheme.surfaceContainerHigh
        DevModeState.MissingPermission -> MaterialTheme.colorScheme.errorContainer
    }
    val targetContent = when (state) {
        DevModeState.On -> MaterialTheme.colorScheme.onPrimaryContainer
        DevModeState.Off -> MaterialTheme.colorScheme.onSurface
        DevModeState.MissingPermission -> MaterialTheme.colorScheme.onErrorContainer
    }
    val containerColor by animateColorAsState(targetContainer, label = "heroContainer")
    val contentColor by animateColorAsState(targetContent, label = "heroContent")

    val devLabel = if (snapshot.devOptionsOn) "ON" else "OFF"
    val adbLabel = if (snapshot.usbDebugOn) "ON" else "OFF"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "heroState"
            ) { animatedState ->
                val (label, iconRes, detail) = when (animatedState) {
                    DevModeState.On -> Triple(
                        "ON",
                        R.drawable.ic_dev_on,
                        "Dev Options: $devLabel  |  USB Debug: $adbLabel"
                    )
                    DevModeState.Off -> Triple(
                        "OFF",
                        R.drawable.ic_dev_off,
                        "Dev Options: $devLabel  |  USB Debug: $adbLabel"
                    )
                    DevModeState.MissingPermission -> Triple(
                        "PERMISSION MISSING",
                        R.drawable.ic_dev_locked,
                        "Grant WRITE_SECURE_SETTINGS via ADB"
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(34.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = label,
                            color = contentColor,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = detail,
                            color = contentColor.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            val buttonLabel = when (state) {
                DevModeState.On -> "Turn OFF (Dev + USB Debug)"
                DevModeState.Off -> "Turn ON (Dev + USB Debug)"
                DevModeState.MissingPermission -> "Grant permission first"
            }

            Button(
                onClick = onToggle,
                enabled = state != DevModeState.MissingPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state == DevModeState.On) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (state == DevModeState.On) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                )
            ) {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    command: String,
    copied: Boolean,
    shizukuInstalled: Boolean,
    onCopy: () -> Unit,
    onRecheck: () -> Unit,
    onOpenShizuku: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Run once over ADB to grant permission:",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                SelectionContainer {
                    Text(
                        text = command,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(if (copied) R.drawable.ic_dev_on else R.drawable.ic_copy),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (copied) "Copied" else "Copy")
                }
                OutlinedButton(
                    onClick = onRecheck,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Re-check")
                }
            }
            if (shizukuInstalled) {
                OutlinedButton(
                    onClick = onOpenShizuku,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Shizuku detected: Open Shizuku")
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_dev_locked),
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ToggleRowCard(
    modifier: Modifier = Modifier,
    iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnimatorScaleCard(
    currentScale: Float,
    enabled: Boolean,
    onSelect: (Float) -> Unit
) {
    val options = DevModeManager.ANIMATOR_SCALES
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_speed),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Animator Duration Scale",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Current: ${DevModeManager.formatScale(currentScale)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, scale ->
                    SegmentedButton(
                        selected = abs(currentScale - scale) < 0.05f,
                        onClick = { onSelect(scale) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(DevModeManager.formatScale(scale))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoOffTimerCard(
    autoOffAtMillis: Long,
    enabled: Boolean,
    onSchedule: (Int) -> Unit,
    onCancel: () -> Unit
) {
    val active = autoOffAtMillis > System.currentTimeMillis()
    val timeLabel = remember(autoOffAtMillis) {
        if (active) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(autoOffAtMillis)) else ""
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_timer),
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-off timer",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (active) "Turns off around $timeLabel" else "Disable Dev Mode automatically",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 30, 60).forEach { mins ->
                    OutlinedButton(
                        onClick = { onSchedule(mins) },
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("${mins}m")
                    }
                }
                if (active) {
                    Button(
                        onClick = onCancel,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("ADB grant command", text))
}
