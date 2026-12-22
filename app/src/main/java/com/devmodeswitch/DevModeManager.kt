package com.devmodeswitch

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.TileService

sealed class DevModeState {
    data object On : DevModeState()
    data object Off : DevModeState()
    data object MissingPermission : DevModeState()
}

sealed class ToggleResult {
    data class Success(val enabled: Boolean, val message: String? = null) : ToggleResult()
    data class Failure(
        val reason: String,
        val missingPermission: Boolean = false,
        val needsWriteSettings: Boolean = false
    ) : ToggleResult()
}

data class DevSnapshot(
    val overall: DevModeState,
    val hasSecureSettings: Boolean,
    val hasWriteSettings: Boolean,
    val hasShizukuInstalled: Boolean,
    val devOptionsOn: Boolean,
    val usbDebugOn: Boolean,
    val showTapsOn: Boolean,
    val stayAwakeOn: Boolean,
    val animatorScale: Float,
    val autoOffAtMillis: Long
)

object DevModeManager {

    const val PERMISSION = Manifest.permission.WRITE_SECURE_SETTINGS
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val ACTION_WIRELESS_DEBUGGING_SETTINGS = "android.settings.WIRELESS_DEBUGGING_SETTINGS"
    private const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
    private const val STAY_AWAKE_ALL_PLUGGED = 7 // AC (1) | USB (2) | Wireless (4)

    val ANIMATOR_SCALES = listOf(1.0f, 0.5f, 0.0f)

    fun grantCommand(packageName: String): String =
        "adb shell pm grant $packageName $PERMISSION"

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun hasWriteSettingsPermission(context: Context): Boolean =
        Settings.System.canWrite(context)

    fun isShizukuInstalled(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                SHIZUKU_PACKAGE,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun isDevSettingsEnabled(context: Context): Boolean =
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0
        ) == 1

