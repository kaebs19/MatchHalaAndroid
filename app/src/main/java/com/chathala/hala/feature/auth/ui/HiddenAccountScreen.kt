package com.chathala.hala.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SpeakerNotesOff
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chathala.hala.R
import com.chathala.hala.core.i18n.LocaleManager
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.presence.parseServerTime
import com.chathala.hala.feature.auth.data.HiddenAccountInfo
import com.chathala.hala.ui.components.FormError
import com.chathala.hala.ui.components.HalaAsyncImage
import com.chathala.hala.ui.components.HalaPrimaryButton
import java.text.SimpleDateFormat
import java.util.Date

/** دخول لحساب أخفاه صاحبه (403 ACCOUNT_HIDDEN): الحساب وحالته وزرّ إعادته كما كان. */
@Composable
fun HiddenAccountScreen(
    info: HiddenAccountInfo,
    onReactivated: () -> Unit,
    onClose: () -> Unit,
    viewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(state.done) {
        if (state.done) {
            android.widget.Toast.makeText(context, S.get(R.string.hidden_welcome_back), android.widget.Toast.LENGTH_LONG).show()
            viewModel.resetFeedback()
            onReactivated()
        }
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier.size(92.dp).clip(CircleShape).background(muted.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = muted, modifier = Modifier.size(40.dp)) }
        Text(
            S.get(R.string.hidden_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(S.get(R.string.hidden_body), style = MaterialTheme.typography.bodyMedium, color = muted, textAlign = TextAlign.Center)

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HalaAsyncImage(
                        model = info.user?.profileImage,
                        contentDescription = null,
                        fallbackName = info.user?.name,
                        modifier = Modifier.size(56.dp).clip(CircleShape).alpha(0.6f)
                    )
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(
                            info.user?.name.orEmpty(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(S.get(R.string.hidden_status), style = MaterialTheme.typography.labelMedium, color = muted)
                    }
                }
                info.user?.email?.takeIf { it.isNotBlank() }?.let { InfoRow(S.get(R.string.label_email), it) }
                parseServerTime(info.hiddenAt)?.let {
                    InfoRow(S.get(R.string.hidden_since), SimpleDateFormat("d MMMM yyyy", LocaleManager.locale).format(Date(it)))
                }
            }
        }

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Icons.Filled.PersonOff to R.string.hidden_point_profile,
                    Icons.Filled.SearchOff to R.string.hidden_point_discover,
                    Icons.Filled.SpeakerNotesOff to R.string.hidden_point_requests,
                    Icons.Filled.NotificationsOff to R.string.hidden_point_notifications,
                    Icons.Filled.Inbox to R.string.hidden_point_data
                ).forEach { (icon, text) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(12.dp))
                        Text(S.get(text), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                }
            }
        }

        FormError(state.error)
        HalaPrimaryButton(
            text = S.get(R.string.hidden_reactivate),
            loading = state.loading,
            onClick = { viewModel.reactivate(info.reactivationToken) }
        )
        OutlinedButton(onClick = onClose, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) {
            Text(S.get(R.string.action_sign_out))
        }
        Text(S.get(R.string.hidden_delete_hint), style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
    }
}
