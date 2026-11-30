package com.vitalwatch.app.presentation.permissions

/*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.ui.platform.LocalContext
import com.vitalwatch.app.ble.BlePermissions
*/
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

@Composable
fun rememberBlePermissionRequester(
    onGranted: () -> Unit,
    onDenied: () -> Unit
): () -> Unit {
    val currentOnGranted = rememberUpdatedState(onGranted)
    // Bluetooth temporarily cut off - immediately return callback that invokes onGranted
    return remember {
        {
            currentOnGranted.value()
        }
    }

    /*
    val context = LocalContext.current
    val currentOnDenied = rememberUpdatedState(onDenied)
    val permissions = remember { BlePermissions.requiredPermissions() }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (BlePermissions.areGranted(context)) {
            currentOnGranted.value()
        } else {
            currentOnDenied.value()
        }
    }

    return remember(context, launcher, permissions) {
        {
            if (BlePermissions.areGranted(context)) {
                currentOnGranted.value()
            } else {
                launcher.launch(permissions)
            }
        }
    }
    */
}
