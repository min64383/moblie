package com.example.mobile_project.audio

import com.example.mobile_project.*
import org.junit.Assert.*
import org.junit.Test

class GameAudioFeedbackTest {
    private fun snap(game: GameState = GameState(), screen: String = "main", mode: ProgressMode = ProgressMode.DAY) =
        GameAudioSnapshot.capture(game, screen, mode)

    private fun exam(score: Int, phase: ExamPhase) = GameState(
        week = 8, day = 7, midtermScores = mapOf("os" to score),
        exam = ExamRun(ExamKind.MIDTERM, phase, listOf(0, 1), listOf(listOf(0, 1), listOf(0, 1)), 2, 10, false,
            correct = 2)
    )

    private fun mini(phase: MiniPhase, won: Boolean = true, startedAtMs: Long = 1L) = GameState(
        pendingMiniGame = MiniGameRun(1, 1, 1, 0, ActivityType.STUDY, MiniKind.FOCUS,
            phase = phase, startedAtMs = startedAtMs, progress = if (won) 9 else 0,
            reward = if (phase == MiniPhase.RESULT) MiniReward(studyMultiplier = if (won) 1.5 else 0.85) else null)
    )

    @Test fun restoredResultIsSilent() {
        assertNull(GameAudioCueTracker().update(snap(exam(90, ExamPhase.RESULT), "exam")))
    }

    @Test fun automaticWeekOnlyAnnouncesLastDay() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(mode = ProgressMode.WEEK))
        val sounds = (1..7).map { day ->
            tracker.update(snap(GameState(day = day), "report", ProgressMode.WEEK))
        }
        assertEquals(List(6) { null } + GameSound.DAY_END, sounds)
    }

    @Test fun manualProgressAnnouncesEachNewDayOnlyOnce() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap())
        assertEquals(GameSound.DAY_END, tracker.update(snap(GameState(day = 1), "report")))
        tracker.update(snap(GameState(day = 1)))
        assertNull(tracker.update(snap(GameState(day = 1), "report")))
        assertEquals(GameSound.DAY_END, tracker.update(snap(GameState(day = 2), "report")))
    }

    @Test fun resultDoesNotReplayOnRecompositionOrReopening() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(mini(MiniPhase.PLAY), "mini"))
        val completed = mini(MiniPhase.RESULT)
        assertEquals(GameSound.SUCCESS, tracker.update(snap(completed, "mini")))
        assertNull(tracker.update(snap(completed, "mini")))
        tracker.update(snap(completed, "main"))
        assertNull(tracker.update(snap(completed, "mini")))
    }

    @Test fun examFeedbackUsesActualGradesRatherThanQuizAccuracy() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(exam(50, ExamPhase.FEEDBACK), "exam"))
        assertEquals(GameSound.FAILURE, tracker.update(snap(exam(50, ExamPhase.RESULT), "exam")))
    }

    @Test fun goodExamGradePlaysSuccess() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(exam(85, ExamPhase.FEEDBACK), "exam"))
        assertEquals(GameSound.SUCCESS, tracker.update(snap(exam(85, ExamPhase.RESULT), "exam")))
    }

    @Test fun failedMiniGamePlaysFailure() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(mini(MiniPhase.PLAY), "mini"))
        assertEquals(GameSound.FAILURE, tracker.update(snap(mini(MiniPhase.RESULT, won = false), "mini")))
    }

    @Test fun skippingBeforeStartingIsNeutral() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(mini(MiniPhase.READY, startedAtMs = 0L), "mini"))
        assertNull(tracker.update(snap(mini(MiniPhase.RESULT, startedAtMs = 0L), "mini")))
    }

    @Test fun newEventIsAnnouncedOnce() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap())
        val game = GameState(pendingEvent = CampusEventRun("test", 1, 1, 1))
        assertEquals(GameSound.NOTICE, tracker.update(snap(game, "event")))
        tracker.update(snap(game))
        assertNull(tracker.update(snap(game, "event")))
    }

    @Test fun reloadingCloudDataSilentlySeedsNewBaseline() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap())
        tracker.reset()
        assertNull(tracker.update(snap(exam(90, ExamPhase.RESULT), "exam")))
    }

    @Test fun newGameCanEarnTheSameResultAgain() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap(mini(MiniPhase.PLAY), "mini"))
        assertEquals(GameSound.SUCCESS, tracker.update(snap(mini(MiniPhase.RESULT), "mini")))
        tracker.update(snap(GameState(needsRegistration = true), "register"))
        tracker.update(snap(mini(MiniPhase.PLAY), "mini"))
        assertEquals(GameSound.SUCCESS, tracker.update(snap(mini(MiniPhase.RESULT), "mini")))
    }

    @Test fun finalSemesterProducesOneCelebration() {
        val tracker = GameAudioCueTracker()
        tracker.update(snap())
        val game = GameState(semesterResult = SemesterResult(1, listOf(SubjectGrade("os", 80, "B0", 3.0))))
        assertEquals(GameSound.CELEBRATE, tracker.update(snap(game, "semester")))
        assertNull(tracker.update(snap(game, "semester")))
    }
}
