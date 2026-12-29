package com.heracles.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.heracles.coach.BuildConfig
import com.heracles.coach.data.settings.SarvamMode
import com.heracles.coach.data.settings.SettingsRepository

@Composable
fun SettingsScreen(
    repository: SettingsRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var apiKey by remember(repository) { mutableStateOf("") }
    var endpoint by remember { mutableStateOf(BuildConfig.SARVAM_VERIFIER_ENDPOINT) }
    var model by remember { mutableStateOf(BuildConfig.SARVAM_VERIFIER_MODEL) }
    var enabled by remember { mutableStateOf(true) }
    var pace by remember { mutableStateOf("1.25") }
    var successVoiceTag by remember { mutableStateOf("") }
    var correctionVoiceTag by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var keyPresent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val loaded = repository.load()
        apiKey = ""
        endpoint = loaded.cloudVerifierEndpoint
        model = loaded.cloudVerifierModel
        enabled = loaded.cloudVerificationEnabled
        pace = loaded.speechPace.toString()
        successVoiceTag = loaded.successVoiceTag
        correctionVoiceTag = loaded.correctionVoiceTag
        keyPresent = loaded.sarvamApiKey.isNotBlank()
    }

    Box(modifier = modifier.fillMaxSize().background(colors.surface)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(bottom = 96.dp, start = 20.dp, end = 20.dp, top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Settings", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
            Text(
                "Sarvam (Bulbul v4 Pro TTS + cloud verification). Key is stored encrypted on-device only — never in logs or diagnostics.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cloud verification", modifier = Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it; saved = false },
                label = { Text(if (keyPresent) "Sarvam API key (saved ●●●● — re-enter to update)" else "Sarvam API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it; saved = false },
                label = { Text("Verifier endpoint") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it; saved = false },
                label = { Text("Verifier model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = pace,
                onValueChange = { pace = it; saved = false },
                label = { Text("Speech pace (1.25 recommended for workouts)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = successVoiceTag,
                onValueChange = { successVoiceTag = it; saved = false },
                label = { Text("Bulbul v4 Pro voice tag — success") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = correctionVoiceTag,
                onValueChange = { correctionVoiceTag = it; saved = false },
                label = { Text("Bulbul v4 Pro voice tag — correction") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val current = repository.load()
                    repository.save(
                        current.copy(
                            sarvamApiKey = if (apiKey.isBlank()) current.sarvamApiKey else apiKey,
                            cloudVerificationEnabled = enabled,
                            cloudVerifierEndpoint = endpoint,
                            cloudVerifierModel = model,
                            sarvamMode = SarvamMode.LIVE_FALLBACK,
                            speechPace = pace.toDoubleOrNull()?.coerceIn(0.8, 1.6) ?: 1.25,
                            successVoiceTag = successVoiceTag,
                            correctionVoiceTag = correctionVoiceTag,
                        )
                    )
                    keyPresent = repository.load().sarvamApiKey.isNotBlank()
                    saved = true
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Save settings")
            }
            if (saved) Text("Saved.", style = MaterialTheme.typography.bodyMedium, color = colors.primary)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) { Text("Back") }
        }
        BottomNavBar(activeTab = HomeTab.PROGRESS, onTabChange = { _ -> }, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
