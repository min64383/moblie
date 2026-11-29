package com.example.mobile_project.tutorial

import com.example.mobile_project.*
import org.junit.Assert.*
import org.junit.Test

class TutorialRulesTest {
    private val empty = TutorialProgress()
    private val registered = GameState(study = mapOf("cal" to 0, "intro" to 0, "eng" to 0))
    private val allChapters = TutorialChapter.entries.fold(empty) { state, chapter -> state.complete(chapter.id) }
    private fun next(screen: String, game: GameState, progress: TutorialProgress = allChapters) =
        TutorialRules.next(screen, game, progress)?.id

    @Test fun `twelve steps cover four independent screens`() {
        val pages = TutorialChapter.entries.map(TutorialCatalog::chapter)
        assertEquals((1..12).toList(), pages.flatMap { it.steps.map(GuideStep::number) })
        assertEquals(4, pages.map { it.id }.distinct().size)
    }

    @Test fun `completing one chapter keeps later chapters available`() {
        val afterRegistration = empty.complete(TutorialChapter.REGISTRATION.id)
        assertNull(TutorialRules.next("register", GameState(needsRegistration = true), afterRegistration))
        assertEquals(TutorialChapter.HOME.id, next("main", registered, afterRegistration))
        assertEquals(TutorialChapter.SCHEDULE.id, next("schedule", registered, afterRegistration))
        assertEquals(TutorialChapter.REPORT.id, next("report", registered.copy(day = 1), afterRegistration))
    }

    @Test fun `chapters wait for usable game screens`() {
        assertNull(next("register", registered, empty))
        assertNull(next("main", GameState(), empty))
        assertNull(next("report", registered, empty))
        assertNull(next("schedule", registered.copy(day = 1), empty))
        assertNull(next("title", registered, empty))
        assertNull(next("account", registered, empty))
    }

    @Test fun `home chapter precedes exam warning without losing warning`() {
        val game = registered.copy(week = 7)
        assertEquals(TutorialChapter.HOME.id, next("main", game, empty))
        assertEquals(GameTip.EXAM_SOON.id, next("main", game, empty.complete(TutorialChapter.HOME.id)))
    }

    @Test fun `exam warning happens one week before either exam and once per device`() {
        for (week in listOf(7, 15)) assertEquals(GameTip.EXAM_SOON.id, next("main", registered.copy(week = week)))
        for (week in listOf(1, 6, 8, 14, 16)) assertNull(next("main", registered.copy(week = week)))
        val seen = allChapters.complete(GameTip.EXAM_SOON.id)
        assertNull(next("main", registered.copy(semester = 2, week = 15), seen))
    }

    @Test fun `dilemma tip only appears before making a choice`() {
        val run = CampusEventRun("test", 1, 1, 0)
        assertEquals(GameTip.DILEMMA.id, next("event", registered.copy(pendingEvent = run)))
        assertNull(next("event", registered.copy(pendingEvent = run.copy(phase = EventPhase.RESULT))))
        assertNull(next("event", registered))
    }

    @Test fun `mini game tip never covers memorizing playing or results`() {
        val run = MiniGameRun(1, 1, 0, 0, ActivityType.STUDY, MiniKind.MEMORY)
        assertEquals(GameTip.MINI_GAME.id, next("mini", registered.copy(pendingMiniGame = run)))
        for (phase in listOf(MiniPhase.MEMORIZE, MiniPhase.PLAY, MiniPhase.RESULT)) {
            assertNull(next("mini", registered.copy(pendingMiniGame = run.copy(phase = phase))))
        }
    }

    @Test fun `oversleep tip only appears while clock has not started`() {
        val run = MorningRun(1, 1, 0, ActivityType.CLASS)
        assertEquals(GameTip.OVERSLEEP.id, next("morning", registered.copy(life = LifeState(pendingMorning = run))))
        for (phase in listOf(MorningPhase.PLAY, MorningPhase.RESULT)) {
            assertNull(next("morning", registered.copy(life = LifeState(pendingMorning = run.copy(phase = phase)))))
        }
    }

    @Test fun `exam tip only appears in ready phase`() {
        val run = ExamRun(ExamKind.MIDTERM, questionIds = listOf(0), optionOrders = listOf(listOf(0, 1)),
            optionCount = 2, secondsPerQuestion = 10, jokbo = false)
        assertEquals(GameTip.EXAM.id, next("exam", registered.copy(exam = run)))
        for (phase in listOf(ExamPhase.QUESTION, ExamPhase.FEEDBACK, ExamPhase.RESULT)) {
            assertNull(next("exam", registered.copy(exam = run.copy(phase = phase))))
        }
    }

    @Test fun `semester and vacation tips need a result and valid semester`() {
        val result = SemesterResult(1, emptyList())
        assertEquals(GameTip.SEMESTER.id, next("semester", registered.copy(semesterResult = result)))
        assertEquals(GameTip.VACATION.id, next("vacation", registered.copy(semesterResult = result)))
        assertNull(next("semester", registered))
        assertNull(next("vacation", registered))
        assertNull(next("vacation", registered.copy(semester = 8, semesterResult = result)))
    }

    @Test fun `ending stays hidden until graduation guide was seen`() {
        assertFalse(empty.tipUnlocked(GameTip.ENDING))
        val otherTipsSeen = GameTip.entries.filter { it != GameTip.ENDING }.fold(empty) { state, tip -> state.complete(tip.id) }
        assertFalse(otherTipsSeen.tipUnlocked(GameTip.ENDING))
        val graduated = registered.copy(semester = 8, semesterResult = SemesterResult(8, emptyList()))
        assertEquals(GameTip.ENDING.id, next("graduation", graduated))
        assertNull(next("graduation", registered))
        val seen = allChapters.complete(GameTip.ENDING.id)
        assertTrue(seen.tipUnlocked(GameTip.ENDING))
        assertNull(next("graduation", graduated, seen))
    }

    @Test fun `read tips do not repeat and unknown saved keys are ignored`() {
        val restored = TutorialProgress.restore(setOf(TutorialChapter.HOME.id, GameTip.DILEMMA.id, "old:unknown"))
        assertEquals(setOf(TutorialChapter.HOME.id, GameTip.DILEMMA.id), restored.seen)
        assertEquals(restored, restored.complete("invalid"))
        val game = registered.copy(pendingEvent = CampusEventRun("test", 1, 1, 0))
        assertNull(next("event", game, restored))
        assertTrue(GameTip.entries.filter { it != GameTip.ENDING }.all { restored.tipUnlocked(it) })
    }
}
