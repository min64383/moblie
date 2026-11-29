package com.example.mobile_project.tutorial

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.mobile_project.*
import com.example.mobile_project.ui.theme.PooangTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TutorialUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val registered = GameState(study = subjectsForSemester(1).take(3).associate { it.id to 0 })

    @Before fun clearGuides() {
        context.getSharedPreferences("pooang_tutorial", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun controller(chaptersSeen: Boolean = false): TutorialController {
        val store = TutorialStore(context)
        if (chaptersSeen) store.save(TutorialProgress(TutorialChapter.entries.map { it.id }.toSet()))
        return TutorialController(store)
    }

    private fun render(controller: TutorialController, screen: String, game: GameState, content: @Composable () -> Unit) {
        compose.setContent {
            PooangTheme {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    TutorialHost(controller, screen, game, enabled = true, content = content)
                }
            }
        }
    }

    @Test fun registrationGuideBlocksHighlightedButtonThenAllowsItAfterClosing() {
        val guides = controller()
        var confirmations = 0
        val game = GameState(needsRegistration = true)
        render(guides, "register", game) {
            CourseRegistrationScreen(registered.study.keys.toList(), subjectsForSemester(1), 1, 0,
                onToggle = {}, onConfirm = { confirmations++ }, onBack = {})
        }
        compose.onNodeWithText("1 / 12 · 수강신청").assertIsDisplayed()
        repeat(2) { compose.onNodeWithTag("tutorial-bubble").performClick() }
        compose.onNodeWithText("3 / 12 · 수강신청").assertIsDisplayed()
        var confirmBounds = Rect.Zero
        compose.runOnIdle { confirmBounds = requireNotNull(guides.bounds[TutorialTarget.REGISTRATION_CONFIRM]) }
        compose.onRoot().performTouchInput { click(confirmBounds.center) }
        compose.runOnIdle { assertEquals(0, confirmations) }
        compose.onNodeWithTag("tutorial-bubble").performClick()
        compose.onNodeWithTag("tutorial-overlay").assertDoesNotExist()
        compose.onNodeWithText("수강신청 완료").performClick()
        compose.runOnIdle { assertEquals(1, confirmations) }
    }

    @Test fun skippingOnlyCompletesCurrentChapterAndQuestionMarkReplaysIt() {
        val guides = controller()
        render(guides, "register", GameState(needsRegistration = true)) {
            CourseRegistrationScreen(emptyList(), subjectsForSemester(1), 1, 0,
                onToggle = {}, onConfirm = {}, onBack = {})
        }
        compose.onNodeWithTag("tutorial-skip").performClick()
        compose.runOnIdle {
            val saved = TutorialStore(context).load()
            assertTrue(saved.hasSeen(TutorialChapter.REGISTRATION.id))
            assertFalse(saved.hasSeen(TutorialChapter.HOME.id))
        }
        compose.onNodeWithContentDescription("수강신청 도움말").performClick()
        compose.onNodeWithText("1 / 12 · 수강신청").assertIsDisplayed()
    }

    @Test fun activeStepSurvivesActivityStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            PooangTheme {
                val guides = rememberTutorialController()
                TutorialHost(guides, "register", GameState(needsRegistration = true), enabled = true) {
                    CourseRegistrationScreen(emptyList(), subjectsForSemester(1), 1, 0,
                        onToggle = {}, onConfirm = {}, onBack = {})
                }
            }
        }
        compose.onNodeWithTag("tutorial-bubble").performClick()
        compose.onNodeWithText("2 / 12 · 수강신청").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("2 / 12 · 수강신청").assertIsDisplayed()
    }

    @Test fun homeMenuOpensTipsAndReadTipReturnsToListWithEndingLocked() {
        val guides = controller(chaptersSeen = true)
        render(guides, "main", registered) {
            HomeScreen(registered, createWeekSchedule(registered.study.keys.toList()), "저장 완료",
                HomeActions(onGameTips = guides::openTips))
        }
        compose.onNodeWithContentDescription("메뉴").performClick()
        compose.onNodeWithText("게임 팁").performClick()
        compose.onNodeWithTag("game-tip-ENDING").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("???").assertIsDisplayed()
        compose.onNodeWithTag("game-tip-MINI_GAME").performScrollTo().performClick()
        compose.onNodeWithText(GameTip.MINI_GAME.message).assertIsDisplayed()
        compose.onNodeWithTag("tutorial-bubble").performClick()
        compose.onNodeWithTag("game-tip-MINI_GAME").assertExists()
        compose.onNodeWithText("닫기").performClick()
        compose.onNodeWithTag("game-tip-MINI_GAME").assertDoesNotExist()
    }

    @Test fun miniGameReadyWaitsForTipToCloseBeforeStartCanBePressed() {
        val guides = controller(chaptersSeen = true)
        val run = MiniGameRun(1, 1, 0, 0, ActivityType.STUDY, MiniKind.CALC, durationMs = 5_000,
            questions = listOf(MiniQuestion("1 + 1", listOf("2", "3"), 0)))
        val state = mutableStateOf(registered.copy(pendingMiniGame = run))
        compose.setContent {
            PooangTheme {
                TutorialHost(guides, "mini", state.value, enabled = true) {
                    MiniGameScreen(state.value,
                        onBegin = { key -> state.value = MiniGameEngine.begin(state.value, key, System.currentTimeMillis()) },
                        onRefresh = { _, _ -> }, onInput = { _, _, _ -> },
                        onSubmit = {}, onSkip = {}, onContinue = {}, onHome = {})
                }
            }
        }
        compose.onNodeWithText(GameTip.MINI_GAME.message).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(30_000)
        compose.runOnIdle {
            assertEquals(MiniPhase.READY, state.value.pendingMiniGame?.phase)
            assertEquals(0L, state.value.pendingMiniGame?.deadlineMs)
        }
        compose.onNodeWithTag("tutorial-bubble").performClick()
        compose.onNodeWithText("시작").performScrollTo().performClick()
        compose.runOnIdle {
            val started = requireNotNull(state.value.pendingMiniGame)
            assertEquals(MiniPhase.PLAY, started.phase)
            assertEquals(5_000L, started.deadlineMs - started.startedAtMs)
            assertTrue(started.startedAtMs > 0)
        }
    }

    @Test fun leavingChapterDoesNotShowOldOverlayOnAnotherScreen() {
        val guides = controller()
        val screen = mutableStateOf("register")
        compose.setContent {
            PooangTheme {
                TutorialHost(guides, screen.value, GameState(needsRegistration = true), enabled = true) {
                    CourseRegistrationScreen(emptyList(), subjectsForSemester(1), 1, 0,
                        onToggle = {}, onConfirm = {}, onBack = {})
                }
            }
        }
        compose.onNodeWithTag("tutorial-overlay").assertExists()
        compose.runOnIdle { screen.value = "title" }
        compose.onNodeWithTag("tutorial-overlay").assertDoesNotExist()
        compose.runOnIdle { assertFalse(guides.progress.hasSeen(TutorialChapter.REGISTRATION.id)) }
    }

    @Test fun allFourScreenGuidesScrollTheirTargetsIntoView() {
        val guides = controller(chaptersSeen = true)
        val screen = mutableStateOf("register")
        val schedule = createWeekSchedule(registered.study.keys.toList())
        compose.setContent {
            PooangTheme {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    val game = if (screen.value == "report") registered.copy(day = 1) else registered.copy(needsRegistration = screen.value == "register")
                    TutorialHost(guides, screen.value, game, enabled = true) {
                        when (screen.value) {
                            "register" -> CourseRegistrationScreen(emptyList(), subjectsForSemester(1), 1, 0,
                                onToggle = {}, onConfirm = {}, onBack = {})
                            "main" -> HomeScreen(game, schedule, "저장 완료", HomeActions())
                            "schedule" -> WeeklyScheduleScreen(subjectsForSemester(1).take(3), schedule, game,
                                onPaint = { _, _ -> }, onClear = {}, onBack = {}, onStartWeek = {}, onRoutines = {})
                            "report" -> DayReportScreen(game, subjectsForSemester(1).take(3),
                                onNextDay = {}, onNextWeek = {}, onHome = {}, schedule = schedule)
                        }
                    }
                }
            }
        }
        for (chapter in TutorialChapter.entries) {
            compose.runOnIdle {
                screen.value = chapter.screen
                guides.showChapter(chapter)
            }
            val page = TutorialCatalog.chapter(chapter)
            for ((index, step) in page.steps.withIndex()) {
                compose.onNodeWithText("${step.number} / 12 · ${chapter.title}").assertIsDisplayed()
                val viewport = compose.onRoot().fetchSemanticsNode().boundsInRoot
                compose.runOnIdle {
                    step.targets.firstOrNull()?.let { target ->
                        val rect = requireNotNull(guides.bounds[target])
                        val visible = rect.intersect(viewport)
                        assertTrue("$target must be visible", visible.width > 0 && visible.height > 0)
                    }
                }
                System.getProperty("pooang.screenshot.dir")?.let { directory ->
                    val file = File(directory, "${chapter.screen}-${index + 1}.png")
                    file.parentFile?.mkdirs()
                    compose.runOnIdle {
                        val view = compose.activity.window.decorView
                        val bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
                        view.draw(android.graphics.Canvas(bitmap))
                        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                        bitmap.recycle()
                    }
                }
                compose.onNodeWithTag("tutorial-bubble").performClick()
            }
        }
    }
}
