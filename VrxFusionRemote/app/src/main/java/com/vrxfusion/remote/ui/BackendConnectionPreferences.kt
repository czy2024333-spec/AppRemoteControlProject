package com.vrxfusion.remote.ui

import android.content.Context

/** 连接页共用后端地址和公开身份预设，自定义 Token 由 ViewModel 在内存中管理。 */
internal class BackendConnectionPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("backend_connection", Context.MODE_PRIVATE)

    fun readAddress(): String = runCatching {
        val address = preferences.getString("url", null) ?: DEFAULT_ADDRESS
        check(address.isNotBlank())
        address
    }.getOrDefault(DEFAULT_ADDRESS)

    fun saveAddress(address: String) = preferences.edit().putString("url", address.trim()).apply()

    fun preset(): Int = runCatching { preferences.getInt("pilot_preset", 0) }.getOrDefault(0).coerceIn(0, 3)

    fun savePreset(index: Int) = preferences.edit().putInt("pilot_preset", index).apply()

    fun hasConnectedBefore(): Boolean = runCatching { preferences.getBoolean("has_connected_before", false) }.getOrDefault(false)

    fun markConnectedBefore() = preferences.edit().putBoolean("has_connected_before", true).apply()

    private companion object {
        const val DEFAULT_ADDRESS = "http://192.168.1.100:8765"
    }
}
