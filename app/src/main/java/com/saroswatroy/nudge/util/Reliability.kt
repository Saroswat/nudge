package com.saroswatroy.nudge.util

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Many Android phones pause background apps to save battery, which can delay
 * or swallow reminders. These helpers detect that and send people to the fix.
 */
object Reliability {
    private val aggressiveMakers = setOf(
        "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "vivo", "iqoo",
        "oneplus", "samsung", "meizu", "asus", "tecno", "infinix", "itel", "lenovo", "zte", "nubia",
    )

    fun isAggressiveMaker(): Boolean =
        Build.MANUFACTURER.lowercase() in aggressiveMakers || Build.BRAND.lowercase() in aggressiveMakers

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) ?: true

    fun exactAlarmsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: true
    }

    /** App info is where every maker puts the per-app battery setting. */
    fun openAppBatterySettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure { openAppBatterySettings(context) }
    }

    /** Plain-language name for the setting on this phone. */
    fun batteryHint(): String = when (Build.MANUFACTURER.lowercase()) {
        "samsung" -> "Battery → Unrestricted"
        "xiaomi", "redmi", "poco" -> "Battery saver → No restrictions, and turn on Autostart"
        "huawei", "honor" -> "Battery → App launch → Manage manually (allow all)"
        "oppo", "realme", "oneplus" -> "Battery usage → Allow background activity"
        "vivo", "iqoo" -> "Battery → Allow high background power use"
        else -> "Battery → Unrestricted"
    }
}
