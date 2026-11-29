package com.example.mobile_project.audio

import com.example.mobile_project.*

/** Small value snapshot: ticking game timers do not produce new audio events. */
internal data class GameAudioSnapshot(
    val screen: String,
    val newGame: Boolean,
    val resultKey: String?,
    val resultSound: GameSound?,
    val noticeKey: String?,
    val rewardCount: Int,
    val reportKey: String?,
    val quietDay: Boolean
) {
    companion object {
        fun capture(game: GameState, screen: String, mode: ProgressMode): GameAudioSnapshot {
            val exam = game.exam
            val mini = game.pendingMiniGame
            val morning = game.life.pendingMorning
            val result = when {
                screen == "graduation" -> "graduation:${game.semester}" to GameSound.CELEBRATE
                game.semesterResult != null -> "semester:${game.semester}" to GameSound.CELEBRATE
                exam?.phase == ExamPhase.RESULT -> {
                    val scores = if (exam.kind == ExamKind.MIDTERM) game.midtermScores else game.finalScores
                    val good = if (scores.isNotEmpty()) scores.values.average() >= 70 else exam.rate >= 0.6
                    "exam:${game.semester}:${exam.kind}" to if (good) GameSound.SUCCESS else GameSound.FAILURE
                }
                mini?.phase == MiniPhase.RESULT -> "mini:${mini.key}" to miniResult(mini)
                morning?.phase == MorningPhase.RESULT -> "morning:${morning.key}" to
                    if (morning.success == true) GameSound.COMPLETE else GameSound.FAILURE
                else -> null
            }
            val notice = when {
                game.pendingEvent?.phase == EventPhase.CHOICE -> "event:${game.pendingEvent.key}"
                mini?.phase == MiniPhase.READY -> "mini:${mini.key}"
                morning?.phase == MorningPhase.READY -> "morning:${morning.key}"
                game.pendingConfession != null -> "love:${game.pendingConfession.key}"
                game.teamProject?.announced == false -> "team:${game.teamProject.key}"
                else -> null
            }
            return GameAudioSnapshot(
                screen, game.needsRegistration, result?.first, result?.second, notice,
                game.eventHistory.size + game.life.lotteryHistory.size + game.vacationHistory.size,
                if (screen == "report" && game.day > 0) "${game.semester}:${game.week}:${game.day}" else null,
                mode == ProgressMode.WEEK && game.day < 7
            )
        }

        private fun miniResult(run: MiniGameRun): GameSound? {
            // Skipping is a neutral choice. Do not parse translated result titles.
            if (run.startedAtMs == 0L) return null
            val reward = run.reward ?: return null
            val good = when (run.kind) {
                MiniKind.FOCUS, MiniKind.MEMORY -> reward.studyMultiplier > 1.0 || reward.spec > 0
                MiniKind.CALC -> run.correct >= 2
                MiniKind.ORDER -> run.selected.count { it in run.sequence } >= 2
                MiniKind.CHANGE, MiniKind.TUTOR, MiniKind.INTERVIEW -> run.correct == 1
                MiniKind.TIMING -> run.correct >= 2
                MiniKind.HOLD -> run.progress >= 20
            }
            return if (good) GameSound.SUCCESS else GameSound.FAILURE
        }
    }
}

/** One primary cue per transition, no replay on recomposition or reopening an old result. */
internal class GameAudioCueTracker {
    private var previous: GameAudioSnapshot? = null
    private val results = mutableSetOf<String>()
    private val notices = mutableSetOf<String>()
    private val reports = mutableSetOf<String>()

    fun reset() {
        previous = null
        results.clear()
        notices.clear()
        reports.clear()
    }

    fun update(next: GameAudioSnapshot): GameSound? {
        val old = previous
        if (old == null || (next.newGame && !old.newGame)) {
            reset()
            previous = next
            next.resultKey?.let(results::add)
            next.noticeKey?.let(notices::add)
            next.reportKey?.let(reports::add)
            return null
        }
        previous = next
        val result = next.resultKey?.let(results::add) == true
        val notice = next.noticeKey?.let(notices::add) == true
        val report = next.reportKey?.let(reports::add) == true
        return when {
            result && next.resultSound != null -> next.resultSound
            notice -> GameSound.NOTICE
            next.rewardCount > old.rewardCount || (old.newGame && !next.newGame) -> GameSound.COMPLETE
            report && !next.quietDay -> GameSound.DAY_END
            next.screen != old.screen && next.screen in panelScreens -> GameSound.POP
            else -> null
        }
    }

    private val panelScreens = setOf("register", "schedule", "routines", "team", "love", "life", "account", "grades")
}
