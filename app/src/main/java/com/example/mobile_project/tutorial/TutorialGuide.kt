package com.example.mobile_project.tutorial

import com.example.mobile_project.EventPhase
import com.example.mobile_project.ExamPhase
import com.example.mobile_project.GameState
import com.example.mobile_project.MiniPhase
import com.example.mobile_project.MorningPhase

enum class TutorialTarget {
    REGISTRATION_LIST, REGISTRATION_CONFIRM,
    HOME_STATS, HOME_STUDY, HOME_PLAN,
    SCHEDULE_PALETTE, SCHEDULE_GRID, SCHEDULE_NIGHT, SCHEDULE_START,
    REPORT_CHANGES, REPORT_MODE, REPORT_NEXT
}

data class GuideStep(
    val text: String,
    val number: Int? = null,
    val targets: List<TutorialTarget> = emptyList()
)

data class GuidePage(val id: String, val title: String, val steps: List<GuideStep>, val chapter: Boolean)

enum class TutorialChapter(val screen: String, val title: String, val firstStep: Int) {
    REGISTRATION("register", "수강신청", 1),
    HOME("main", "홈", 4),
    SCHEDULE("schedule", "시간표", 7),
    REPORT("report", "하루 결과", 10);

    val id: String get() = "chapter:$screen"
}

enum class GameTip(val title: String, val description: String, val message: String) {
    DILEMMA("딜레마 이벤트", "고민되는 선택지가 나와요. 결과는 고른 뒤에 알 수 있어요.",
        "대학 생활엔 고민이 생기기 마련이야.\n정답은 없으니 마음 가는 대로 골라!"),
    MINI_GAME("미니게임", "활동 중에 가끔 열려요. 성공하면 보너스를 받아요.",
        "앗, 미니게임이 시작됐어!\n잘하면 보너스를 받을 수 있어."),
    OVERSLEEP("늦잠", "체력이 40% 아래면 늦잠을 잘 수 있어요.",
        "체력이 너무 낮으면 늦잠을 자.\n시간표에 휴식도 꼭 넣어 줘!"),
    EXAM_SOON("시험 준비", "8주차는 중간고사, 16주차는 기말고사예요.",
        "다음 주는 시험이야!\n예상 점수를 미리 올려 두자."),
    EXAM("시험", "예상 점수가 높을수록 선택지가 적고 시간이 길어요.",
        "공부를 많이 했을수록\n선택지가 줄어들어서 쉬워져!"),
    SEMESTER("학기 결산", "학기가 끝나면 성적과 평점을 확인해요.",
        "한 학기 수고했어!\n성적과 상태를 확인해 봐."),
    VACATION("방학", "2학년부터 어학연수, 3학년부터 인턴이 열려요.",
        "방학엔 활동 하나를 골라\n다음 학기를 준비할 수 있어."),
    ENDING("졸업 엔딩", "4년 동안 쌓은 상태에 따라 엔딩이 달라져요.",
        "벌써 졸업이라니…!\n4년 동안 정말 멋졌어.");

    val id: String get() = "tip:$name"
}

