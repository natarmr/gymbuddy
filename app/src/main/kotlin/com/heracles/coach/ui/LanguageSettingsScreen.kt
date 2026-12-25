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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.heracles.coach.data.settings.SarvamLanguages
import com.heracles.coach.data.settings.SettingsRepository

/** Language & voice page opened from the Welcome screen's top-right settings button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsScreen(
    repository: SettingsRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var language by remember { mutableStateOf("en-IN") }
    var voice by remember { mutableStateOf("") }
    var langExpanded by remember { mutableStateOf(false) }
    var voiceExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val loaded = repository.load()
        language = loaded.language
        voice = loaded.sarvamVoice
    }

    fun save(lang: String, v: String) {
        val current = repository.load()
        repository.save(current.copy(language = lang, sarvamVoice = v))
    }

    val selectedLanguage = SarvamLanguages.ALL.firstOrNull { it.code == language }
    val voiceOptions = remember(voice) {
        (SarvamLanguages.VOICE_PRESETS + voice).filter { it.isNotBlank() }.distinct()
    }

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
            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = langExpanded,
                    onExpandedChange = { langExpanded = it },
                ) {
                    OutlinedTextField(
                        value = selectedLanguage?.let { "${it.name} · ${it.nativeName} (${it.code})" } ?: language,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Speech language") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    )
                    ExposedDropdownMenu(
                        expanded = langExpanded,
                        onDismissRequest = { langExpanded = false },
                    ) {
                        SarvamLanguages.ALL.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text("${lang.name} · ${lang.nativeName} (${lang.code})") },
                                onClick = {
                                    language = lang.code
                                    save(lang.code, voice)
                                    langExpanded = false
                                },
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = voiceExpanded,
                    onExpandedChange = { voiceExpanded = it },
                ) {
                    OutlinedTextField(
                        value = if (voice.isBlank()) "Default voice" else voice,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Voice") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    )
                    ExposedDropdownMenu(
                        expanded = voiceExpanded,
                        onDismissRequest = { voiceExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Default voice") },
                            onClick = {
                                voice = ""
                                save(language, "")
                                voiceExpanded = false
                            },
                        )
                        voiceOptions.forEach { tag ->
                            DropdownMenuItem(
                                text = { Text(tag) },
                                onClick = {
                                    voice = tag
                                    save(language, tag)
                                    voiceExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = voice,
                    onValueChange = { v ->
                        voice = v
                        save(language, v)
                    },
                    label = { Text("Custom voice tag (from Sarvam beta doc)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
