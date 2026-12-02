package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PendingExportConfirmation
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun ExportPreviewConfirmDialog(
    pending: PendingExportConfirmation,
    isRtl: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val titleText = if (isRtl) "تأكيد معاينة التصدير" else "Confirm Export Preview"
    val projectLabel = if (isRtl) "المشروع" else "Project"
    val formatLabel = if (isRtl) "الصيغة" else "Format"
    val urlLabel = if (isRtl) "الرابط" else "URL"
    val sizeLabel = if (isRtl) "حجم index.html" else "index.html Size"
    val bytesUnit = if (isRtl) "بايت" else "bytes"
    val shaLabel = "SHA-256"
    val snippetLabel = if (isRtl) "معاينة أول 80 حرفاً" else "First 80 chars preview"
    val confirmLabel = if (isRtl) "تأكيد التصدير" else "Confirm Export"
    val cancelLabel = if (isRtl) "إلغاء" else "Cancel"

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "$projectLabel: ${pending.projectName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$formatLabel: ${pending.formatLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                if (pending.isUrlMode) {
                    Text(
                        text = "$urlLabel: ${pending.sourceUrl}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "$sizeLabel: ${pending.entryHtmlSizeBytes} $bytesUnit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$shaLabel: ${pending.entryHtmlSha256.take(16)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = snippetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = pending.entryHtmlPreview80,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_export_preview_button"),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_export_preview_button"),
            ) {
                Text(cancelLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
