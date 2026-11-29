package com.example.mobile_project.audio

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

// Previews do not instantiate Android players or acquire audio focus.
val LocalGameAudio = staticCompositionLocalOf<GameAudio> { GameAudio { } }

@Composable
fun soundClick(onClick: () -> Unit, sound: GameSound = GameSound.TAP): () -> Unit {
    val audio = LocalGameAudio.current
    return { audio.play(sound); onClick() }
}

/** Keep the original disabled semantics/action while giving touch users a denied cue. */
fun Modifier.deniedSoundWhenDisabled(enabled: Boolean): Modifier = composed {
    val audio = LocalGameAudio.current
    if (enabled) this else pointerInput(audio) {
        detectTapGestures { audio.play(GameSound.DENIED) }
    }
}

@Composable
fun AudioSettingsDialog(audio: AndroidGameAudio, onDismiss: () -> Unit) {
    val value = audio.settings
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("소리 설정") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("배경음악")
                    Switch(value.musicEnabled, { audio.updateSettings(value.copy(musicEnabled = it)) })
                }
                Text("배경음악 음량 ${(value.musicVolume * 100).toInt()}%")
                Slider(value.musicVolume, { audio.updateSettings(value.copy(musicVolume = it)) },
                    enabled = value.musicEnabled)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("효과음")
                    Switch(value.effectsEnabled, { audio.updateSettings(value.copy(effectsEnabled = it)) })
                }
                Text("효과음 음량 ${(value.effectsVolume * 100).toInt()}%")
                Slider(value.effectsVolume, { audio.updateSettings(value.copy(effectsVolume = it)) },
                    enabled = value.effectsEnabled)
                TextButton(onClick = { audio.play(GameSound.NOTICE) },
                    enabled = value.effectsEnabled && value.effectsVolume > 0f) { Text("효과음 들어보기") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("완료") } }
    )
}
