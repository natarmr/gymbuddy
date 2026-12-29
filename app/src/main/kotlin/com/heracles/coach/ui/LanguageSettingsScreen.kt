package com.heracles.coach.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.heracles.coach.core.feedback.CueCatalog
import com.heracles.coach.core.model.CueId
import com.heracles.coach.data.settings.SarvamLanguages
import com.heracles.coach.data.settings.SarvamModel
import com.heracles.coach.data.settings.SettingsRepository
import com.heracles.coach.data.voice.CachedVoiceSpeaker
import com.heracles.coach.data.voice.SarvamVoiceCatalog
import com.heracles.coach.data.voice.SpeakerId
import com.heracles.coach.data.voice.VoiceSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Language & voice page opened from the Welcome screen's top-right settings button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsScreen(
    repository: SettingsRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var language by remember { mutableStateOf("en-IN") }
    var voice by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(SarvamModel.BULBUL_V4_PRO) }
    var availableVoices by remember { mutableStateOf(emptyList<String>()) }
    var langExpanded by remember { mutableStateOf(false) }
    var voiceExpanded by remember { mutableStateOf(false) }
    var modelExpanded by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var initialized by remember { mutableStateOf(false) }
    var voicesLoading by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    val testPlayer = remember { arrayOfNulls<CachedVoiceSpeaker>(1) }
    var testJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(Unit) { onDispose { testJob?.cancel(); testPlayer[0]?.close() } }

    LaunchedEffect(Unit) {
        val loaded = repository.load()
        language = loaded.language
        voice = loaded.sarvamVoice
        model = loaded.sarvamModel
        initialized = true
    }

    LaunchedEffect(model, initialized) {
        if (!initialized) return@LaunchedEffect
        availableVoices = emptyList()
        voicesLoading = true
        availableVoices = withContext(Dispatchers.IO) {
            SarvamVoiceCatalog.fetchSpeakers(repository.load().sarvamApiKey, model.wire)
        }
        voicesLoading = false
    }

    fun save(lang: String, v: String, m: SarvamModel) {
        testJob?.cancel()
        testPlayer[0]?.close()
        testPlayer[0] = null
        testing = false
        val current = repository.load()
        repository.save(current.copy(language = lang, sarvamVoice = v, sarvamModel = m))
    }

    val selectedLanguage = SarvamLanguages.ALL.firstOrNull { it.code == language }
    val voiceOptions = availableVoices
    val incompatibleVoice = voice.isNotBlank() && voice !in availableVoices

    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Language & voice", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
                    Text("Applies across Trainer and Spotter", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ExposedDropdownMenuBox(expanded = langExpanded, onExpandedChange = { langExpanded = it }) {
                    OutlinedTextField(
                        value = selectedLanguage?.let { "${it.name} · ${it.nativeName} (${it.code})" } ?: language,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Speech language") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = langExpanded, onDismissRequest = { langExpanded = false }) {
                        SarvamLanguages.ALL.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text("${lang.name} · ${lang.nativeName} (${lang.code})") },
                                onClick = {
                                    language = lang.code
                                    save(lang.code, voice, model)
                                    testResult = ""
                                    langExpanded = false
                                },
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = modelExpanded, onExpandedChange = { modelExpanded = it }) {
                    OutlinedTextField(
                        value = model.wire,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Bulbul model") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = modelExpanded, onDismissRequest = { modelExpanded = false }) {
                        SarvamModel.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.wire) },
                                onClick = {
                                    model = m
                                    voice = ""
                                    save(language, "", m)
                                    testResult = ""
                                    modelExpanded = false
                                },
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = voiceExpanded, onExpandedChange = { voiceExpanded = it }) {
                    OutlinedTextField(
                        value = if (voice.isBlank()) "Default voice" else voice,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (voicesLoading) "Loading voices…" else "Voice · ${availableVoices.size} available") },
                        isError = !voicesLoading && incompatibleVoice,
                        supportingText = {
                            if (!voicesLoading && incompatibleVoice) Text("This voice is not verified for ${model.wire}. Choose Default voice or a voice from the list.")
                            else if (!voicesLoading && availableVoices.isEmpty()) Text("Voice list unavailable. You can still test the model default.")
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = voiceExpanded, onDismissRequest = { voiceExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Default voice") },
                            onClick = {
                                voice = ""
                                save(language, "", model)
                                testResult = ""
                                voiceExpanded = false
                            },
                        )
                        voiceOptions.take(250).forEach { tag ->
                            DropdownMenuItem(
                                text = { Text(tag) },
                                onClick = {
                                    voice = tag
                                    save(language, tag, model)
                                    testResult = ""
                                    voiceExpanded = false
                                },
                            )
                        }
                    }
                }

                Button(
                    enabled = initialized && !testing && !voicesLoading && !incompatibleVoice,
                    onClick = {
                        testing = true
                        testResult = "Preparing voice…"
                        testJob = scope.launch {
                            testPlayer[0]?.close()
                            val chosen = repository.load()
                            val speaker = CachedVoiceSpeaker(context, chosen)
                            testPlayer[0] = speaker
                            val phrase = CueCatalog.text(CueId.CORRECT, chosen.language)
                            try {
                                val source = withContext(Dispatchers.IO) {
                                    speaker.speakText(phrase, chosen.language, SpeakerId(chosen.sarvamVoice))
                                }
                                testResult = when (source) {
                                    VoiceSource.CACHED_SARVAM -> "Playing Sarvam voice (${chosen.sarvamVoice.ifBlank { "model default" }})."
                                    VoiceSource.ANDROID_TTS -> "Using Android voice. ${speaker.lastTtsError.take(200)}"
                                    else -> "Voice is disabled in settings. Enable speech to test it."
                                }
                            } finally { testing = false }
                            // Keep the player alive until the next test or until this screen closes.
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                ) { Text(if (testing) "Preparing…" else "Test voice") }

                if (testResult.isNotBlank()) {
                    Text(testResult, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Powered by Sarvam",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
