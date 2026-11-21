package com.safeguard.app.data.local.security

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.safeguard.app.R

enum class BrandType {
    XIAOMI,
    OPPO,
    VIVO,
    SAMSUNG,
    GENERIC
}

object BrandHelper {

    fun getDeviceBrand(): BrandType {
        val manufacturer = Build.MANUFACTURER.lowercase()
        return when {
            manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") -> BrandType.XIAOMI
            manufacturer.contains("oppo") || manufacturer.contains("realme") || manufacturer.contains("oneplus") -> BrandType.OPPO
            manufacturer.contains("vivo") || manufacturer.contains("iqoo") -> BrandType.VIVO
            manufacturer.contains("samsung") -> BrandType.SAMSUNG
            else -> BrandType.GENERIC
        }
    }

    fun getBrandName(): String {
        return Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    }

    fun getBrandTipsResId(brandType: BrandType): Int {
        return when (brandType) {
            BrandType.XIAOMI -> R.string.brand_xiaomi_tips
            BrandType.OPPO -> R.string.brand_oppo_tips
            BrandType.VIVO -> R.string.brand_vivo_tips
            BrandType.SAMSUNG -> R.string.brand_samsung_tips
            BrandType.GENERIC -> R.string.brand_generic_tips
        }
    }

    fun getBrandSettingsIntent(context: Context): Intent {
        val brand = getDeviceBrand()
        val intentList = when (brand) {
            BrandType.XIAOMI -> listOf(
                Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT)
            )
            BrandType.OPPO -> listOf(
                Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
                Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity")),
                Intent().setComponent(ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"))
            )
            BrandType.VIVO -> listOf(
                Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")),
                Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"))
            )
            BrandType.SAMSUNG -> listOf(
                Intent().setComponent(ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")),
                Intent().setComponent(ComponentName("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity"))
            )
            BrandType.GENERIC -> emptyList()
        }

        for (intent in intentList) {
            if (context.packageManager.resolveActivity(intent, 0) != null) {
                return intent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            }
        }

        // Fallback: standard application details
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
