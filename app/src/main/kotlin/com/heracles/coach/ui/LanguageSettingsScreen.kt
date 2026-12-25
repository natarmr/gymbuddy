package com.heracles.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
@Composable
fun LanguageSettingsScreen(
    repository: SettingsRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var language by remember { mutableStateOf("en-IN") }
    var voice by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val loaded = repository.load()
        language = loaded.language
        voice = loaded.sarvamVoice
    }

    fun save(lang: String, v: String) {
        val current = repository.load()
        repository.save(current.copy(language = lang, sarvamVoice = v))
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
            Spacer(Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                item {
                    Text("Speech language", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Spacer(Modifier.height(4.dp))
                }
                items(SarvamLanguages.ALL, key = { it.code }) { lang ->
                    val selected = lang.code == language
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) colors.primaryContainer else colors.surfaceContainerLow,
                                RoundedCornerShape(12.dp),
                            )
                            .then(
                                if (selected) Modifier
                                else Modifier.border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp)),
                            )
                            .clickable {
                                language = lang.code
                                save(lang.code, voice)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("${lang.name} · ${lang.nativeName}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                            Text(lang.code, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        }
                        if (selected) Text("✓", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                    }
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    Text("Voice", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Choose a Bulbul voice tag or paste a custom tag from your Sarvam voice document.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                items(SarvamLanguages.VOICE_PRESETS.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { tag ->
                            val selected = tag == voice
                            Text(
                                if (tag.isEmpty()) "Default" else tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.onPrimary else colors.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (selected) colors.primary else colors.surfaceContainerLow,
                                        RoundedCornerShape(999.dp),
                                    )
                                    .then(
                                        if (selected) Modifier
                                        else Modifier.border(1.dp, colors.outlineVariant, RoundedCornerShape(999.dp)),
                                    )
                                    .clickable {
                                        voice = tag
                                        save(language, tag)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = voice,
                        onValueChange = { v ->
                            voice = v
                            save(language, v)
                        },
                        label = { Text("Custom voice tag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
