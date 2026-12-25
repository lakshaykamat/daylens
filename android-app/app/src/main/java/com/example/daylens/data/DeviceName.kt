package com.example.daylens.data

import android.content.Context
import android.os.Build
import android.provider.Settings as AndroidSettings

const val MAX_DEVICE_NAME_LENGTH = 255

fun defaultDeviceName(context: Context): String {
    val systemName = runCatching {
        AndroidSettings.Global.getString(context.contentResolver, "device_name")
    }.getOrNull()
    return systemName?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_DEVICE_NAME_LENGTH)
        ?: Build.MODEL?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_DEVICE_NAME_LENGTH)
        ?: "Android device"
}
