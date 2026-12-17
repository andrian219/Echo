package com.music.bitchord.ui

import android.widget.Toast
import com.music.bitchord.ui.components.SpotifyConfirmSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.music.bitchord.R
import com.music.bitchord.data.UpdateChecker
import kotlinx.coroutines.launch

/**
 * The once-a-day automatic update check, and its dialog when a newer
 * official release exists. Silent in every other case.
 */
@Composable
fun UpdatePrompt() {
    val context = LocalContext.current
    var update by remember { mutableStateOf<UpdateChecker.Update?>(null) }
    LaunchedEffect(Unit) {
        val result = UpdateChecker.check(context)
        if (result is UpdateChecker.Result.Available) update = result.update
    }
    update?.let { available ->
        UpdateDialog(available) { update = null }
    }
}

/** "Echo x.y.z tersedia" with a download button that ends in the installer. */
@Composable
fun UpdateDialog(update: UpdateChecker.Update, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Int?>(null) }
    SpotifyConfirmSheet(
        onDismissRequest = { if (progress == null) onDismiss() },
        title = { Text(stringResource(R.string.update_available_title, update.version)) },
        text = {
            Text(
                if (progress == null) {
                    stringResource(R.string.update_available_message)
                } else {
                    stringResource(R.string.update_downloading, progress ?: 0)
                },
            )
        },
        confirmButton = {
            TextButton(
                enabled = progress == null,
                onClick = {
                    if (!UpdateChecker.canInstall(context)) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.update_allow_install),
                            Toast.LENGTH_LONG,
                        ).show()
                        context.startActivity(UpdateChecker.installPermissionIntent(context))
                        return@TextButton
                    }
                    progress = 0
                    scope.launch {
                        val apk = UpdateChecker.download(context, update) { progress = it }
                        progress = null
                        if (apk != null) {
                            onDismiss()
                            UpdateChecker.install(context, apk)
                        } else {
                            Toast.makeText(
                                context,
                                context.getString(R.string.update_download_failed),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.download))
            }
        },
        dismissButton = {
            TextButton(enabled = progress == null, onClick = onDismiss) {
                Text(stringResource(R.string.later))
            }
        },
    )
}