    fun isAdbEnabled(context: Context): Boolean =
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.ADB_ENABLED,
            0
        ) == 1

    fun isShowTapsEnabled(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, "show_touches", 0) == 1

    fun isStayAwakeEnabled(context: Context): Boolean =
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.STAY_ON_WHILE_PLUGGED_IN,
            0
        ) != 0

    fun getAnimatorScale(context: Context): Float =
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        )

    fun isEnabled(context: Context): Boolean =
        isDevSettingsEnabled(context) || isAdbEnabled(context)

    fun readState(context: Context): DevModeState = when {
        !hasPermission(context) -> DevModeState.MissingPermission
        isEnabled(context) -> DevModeState.On
        else -> DevModeState.Off
    }

    fun readSnapshot(context: Context): DevSnapshot {
        val hasSecure = hasPermission(context)
        val devOn = isDevSettingsEnabled(context)
        val adbOn = isAdbEnabled(context)
        val overall = when {
            !hasSecure -> DevModeState.MissingPermission
            devOn || adbOn -> DevModeState.On
            else -> DevModeState.Off
        }
        return DevSnapshot(
            overall = overall,
            hasSecureSettings = hasSecure,
            hasWriteSettings = hasWriteSettingsPermission(context),
            hasShizukuInstalled = isShizukuInstalled(context),
            devOptionsOn = devOn,
            usbDebugOn = adbOn,
            showTapsOn = isShowTapsEnabled(context),
            stayAwakeOn = isStayAwakeEnabled(context),
            animatorScale = getAnimatorScale(context),
            autoOffAtMillis = AutoOffReceiver.getScheduledTime(context)
        )
    }

    fun setEnabled(context: Context, enabled: Boolean): ToggleResult {
        if (!hasPermission(context)) {
            return ToggleResult.Failure(
                reason = "Missing WRITE_SECURE_SETTINGS. Run the ADB grant command first.",
                missingPermission = true
            )
        }
        return try {
            val value = if (enabled) 1 else 0
            val wroteDev = Settings.Global.putInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                value
            )
            val wroteAdb = Settings.Global.putInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                value
            )
            if (!enabled) {
                Settings.Global.putInt(context.contentResolver, ADB_WIFI_ENABLED, 0)
                AutoOffReceiver.cancel(context, notifyUser = false)
            }
            if (!wroteDev || !wroteAdb) {
                ToggleResult.Failure("ROM blocked write to Developer/ADB settings.")
            } else {
                syncSurfaces(context)
                ToggleResult.Success(
                    enabled = enabled,
                    message = if (enabled) "Dev Mode & USB Debug ON" else "Dev Mode & USB Debug OFF"
                )
            }
        } catch (e: SecurityException) {
            ToggleResult.Failure(
                reason = e.message ?: "Permission revoked or blocked by ROM.",
                missingPermission = true
            )
        } catch (e: Exception) {
            ToggleResult.Failure(e.message ?: "Failed to update Developer Mode.")
        }
    }

    fun toggle(context: Context): ToggleResult =
        setEnabled(context, !isEnabled(context))

    fun setUsbDebugging(context: Context, enabled: Boolean): ToggleResult =
        writeGlobalInt(
            context = context,
            key = Settings.Global.ADB_ENABLED,
            value = if (enabled) 1 else 0,
            enabled = enabled,
            successMsg = if (enabled) "USB Debugging ON" else "USB Debugging OFF",
            sync = true
        )

    fun setStayAwake(context: Context, enabled: Boolean): ToggleResult =
        writeGlobalInt(
            context = context,
            key = Settings.Global.STAY_ON_WHILE_PLUGGED_IN,
            value = if (enabled) STAY_AWAKE_ALL_PLUGGED else 0,
            enabled = enabled,
            successMsg = if (enabled) "Stay Awake ON" else "Stay Awake OFF",
            sync = false
        )

    fun setAnimatorScale(context: Context, scale: Float): ToggleResult {
        if (!hasPermission(context)) {
            return ToggleResult.Failure(
                reason = "Missing WRITE_SECURE_SETTINGS. Run the ADB grant command first.",
                missingPermission = true
            )
        }
        return try {
            val wrote = Settings.Global.putFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                scale
            )
            if (!wrote) {
                ToggleResult.Failure("ROM blocked write to animator duration scale.")
            } else {
                ToggleResult.Success(enabled = scale != 0f, message = "Animator scale: ${formatScale(scale)}")
            }
        } catch (e: SecurityException) {
            ToggleResult.Failure(
                reason = e.message ?: "Permission revoked or blocked by ROM.",
                missingPermission = true
            )
        } catch (e: Exception) {
            ToggleResult.Failure(e.message ?: "Failed to update animator scale.")
        }
    }

    fun setShowTaps(context: Context, enabled: Boolean): ToggleResult {
        return try {
            val wrote = Settings.System.putInt(
                context.contentResolver,
                "show_touches",
                if (enabled) 1 else 0
            )
            if (!wrote) {
                ToggleResult.Failure(
                    reason = "Allow Modify System Settings to toggle Show Taps.",
                    needsWriteSettings = true
                )
            } else {
                ToggleResult.Success(
                    enabled = enabled,
                    message = if (enabled) "Show Taps ON" else "Show Taps OFF"
                )
            }
        } catch (_: SecurityException) {
            ToggleResult.Failure(
                reason = "Allow Modify System Settings to toggle Show Taps.",
                needsWriteSettings = true
            )
        } catch (e: Exception) {
            ToggleResult.Failure(e.message ?: "Failed to update Show Taps.")
        }
    }

    fun formatScale(scale: Float): String = when {
        scale <= 0.01f -> "0x"
        scale in 0.45f..0.55f -> "0.5x"
        scale in 0.95f..1.05f -> "1.0x"
        else -> "${scale}x"
    }

    fun openDeveloperSettings(context: Context): Boolean =
        startSafe(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))

    fun openWirelessDebugging(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wireless = Intent(ACTION_WIRELESS_DEBUGGING_SETTINGS)
            if (startSafe(context, wireless)) return true
        }
        return openDeveloperSettings(context)
    }

    fun openWriteSettingsAccess(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        return startSafe(context, intent)
    }

    fun openShizuku(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        return startSafe(context, intent)
    }

    fun syncSurfaces(context: Context) {
        DevModeWidget.updateAll(context)
        TileService.requestListeningState(
            context,
            ComponentName(context, DevModeTileService::class.java)
        )
    }

    private fun writeGlobalInt(
        context: Context,
        key: String,
        value: Int,
        enabled: Boolean,
        successMsg: String,
        sync: Boolean
    ): ToggleResult {
        if (!hasPermission(context)) {
            return ToggleResult.Failure(
                reason = "Missing WRITE_SECURE_SETTINGS. Run the ADB grant command first.",
                missingPermission = true
            )
        }
        return try {
            val wrote = Settings.Global.putInt(context.contentResolver, key, value)
            if (!wrote) {
                ToggleResult.Failure("ROM blocked write to $key.")
            } else {
                if (sync) syncSurfaces(context)
                ToggleResult.Success(enabled = enabled, message = successMsg)
            }
        } catch (e: SecurityException) {
            ToggleResult.Failure(
                reason = e.message ?: "Permission revoked or blocked by ROM.",
                missingPermission = true
            )
        } catch (e: Exception) {
            ToggleResult.Failure(e.message ?: "Failed to update $key.")
        }
    }

    private fun startSafe(context: Context, intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
