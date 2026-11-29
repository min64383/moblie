@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.mobile_project.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobile_project.GameState
import com.example.mobile_project.R
import com.example.mobile_project.audio.soundClick
import com.example.mobile_project.ui.components.CircleIconButton
import com.example.mobile_project.ui.components.PooangCard
import com.example.mobile_project.ui.theme.PooangColors
import kotlin.math.roundToInt

data class GuideSession(val pageId: String, val screen: String, val step: Int = 0)

@Stable
class TutorialController(private val store: TutorialStore) {
    var progress by mutableStateOf(store.load())
        private set
    var active by mutableStateOf<GuideSession?>(null)
        private set
    var tipsOpen by mutableStateOf(false)
        private set
    internal val bounds = mutableStateMapOf<TutorialTarget, Rect>()
    internal val requesters = mutableMapOf<TutorialTarget, BringIntoViewRequester>()

    fun blocksProgress(screen: String, game: GameState, enabled: Boolean): Boolean = enabled &&
        (active?.screen == screen || tipsOpen || TutorialRules.next(screen, game, progress) != null)

    fun synchronize(screen: String, game: GameState, enabled: Boolean) {
        if (!enabled) {
            active = null
            tipsOpen = false
            return
        }
        if (active?.screen != screen) active = null
        if (active == null && !tipsOpen) {
            TutorialRules.next(screen, game, progress)?.let { active = GuideSession(it.id, screen) }
        }
    }

    fun showChapter(chapter: TutorialChapter) {
        tipsOpen = false
        active = GuideSession(chapter.id, chapter.screen)
    }

    fun openTips() { tipsOpen = true }
    fun closeTips() { tipsOpen = false }

    fun showTip(tip: GameTip, screen: String) {
        if (progress.tipUnlocked(tip)) active = GuideSession(tip.id, screen)
    }

    fun advance() {
        val session = active ?: return
        val page = TutorialCatalog.page(session.pageId) ?: return
        if (session.step < page.steps.lastIndex) active = session.copy(step = session.step + 1)
        else finish()
    }

    /** 스킵/뒤로 가기도 해당 장만 완료한다. 다음 화면의 안내는 유지한다. */
    fun finish() {
        active?.let {
            progress = progress.complete(it.pageId)
            store.save(progress)
        }
        active = null
    }

    companion object {
        fun saver(store: TutorialStore) = listSaver<TutorialController, Any>(
            save = { listOf(it.active?.pageId.orEmpty(), it.active?.screen.orEmpty(), it.active?.step ?: 0, it.tipsOpen) },
            restore = { saved ->
                TutorialController(store).apply {
                    val page = TutorialCatalog.page(saved[0] as String)
                    if (page != null) active = GuideSession(page.id, saved[1] as String,
                        (saved[2] as Int).coerceIn(page.steps.indices))
                    tipsOpen = saved[3] as Boolean
                }
            }
        )
    }
}

@Composable
fun rememberTutorialController(): TutorialController {
    val context = LocalContext.current
    val store = remember(context.applicationContext) { TutorialStore(context) }
    return rememberSaveable(saver = TutorialController.saver(store)) { TutorialController(store) }
}

private val LocalTutorialController = staticCompositionLocalOf<TutorialController?> { null }

/** 실제 배치 위치를 기록하고, 같은 요소를 스크롤 대상으로 사용한다. */
fun Modifier.tutorialTarget(target: TutorialTarget): Modifier = composed {
    val controller = LocalTutorialController.current ?: return@composed this
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(controller, target) {
        controller.requesters[target] = requester
        onDispose {
            controller.requesters.remove(target)
            controller.bounds.remove(target)
        }
    }
    this.bringIntoViewRequester(requester).onGloballyPositioned { controller.bounds[target] = it.boundsInRoot() }
}

@Composable
fun TutorialHelpButton(chapter: TutorialChapter) {
    val controller = LocalTutorialController.current ?: return
    CircleIconButton(
        onClick = { controller.showChapter(chapter) },
        contentDescription = "${chapter.title} 도움말",
        label = "?",
        modifier = Modifier.testTag("help-${chapter.screen}")
    )
}

/** 게임 화면 위에서 입력을 막는다. 밝은 강조 영역을 눌러도 실제 게임 버튼은 실행되지 않는다. */
@Composable
fun TutorialHost(
    controller: TutorialController,
    screen: String,
    game: GameState,
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    val blocking = controller.blocksProgress(screen, game, enabled)
    val session = controller.active?.takeIf { enabled && it.screen == screen }
    val page = session?.let { TutorialCatalog.page(it.pageId) }
    LaunchedEffect(screen, game, enabled, controller.progress, controller.tipsOpen, session?.pageId) {
        controller.synchronize(screen, game, enabled)
    }
    LaunchedEffect(session?.pageId, session?.step) {
        withFrameNanos { }
        val target = if (session != null) page?.steps?.getOrNull(session.step)?.targets?.firstOrNull() else null
        target?.let { controller.requesters[it]?.bringIntoView() }
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTutorialController provides controller) {
            Box(if (blocking) Modifier.clearAndSetSemantics { } else Modifier) { content() }
        }
        if (controller.tipsOpen && session == null && enabled) {
            GameTipsDialog(controller, screen)
        }
        if (session != null && page != null) {
            GuideOverlay(page, session.step, controller)
        }
    }
    BackHandler(enabled = blocking) {
        if (session != null) controller.finish() else controller.closeTips()
    }
}

