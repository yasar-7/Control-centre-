package com.example.system

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.PermissionItemStatus

object PermissionIds {
    const val OVERLAY = "overlay"
    const val USAGE_ACCESS = "usage_access"
    const val NOTIFICATION_LISTENER = "notification_listener"
    const val WRITE_SETTINGS = "write_settings"
    const val DND_ACCESS = "dnd_access"
    const val POST_NOTIFICATIONS = "post_notifications"
    const val BLUETOOTH_CONNECT = "bluetooth_connect"
}

class PermissionManager(private val context: Context) {

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationListenerPermission(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(
            context.packageName,
            "com.example.service.SonicNotificationListenerService"
        ).flattenToString()
        return enabled.split(':').any {
            it.equals(expected, ignoreCase = true) || it.contains(context.packageName)
        }
    }

    fun hasWriteSettingsPermission(): Boolean = Settings.System.canWrite(context)

    fun hasDndPolicyPermission(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun hasPostNotificationsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun getAllStatuses(): List<PermissionItemStatus> = listOf(
        PermissionItemStatus(
            id = PermissionIds.OVERLAY,
            title = context.getString(R.string.permission_overlay_title),
            description = context.getString(R.string.permission_overlay_desc),
            isGranted = hasOverlayPermission()
        ),
        PermissionItemStatus(
            id = PermissionIds.USAGE_ACCESS,
            title = context.getString(R.string.permission_usage_title),
            description = context.getString(R.string.permission_usage_desc),
            isGranted = hasUsageStatsPermission()
        ),
        PermissionItemStatus(
            id = PermissionIds.NOTIFICATION_LISTENER,
            title = context.getString(R.string.permission_notifications_title),
            description = context.getString(R.string.permission_notifications_desc),
            isGranted = hasNotificationListenerPermission()
        ),
        PermissionItemStatus(
            id = PermissionIds.WRITE_SETTINGS,
            title = context.getString(R.string.permission_write_settings_title),
            description = context.getString(R.string.permission_write_settings_desc),
            isGranted = hasWriteSettingsPermission()
        ),
        PermissionItemStatus(
            id = PermissionIds.DND_ACCESS,
            title = context.getString(R.string.permission_dnd_title),
            description = context.getString(R.string.permission_dnd_desc),
            isGranted = hasDndPolicyPermission()
        ),
        PermissionItemStatus(
            id = PermissionIds.POST_NOTIFICATIONS,
            title = context.getString(R.string.permission_post_notifications_title),
            description = context.getString(R.string.permission_post_notifications_desc),
            isGranted = hasPostNotificationsPermission(),
            isOptional = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ),
        PermissionItemStatus(
            id = PermissionIds.BLUETOOTH_CONNECT,
            title = context.getString(R.string.permission_bluetooth_title),
            description = context.getString(R.string.permission_bluetooth_desc),
            isGranted = hasBluetoothConnectPermission(),
            isOptional = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        )
    )

    fun createSettingsIntent(permissionId: String): Intent? {
        val intent = when (permissionId) {
            PermissionIds.OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            PermissionIds.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            PermissionIds.NOTIFICATION_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            PermissionIds.WRITE_SETTINGS -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            PermissionIds.DND_ACCESS -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            PermissionIds.POST_NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            PermissionIds.BLUETOOTH_CONNECT -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            else -> null
        }
        return intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun openPermissionSettings(permissionId: String): Boolean {
        val intent = createSettingsIntent(permissionId) ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    fun createMediaProjectionIntent(): Intent? {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        return mpm?.createScreenCaptureIntent()
    }
}
