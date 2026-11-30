package com.vitalwatch.app.ble

/*
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
*/
import android.content.Context

object BlePermissions {
    fun requiredPermissions(): Array<String> = emptyArray()

    /*
    fun requiredPermissionsOriginal(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    */

    fun areGranted(context: Context): Boolean = true

    /*
    fun areGrantedOriginal(context: Context): Boolean =
        requiredPermissionsOriginal().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    */
}
