package com.akylas.enforcedoze.ui.screens.settings

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Confirmation dialog before resetting EnforceDoze state and restoring device defaults. */
@Composable
internal fun ResetConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Reset EnforceDoze?", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Text(
                "This stops the background service, re-enables all sensors, resets Android's Doze state cleanly, clears saved stats, and re-applies recommended defaults for your device."
            )
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = CircleShape) {
                Text("Reset", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Cancel")
            }
        },
    )
}