@Composable
private fun GuideOverlay(page: GuidePage, index: Int, controller: TutorialController) {
    val step = page.steps[index]
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    var bubbleHeight by remember { mutableStateOf(0) }
    BoxWithConstraints(
        Modifier.fillMaxSize().testTag("tutorial-overlay")
            .clickable(interactionSource = interaction, indication = null, onClick = {})
    ) {
        val width = with(density) { maxWidth.toPx() }
        val height = with(density) { maxHeight.toPx() }
        val margin = with(density) { 16.dp.toPx() }
        val top = WindowInsets.statusBars.getTop(density) + with(density) { 64.dp.toPx() }
        val bottom = height - WindowInsets.navigationBars.getBottom(density) - margin
        val holes = step.targets.mapNotNull { controller.bounds[it] }
            .map { it.intersect(Rect(0f, top, width, bottom)) }
            .filter { it.width > 0f && it.height > 0f }
        val bubbleH = bubbleHeight.takeIf { it > 0 }?.toFloat() ?: with(density) { 200.dp.toPx() }
        val target = holes.firstOrNull()
        val y = when {
            target == null -> (height - bubbleH) / 2f
            target.bottom + margin + bubbleH <= bottom -> target.bottom + margin
            target.top - margin - bubbleH >= top -> target.top - margin - bubbleH
            target.center.y > height / 2 -> top
            else -> bottom - bubbleH
        }.coerceIn(top.coerceAtMost(bottom - bubbleH), (bottom - bubbleH).coerceAtLeast(0f))

        Canvas(Modifier.fillMaxSize()) {
            val radius = 14.dp.toPx()
            val mask = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                holes.forEach { addRoundRect(RoundRect(it, CornerRadius(radius))) }
            }
            drawPath(mask, Color(0xB31E1208))
            holes.forEach {
                drawRoundRect(Color(0xFFFFCF70), it.topLeft, it.size, CornerRadius(radius), style = Stroke(3.dp.toPx()))
            }
        }
        TextButton(
            onClick = soundClick(controller::finish),
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
                .background(PooangColors.Card, RoundedCornerShape(16.dp)).testTag("tutorial-skip")
        ) { Text(if (page.chapter) "스킵" else "닫기", color = PooangColors.Text, fontWeight = FontWeight.Bold) }

        PooangCard(
            modifier = Modifier.offset { IntOffset(0, y.roundToInt()) }.padding(horizontal = 16.dp)
                .onSizeChanged { bubbleHeight = it.height }
                .heightIn(max = maxHeight * 0.65f)
                .testTag("tutorial-bubble")
                .clickable(onClickLabel = if (index == page.steps.lastIndex) "안내 닫기" else "다음 안내",
                    onClick = soundClick(controller::advance)),
            borderColor = PooangColors.Accent,
            contentPadding = 14.dp
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(step.number?.let { "$it / 12 · ${page.title}" } ?: page.title,
                    color = PooangColors.TextSub, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(painterResource(R.drawable.pooang_senior), "푸앙이 선배", Modifier.size(76.dp))
                    Column(Modifier.weight(1f)) {
                        Text("푸앙이 선배", color = PooangColors.TextMid, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Text(step.text, color = PooangColors.Text, fontSize = 16.sp, lineHeight = 24.sp,
                            modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
                Text(if (index == page.steps.lastIndex) "말풍선을 눌러 닫기 ▸" else "말풍선을 눌러 다음으로 ▸",
                    color = PooangColors.TextSub, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.End).padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun GameTipsDialog(controller: TutorialController, screen: String) {
    AlertDialog(
        onDismissRequest = controller::closeTips,
        title = { Text("게임 팁", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("각 화면의 ? 버튼으로 튜토리얼을 다시 볼 수 있어요.", fontSize = 12.sp)
                GameTip.entries.forEach { tip ->
                    val unlocked = controller.progress.tipUnlocked(tip)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(PooangColors.Card)
                            .border(1.dp, PooangColors.Line, RoundedCornerShape(12.dp))
                            .testTag("game-tip-${tip.name}")
                            .clickable(enabled = unlocked, onClick = soundClick({ controller.showTip(tip, screen) }))
                            .padding(12.dp)
                    ) {
                        Text(if (unlocked) tip.title else "???", color = PooangColors.Text, fontWeight = FontWeight.Bold)
                        Text(if (unlocked) tip.description else "졸업 후에 확인할 수 있어요.",
                            color = PooangColors.TextSub, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = controller::closeTips) { Text("닫기") } }
    )
}
