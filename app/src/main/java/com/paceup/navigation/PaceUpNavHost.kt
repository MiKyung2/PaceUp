package com.paceup.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.paceup.core.model.formatClock
import com.paceup.core.service.RunStatus
import com.paceup.core.service.TrainingRunState
import com.paceup.feature.calendar.CalendarRoute
import com.paceup.feature.calendar.CalendarScreen
import com.paceup.feature.calendar.ImportRoute
import com.paceup.feature.calendar.ImportScreen
import com.paceup.feature.calendar.PatternBuilderRoute
import com.paceup.feature.calendar.PatternBuilderScreen
import com.paceup.feature.metronome.MetronomeRoute
import com.paceup.feature.metronome.MetronomeScreen
import com.paceup.feature.settings.PaletteImportRoute
import com.paceup.feature.settings.PaletteImportScreen
import com.paceup.feature.settings.PaletteRoute
import com.paceup.feature.settings.PaletteScreen
import com.paceup.feature.settings.SettingsRoute
import com.paceup.feature.settings.SettingsScreen
import com.paceup.feature.training.BUILDER_ARG_TRAINING_ID
import com.paceup.feature.training.RUNNER_ARG_PLAN_DATE
import com.paceup.feature.training.RunnerRoute
import com.paceup.feature.training.TrainingBuilderScreen
import com.paceup.feature.training.TrainingLibraryScreen
import com.paceup.feature.training.TrainingRoute
import com.paceup.feature.training.TrainingRunnerScreen

private const val BuilderRouteBase = "training_builder"

private fun builderRoute(trainingId: String?): String =
    if (trainingId.isNullOrBlank()) BuilderRouteBase else "$BuilderRouteBase?$BUILDER_ARG_TRAINING_ID=$trainingId"

private fun runnerRoute(trainingId: String, planDate: String = ""): String =
    "$RunnerRoute?$BUILDER_ARG_TRAINING_ID=$trainingId&$RUNNER_ARG_PLAN_DATE=$planDate"

/**
 * 진행 중 트레이닝의 러너로 복귀한다(빈 인자 → 러너가 엔진의 활성 세션을 그대로 표시).
 * 미니 바·알림 탭(MainActivity) 등 외부 진입점이 공유하는 단일 복귀 경로.
 */
fun NavHostController.navigateToActiveRunner() {
    navigate(runnerRoute("", "")) { launchSingleTop = true }
}

/** 하단 탭바에 노출되는 최상위 목적지(라벨/글리프). */
private data class TopLevelDestination(val route: String, val label: String, val glyph: String)

private val TopLevelDestinations = listOf(
    TopLevelDestination(CalendarRoute, "캘린더", "📅"),
    TopLevelDestination(MetronomeRoute, "메트로놈", "♪"),
    TopLevelDestination(TrainingRoute, "라이브러리", "☰"),
)

private val TopLevelRoutes = TopLevelDestinations.map { it.route }.toSet()

/**
 * 모듈 조립 지점: 각 feature 화면을 NavHost로 연결하고, 최상위 3탭(하단 탭바)과
 * 진행 중 트레이닝 복귀용 미니 바를 단일 Scaffold로 감싼다.
 *
 * - 하단 탭바는 최상위 3탭에서만 보인다(러너/설정/빌더 등 하위 화면에선 숨김 → 몰입).
 * - 미니 바는 트레이닝이 active이고 러너 화면이 아닐 때만 노출(탭하면 러너로 복귀).
 *   메트로놈은 자기 탭이 있어 미니 바 대신 탭 글리프에 ● 인디케이터로만 표시한다.
 */
