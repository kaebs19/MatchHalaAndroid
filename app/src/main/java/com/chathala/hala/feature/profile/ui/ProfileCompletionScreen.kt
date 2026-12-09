package com.chathala.hala.feature.profile.ui

import com.chathala.hala.core.i18n.S

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chathala.hala.feature.profile.ui.components.AvatarPicker
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chathala.hala.R
import com.chathala.hala.core.data.Country
import com.chathala.hala.core.util.Validators
import com.chathala.hala.feature.profile.ui.components.BirthDateField
import com.chathala.hala.feature.profile.ui.components.CountryField
import com.chathala.hala.feature.profile.ui.components.GenderSelector
import com.chathala.hala.feature.profile.ui.components.InterestsChipGrid
import com.chathala.hala.ui.components.AuthScaffold
import com.chathala.hala.ui.components.FormError
import com.chathala.hala.ui.components.HalaPrimaryButton
import java.util.Date

@Composable
fun ProfileCompletionScreen(
    onDone: () -> Unit,
    viewModel: ProfileCompletionViewModel = viewModel(factory = ProfileCompletionViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = context.applicationContext as com.chathala.hala.HalaApp
    val currentUser by app.userRepository.currentUser.collectAsStateWithLifecycle(initialValue = null)
    // صورة قادمة من مزوّد الدخول (Google/Apple) — تُعرض مسبقاً حتى يغيّرها المستخدم.
    val existingImageUrl = currentUser?.profileImage?.takeIf { it.isNotBlank() }

    var selectedAvatar by remember { mutableStateOf<String?>(null) }
    var uploadedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var birthDate by remember { mutableStateOf<Date?>(null) }
    var gender by remember { mutableStateOf<String?>(null) }
    var country by remember { mutableStateOf<Country?>(null) }
    var interests by remember { mutableStateOf(setOf<String>()) }

    var birthError by remember { mutableStateOf<String?>(null) }
    var genderError by remember { mutableStateOf<String?>(null) }
    var countryError by remember { mutableStateOf<String?>(null) }
    var interestsError by remember { mutableStateOf<String?>(null) }

    val errGender = S.get(R.string.err_gender_required)
    val errCountry = S.get(R.string.err_country_required)
    val errInterests = S.get(R.string.err_interests_required)

    LaunchedEffect(state.saved) {
        if (state.saved) {
            onDone()
            viewModel.clearSaved()
        }
    }

    AuthScaffold(
        title = S.get(R.string.profile_title),
        subtitle = S.get(R.string.profile_subtitle)
    ) {
        SectionLabel(S.get(R.string.avatar_section_title))
        Text(
            text = S.get(R.string.avatar_section_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        AvatarPicker(
            selectedAvatar = selectedAvatar,
            uploadedUri = uploadedUri,
            onSelectAvatar = { selectedAvatar = it; uploadedUri = null },
            onUploadImage = { uploadedUri = it; selectedAvatar = null },
            existingImageUrl = existingImageUrl
        )
        if (existingImageUrl != null && selectedAvatar == null && uploadedUri == null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = S.get(R.string.profile_prefill_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel(S.get(R.string.field_birthdate))
        BirthDateField(
            selected = birthDate,
            onSelect = { birthDate = it; birthError = null },
            isError = birthError != null,
            errorMessage = birthError
        )

        Spacer(Modifier.height(18.dp))
        SectionLabel(S.get(R.string.field_gender))
        GenderSelector(
            selected = gender,
            onSelect = { gender = it; genderError = null }
        )
        if (genderError != null) FormError(genderError)

        Spacer(Modifier.height(18.dp))
        SectionLabel(S.get(R.string.field_country))
        CountryField(
            selected = country,
            onSelect = { country = it; countryError = null },
            isError = countryError != null,
            errorMessage = countryError
        )

        Spacer(Modifier.height(18.dp))
        SectionLabel(S.get(R.string.field_interests))
        Text(
            text = S.get(R.string.interests_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        when {
            state.interestsLoading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp
                    )
                }
            }
            state.interestsError != null -> {
                com.chathala.hala.ui.components.ErrorState(
                    message = state.interestsError ?: S.get(R.string.err_generic),
                    onRetry = { viewModel.loadInterests() }
                )
            }
            else -> {
                InterestsChipGrid(
                    items = state.interests,
                    selectedKeys = interests,
                    onToggle = { key ->
                        interests = if (key in interests) interests - key
                        else interests + key
                        interestsError = null
                    }
                )
                if (interestsError != null) FormError(interestsError)
            }
        }

        val save: (Boolean) -> Unit = { nudityConfirmed ->
            viewModel.save(
                context = context,
                birthDate = birthDate!!,
                gender = gender!!,
                country = country!!.code,
                interestKeys = interests.toList(),
                defaultAvatar = selectedAvatar,
                uploadUri = uploadedUri,
                nudityConfirmed = nudityConfirmed
            )
        }
        if (state.nudityWarning) {
            com.chathala.hala.feature.profile.ui.components.NudityWarningDialog(
                onBack = viewModel::dismissNudityWarning,
                onConfirm = { save(true) }
            )
        }
        FormError(state.saveError)

        Spacer(Modifier.height(32.dp))

        HalaPrimaryButton(
            text = S.get(R.string.btn_save_continue),
            loading = state.saving,
            onClick = {
                birthError = Validators.birthDate(birthDate)
                genderError = if (gender == null) errGender else null
                countryError = if (country == null) errCountry else null
                interestsError = if (interests.isEmpty()) errInterests else null

                if (birthError == null && genderError == null && countryError == null && interestsError == null) {
                    save(false)
                }
            }
        )

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}
