package com.chathala.hala.feature.profile.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S

/** رمز الخادم (409): لم تُرفع الصورة بعد، ويُنتظر قرار صاحبها. */
const val NUDITY_WARNING_CODE = "IMAGE_NUDITY_WARNING"

/** اشتباه عُري في صورة الملف: «تراجع» أو «متأكد» — التأكيد يعيد رفع الصورة نفسها وتُسجَّل للمشرف. */
@Composable
fun NudityWarningDialog(onBack: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onBack,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(S.get(R.string.nudity_warning_title)) },
        text = { Text(S.get(R.string.nudity_warning_body)) },
        confirmButton = {
            TextButton(onClick = onBack) { Text(S.get(R.string.nudity_warning_back), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onConfirm) {
                Text(S.get(R.string.nudity_warning_sure), color = MaterialTheme.colorScheme.error)
            }
        }
    )
}