@Composable
fun PaceUpNavHost(
    trainingState: TrainingRunState,
    metronomePlaying: Boolean,
    onMiniPauseResume: () -> Unit,
    onMiniSkip: () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val baseRoute = navBackStackEntry?.destination?.route?.substringBefore("?")

    Scaffold(
        bottomBar = {
            Column {
                if (trainingState.isActive && baseRoute != RunnerRoute) {
                    MiniRunnerBar(
                        state = trainingState,
                        onReturn = { navController.navigateToActiveRunner() },
                        onPauseResume = onMiniPauseResume,
                        onSkip = onMiniSkip,
                    )
                }
                if (baseRoute in TopLevelRoutes) {
                    NavigationBar {
                        TopLevelDestinations.forEach { dest ->
                            val glyph = if (dest.route == MetronomeRoute && metronomePlaying) {
                                "${dest.glyph}●"
                            } else {
                                dest.glyph
                            }
                            NavigationBarItem(
                                selected = baseRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Text(glyph) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        // 상단 인셋은 각 화면의 자체 TopAppBar가 처리하므로, 하단(탭바/미니 바) 여백만 반영한다.
        NavHost(
            navController = navController,
            startDestination = CalendarRoute,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            composable(CalendarRoute) {
                CalendarScreen(
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onCreateTraining = { navController.navigate(builderRoute(null)) },
                    onRunPlan = { date, id -> navController.navigate(runnerRoute(id, date.toString())) },
                )
            }
            composable(MetronomeRoute) {
                MetronomeScreen(
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable(TrainingRoute) {
                TrainingLibraryScreen(
                    onCreate = { navController.navigate(builderRoute(null)) },
                    onEdit = { id -> navController.navigate(builderRoute(id)) },
                    onRun = { id -> navController.navigate(runnerRoute(id)) },
                    onEditPalette = { navController.navigate(PaletteRoute) },
                    onOpenPattern = { navController.navigate(PatternBuilderRoute) },
                    onOpenImport = { navController.navigate(ImportRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable(ImportRoute) {
                ImportScreen(onDone = { navController.popBackStack() })
            }
            composable(PatternBuilderRoute) {
                PatternBuilderScreen(onDone = { navController.popBackStack() })
            }
            composable(
                route = "$BuilderRouteBase?$BUILDER_ARG_TRAINING_ID={$BUILDER_ARG_TRAINING_ID}",
                arguments = listOf(
                    navArgument(BUILDER_ARG_TRAINING_ID) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) {
                TrainingBuilderScreen(
                    onDone = { navController.popBackStack() },
                    onEditPalette = { navController.navigate(PaletteRoute) },
                )
            }
            composable(
                route = "$RunnerRoute?$BUILDER_ARG_TRAINING_ID={$BUILDER_ARG_TRAINING_ID}" +
                    "&$RUNNER_ARG_PLAN_DATE={$RUNNER_ARG_PLAN_DATE}",
                arguments = listOf(
                    navArgument(BUILDER_ARG_TRAINING_ID) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(RUNNER_ARG_PLAN_DATE) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) {
                TrainingRunnerScreen(onBack = { navController.popBackStack() })
            }
            composable(SettingsRoute) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(PaletteRoute) {
                PaletteScreen(
                    onBack = { navController.popBackStack() },
                    onImport = { navController.navigate(PaletteImportRoute) },
                )
            }
            composable(PaletteImportRoute) {
                PaletteImportScreen(onDone = { navController.popBackStack() })
            }
        }
    }
}

/** 진행 중 트레이닝 복귀용 미니 바(탭바 위). 탭하면 러너로 복귀. */
@Composable
private fun MiniRunnerBar(
    state: TrainingRunState,
    onReturn: () -> Unit,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
) {
    val paused = state.status == RunStatus.PAUSED
    val countdown = state.status == RunStatus.COUNTDOWN
    val label = if (countdown) "시작 준비" else state.currentSegment?.label ?: "트레이닝"
    val timeSec = if (countdown) state.countdownRemainingSec else state.remainingInSegmentSec

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onReturn),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 현재 구간 색 점(앱 전반의 색=페이스 언어와 일관).
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(state.currentSegment?.colorArgb ?: 0xFF9E9E9E.toInt())),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "${formatClock(timeSec)} 남음",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onPauseResume) { Text(if (paused) "재개" else "일시정지") }
            TextButton(onClick = onSkip) { Text("다음") }
        }
    }
}
