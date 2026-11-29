package com.example.mobile_project.audio

/** Semantic cues; resource names and playback belong to AndroidGameAudio. */
enum class GameSound { TAP, SELECT, POP, COMPLETE, SUCCESS, CELEBRATE, FAILURE, DENIED, NOTICE, DAY_END }

fun interface GameAudio {
    fun play(sound: GameSound)
}
