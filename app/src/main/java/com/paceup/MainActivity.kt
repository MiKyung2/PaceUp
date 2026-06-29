package com.paceup

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.paceup.core.designsystem.theme.PaceUpTheme
import com.paceup.core.model.formatClock
import com.paceup.core.model.formatPace
import com.paceup.core.service.MetronomeEngine
import com.paceup.core.service.PlaybackService
import com.paceup.core.service.RunStatus
import com.paceup.core.service.TrainingEngine
import com.paceup.core.service.TrainingRunState
import com.paceup.navigation.PaceUpNavHost
import com.paceup.onboarding.BatteryOptimizationOnboarding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var trainingEngine: TrainingEngine

    @Inject
    lateinit var metronomeEngine: MetronomeEngine

    /** PiP(작은 화면) 진입 여부. Compose UI를 컴팩트 표시로 전환하는 데 쓴다. */
    private val inPipMode = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PaceUpTheme {
                val inPip by inPipMode
                val runState by trainingEngine.state.collectAsState()
                val metronomeState by metronomeEngine.state.collectAsState()

                // PiP 액션(재생↔일시정지 라벨/아이콘)을 현재 상태에 맞춰 갱신.
                LaunchedEffect(runState.status, inPip) {
                    if (inPip) updatePipParams(runState)
                }

                if (inPip) {
                    PipRunnerContent(runState)
                } else {
                    // 포그라운드 서비스 알림 노출을 위해 POST_NOTIFICATIONS 요청(Android 13+).
                    val permissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                    ) { /* 거부해도 재생 자체는 동작 */ }
                    LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        PaceUpNavHost(
                            trainingState = runState,
                            metronomePlaying = metronomeState.isPlaying,
                            onMiniPauseResume = { PlaybackService.pauseResumeTraining(applicationContext) },
                            onMiniSkip = { PlaybackService.skipTraining(applicationContext) },
                        )
                    }

                    // 첫 실행 시 배터리 최적화 제외 안내(다이얼로그는 별도 윈도우로 위에 뜸).
                    BatteryOptimizationOnboarding()
                }
            }
        }
    }

    /** 홈/최근 앱으로 이탈할 때, 트레이닝 실행 중이면 작은 화면(PiP)으로 전환. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!trainingEngine.state.value.isActive) return
        if (!hasPipFeature()) return
        runCatching { enterPictureInPictureMode(buildPipParams(trainingEngine.state.value)) }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode.value = isInPictureInPictureMode
    }

    private fun updatePipParams(state: TrainingRunState) {
        if (!hasPipFeature()) return
        runCatching { setPictureInPictureParams(buildPipParams(state)) }
    }

    private fun buildPipParams(state: TrainingRunState): PictureInPictureParams =
        PictureInPictureParams.Builder()
            .setAspectRatio(Rational(1, 1))
            .setActions(buildPipActions(state))
            .build()

    private fun buildPipActions(state: TrainingRunState): List<RemoteAction> {
        val running = state.status == RunStatus.RUNNING
        val pauseResume = remoteAction(
            iconRes = if (running) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            title = if (running) "일시정지" else "재개",
            requestCode = REQ_PAUSE_RESUME,
            action = PlaybackService.ACTION_TRAIN_PAUSE_RESUME,
        )
        val skip = remoteAction(
            iconRes = android.R.drawable.ic_media_next,
            title = "다음 구간",
            requestCode = REQ_SKIP,
            action = PlaybackService.ACTION_TRAIN_SKIP,
        )
        return listOf(pauseResume, skip)
    }

    /** 컨트롤은 기존 [PlaybackService] 경로를 재사용해 단일 진실원을 유지. */
    private fun remoteAction(iconRes: Int, title: String, requestCode: Int, action: String): RemoteAction {
        val intent = Intent(this, PlaybackService::class.java).setAction(action)
        val pendingIntent = PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return RemoteAction(Icon.createWithResource(this, iconRes), title, title, pendingIntent)
    }

    private fun hasPipFeature(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private companion object {
        const val REQ_PAUSE_RESUME = 101
        const val REQ_SKIP = 102
    }
}

/** PiP 전용 컴팩트 화면: 현재 구간 색 배경 + 큰 남은시간 + 페이스. */
@Composable
private fun PipRunnerContent(state: TrainingRunState) {
    val current = state.currentSegment
    val background = Color(current?.colorArgb ?: 0xFF263238.toInt())
    val remaining = if (state.status == RunStatus.COUNTDOWN) {
        state.countdownRemainingSec
    } else {
        state.remainingInSegmentSec
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = current?.label ?: "트레이닝",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = formatClock(remaining),
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${formatPace(current?.paceSecPerKm)} /km",
                color = Color.White,
                fontSize = 12.sp,
            )
            if (state.status == RunStatus.PAUSED) {
                Text(text = "일시정지", color = Color.White, fontSize = 12.sp)
            }
        }
    }
}