object TutorialCatalog {
    fun chapter(chapter: TutorialChapter): GuidePage {
        fun step(offset: Int, text: String, vararg targets: TutorialTarget) =
            GuideStep(text, chapter.firstStep + offset, targets.toList())
        val steps = when (chapter) {
            TutorialChapter.REGISTRATION -> listOf(
                step(0, "중앙대 입학 새학기를 축하해!\n난 솦 4학년 푸앙이야.\n4년 동안 내가 도와줄게."),
                step(1, "먼저 이번 학기에 들을\n수업 3개를 골라 수강신청 해 보자!", TutorialTarget.REGISTRATION_LIST),
                step(2, "고른 수업은 시간표에 고정 칸으로 들어가.\n이제 신청해 보자!", TutorialTarget.REGISTRATION_CONFIRM)
            )
            TutorialChapter.HOME -> listOf(
                step(0, "체력, 행복도, 돈\n모두 골고루 챙겨야 해!", TutorialTarget.HOME_STATS),
                step(1, "과목별 예상 점수야.\n공부할수록 올라가!", TutorialTarget.HOME_STUDY),
                step(2, "이제 이번 주\n시간표를 짜 보자!", TutorialTarget.HOME_PLAN)
            )
            TutorialChapter.SCHEDULE -> listOf(
                step(0, "하고 싶은 활동을 고르고\n빈칸을 눌러 채워 봐.", TutorialTarget.SCHEDULE_PALETTE, TutorialTarget.SCHEDULE_GRID),
                step(1, "밤엔 꼭 자야 해!\n체력이 부족하면 늦잠 자.", TutorialTarget.SCHEDULE_NIGHT),
                step(2, "다 채웠으면\n일주일을 시작해 볼까?", TutorialTarget.SCHEDULE_START)
            )
            TutorialChapter.REPORT -> listOf(
                step(0, "오늘 뭐가 오르고 내렸는지\n여기서 볼 수 있어.", TutorialTarget.REPORT_CHANGES),
                step(1, "하루씩 넘겨도 되고,\n한 주를 자동으로 봐도 돼!", TutorialTarget.REPORT_MODE),
                step(2, "좋아, 다음 날로\n넘어가 보자!", TutorialTarget.REPORT_NEXT)
            )
        }
        return GuidePage(chapter.id, chapter.title, steps, chapter = true)
    }

    fun tip(tip: GameTip) = GuidePage(tip.id, tip.title, listOf(GuideStep(tip.message)), chapter = false)

    private val pages: List<GuidePage> = TutorialChapter.entries.map(::chapter) + GameTip.entries.map(::tip)
    fun page(id: String): GuidePage? = pages.find { it.id == id }
    val ids: Set<String> = pages.map { it.id }.toSet()
}

/** 기기에 보관하는 '본 안내' 목록. 게임 저장/클라우드 형식과 독립적이다. */
data class TutorialProgress(val seen: Set<String> = emptySet()) {
    fun hasSeen(id: String) = id in seen
    fun complete(id: String) = if (id in TutorialCatalog.ids) copy(seen = seen + id) else this
    fun tipUnlocked(tip: GameTip) = tip != GameTip.ENDING || hasSeen(tip.id)

    companion object {
        fun restore(keys: Set<String>) = TutorialProgress(keys.intersect(TutorialCatalog.ids))
    }
}

object TutorialRules {
    /** 준비 화면에서만 시간 제한 게임의 안내를 띄운다. 진행 중인 타이머를 가리지 않는다. */
    fun next(screen: String, game: GameState, progress: TutorialProgress): GuidePage? {
        val chapter = TutorialChapter.entries.find { it.screen == screen }
        val chapterAvailable = when (chapter) {
            TutorialChapter.REGISTRATION -> game.needsRegistration
            TutorialChapter.HOME -> !game.needsRegistration && game.study.isNotEmpty()
            TutorialChapter.SCHEDULE -> game.day == 0
            TutorialChapter.REPORT -> game.day > 0
            null -> false
        }
        if (chapter != null && chapterAvailable && !progress.hasSeen(chapter.id)) return TutorialCatalog.chapter(chapter)

        val tip = when (screen) {
            "event" -> GameTip.DILEMMA.takeIf { game.pendingEvent?.phase == EventPhase.CHOICE }
            "mini" -> GameTip.MINI_GAME.takeIf { game.pendingMiniGame?.phase == MiniPhase.READY }
            "morning" -> GameTip.OVERSLEEP.takeIf { game.life.pendingMorning?.phase == MorningPhase.READY }
            "main" -> GameTip.EXAM_SOON.takeIf { game.week in setOf(7, 15) && !game.needsRegistration }
            "exam" -> GameTip.EXAM.takeIf { game.exam?.phase == ExamPhase.READY }
            "semester" -> GameTip.SEMESTER.takeIf { game.semesterResult != null }
            "vacation" -> GameTip.VACATION.takeIf { game.semester < 8 && game.semesterResult != null }
            "graduation" -> GameTip.ENDING.takeIf { game.semester >= 8 && game.semesterResult != null }
            else -> null
        }
        return tip?.takeUnless { progress.hasSeen(it.id) }?.let(TutorialCatalog::tip)
    }
}
