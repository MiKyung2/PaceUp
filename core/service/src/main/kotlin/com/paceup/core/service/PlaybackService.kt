package com.paceup.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.media.session.MediaButtonReceiver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 메트로놈/트레이닝 재생을 화면 꺼짐·Doze에서도 유지하는 포그라운드 서비스.
 *
 * - [MetronomeEngine]·[TrainingEngine]을 구동하고 상태를 알림에 반영한다.
 * - 트레이닝 세션이 활성이면 알림/세션은 트레이닝(현재 구간·남은시간 + 일시정지/스킵/정지)을
 *   우선 표시하고, 아니면 메트로놈을 표시한다. 둘은 동시에 울릴 수 있다.
 * - [MediaSessionCompat]으로 잠금화면 transport(재생·일시정지·정지·다음구간)를 노출한다.
 */
@AndroidEntryPoint
class PlaybackService : Service() {

    @Inject
    lateinit var metronomeEngine: MetronomeEngine

    @Inject
    lateinit var trainingEngine: TrainingEngine

    private lateinit var mediaSession: MediaSessionCompat
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isForeground = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        mediaSession = MediaSessionCompat(this, "PaceUpPlayback").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = onTransportPlay()
                override fun onPause() = onTransportPause()
                override fun onStop() = onTransportStop()
                override fun onSkipToNext() = trainingEngine.skip()
            })
            isActive = true
        }

        // 두 엔진 상태를 합쳐 알림·세션을 갱신하고, 둘 다 멈추면 포그라운드를 내린다.
        scope.launch {
            combine(metronomeEngine.state, trainingEngine.state) { metronome, training ->
                metronome to training
            }.collect { (metronome, training) ->
                mediaSession.setPlaybackState(buildPlaybackState(isAnythingPlaying(metronome, training)))
                if (isForeground) {
                    if (!metronome.isPlaying && !training.isActive) {
                        stopForegroundCompat()
                        stopSelf()
                    } else {
                        notificationManager.notify(NOTIFICATION_ID, buildNotification(metronome, training))
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Intent.ACTION_MEDIA_BUTTON ->
                MediaButtonReceiver.handleIntent(mediaSession, intent)

            ACTION_TRAIN_SHOW -> goForeground()
            ACTION_TRAIN_PAUSE_RESUME -> trainingEngine.togglePauseResume()
            ACTION_TRAIN_SKIP -> trainingEngine.skip()
            ACTION_TRAIN_STOP -> {
                trainingEngine.stop()
                stopIfIdle()
            }

            else -> handleMetronomeAction(intent?.action ?: ACTION_PLAY)
        }
        return START_STICKY
    }

    // ---- 메트로놈 경로(기존 동작 유지) ----

    private fun handleMetronomeAction(action: String) {
        when (action) {
            ACTION_PLAY -> {
                metronomeEngine.start()
                goForeground()
            }
            ACTION_PAUSE -> {
                metronomeEngine.stop()
                notificationManager.notify(
                    NOTIFICATION_ID,
                    buildNotification(metronomeEngine.state.value, trainingEngine.state.value),
                )
            }
            ACTION_STOP -> {
                metronomeEngine.stop()
                stopIfIdle()
            }
        }
    }

    // ---- 잠금화면 transport 라우팅(활성 세션 우선: 트레이닝 > 메트로놈) ----

    private fun onTransportPlay() {
        if (trainingEngine.state.value.isActive) trainingEngine.resume() else handleMetronomeAction(ACTION_PLAY)
    }

    private fun onTransportPause() {
        if (trainingEngine.state.value.isActive) trainingEngine.pause() else handleMetronomeAction(ACTION_PAUSE)
    }

    private fun onTransportStop() {
        if (trainingEngine.state.value.isActive) {
            trainingEngine.stop()
            stopIfIdle()
        } else {
            handleMetronomeAction(ACTION_STOP)
        }
    }

    private fun goForeground() {
        // Android 12+ 는 백그라운드에서의 포그라운드 시작을 제약한다
        // (ForegroundServiceStartNotAllowedException). 크래시 대신 알림만 갱신하고
        // 재생 자체는 엔진이 이미 구동 중이므로 유지된다.
        try {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(metronomeEngine.state.value, trainingEngine.state.value),
            )
            isForeground = true
        } catch (e: Exception) {
            android.util.Log.e(TAG, "포그라운드 시작 실패", e)
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(metronomeEngine.state.value, trainingEngine.state.value),
            )
        }
    }

    private fun stopIfIdle() {
        if (!metronomeEngine.state.value.isPlaying && !trainingEngine.state.value.isActive) {
            stopForegroundCompat()
            stopSelf()
        } else {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(metronomeEngine.state.value, trainingEngine.state.value),
            )
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        isForeground = false
    }

    private fun isAnythingPlaying(metronome: MetronomeState, training: TrainingRunState): Boolean =
        if (training.isActive) training.status == RunStatus.RUNNING || training.status == RunStatus.COUNTDOWN
        else metronome.isPlaying

    // ---- 알림 ----

    private fun buildNotification(metronome: MetronomeState, training: TrainingRunState): Notification =
        if (training.isActive) buildTrainingNotification(training) else buildMetronomeNotification(metronome)

    private fun buildTrainingNotification(training: TrainingRunState): Notification {
        val running = training.status == RunStatus.RUNNING
        val text = when (training.status) {
            RunStatus.COUNTDOWN -> "시작 ${training.countdownRemainingSec}초 전"
            RunStatus.PAUSED -> "${training.currentSegment?.label ?: ""} · 일시정지"
            else -> "${training.currentSegment?.label ?: ""} · 남음 ${mmss(training.remainingInSegmentSec)}"
        }
        val pauseResume = NotificationCompat.Action(
            if (running) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (running) "일시정지" else "재개",
            servicePendingIntent(ACTION_TRAIN_PAUSE_RESUME),
        )
        val skip = NotificationCompat.Action(
            android.R.drawable.ic_media_next,
            "다음 구간",
            servicePendingIntent(ACTION_TRAIN_SKIP),
        )
        val stop = NotificationCompat.Action(
            android.R.drawable.ic_menu_close_clear_cancel,
            "종료",
            servicePendingIntent(ACTION_TRAIN_STOP),
        )
        return baseNotificationBuilder(
            title = training.trainingName.ifBlank { "트레이닝" },
            text = text,
            isOngoing = running,
            openRunner = true,
        )
            .addAction(pauseResume)
            .addAction(skip)
            .addAction(stop)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun buildMetronomeNotification(metronome: MetronomeState): Notification {
        val playing = metronome.isPlaying
        val toggle = if (playing) {
            NotificationCompat.Action(
                android.R.drawable.ic_media_pause,
                "Pause",
                servicePendingIntent(ACTION_PAUSE),
            )
        } else {
            NotificationCompat.Action(
                android.R.drawable.ic_media_play,
                "Play",
                servicePendingIntent(ACTION_PLAY),
            )
        }
        val stop = NotificationCompat.Action(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
            servicePendingIntent(ACTION_STOP),
        )
        return baseNotificationBuilder(
            title = "Metronome",
            text = "${metronome.spm} spm${if (playing) "" else " · paused"}",
            isOngoing = playing,
            openRunner = false,
        )
            .addAction(toggle)
            .addAction(stop)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1),
            )
            .build()
    }

    private fun baseNotificationBuilder(
        title: String,
        text: String,
        isOngoing: Boolean,
        openRunner: Boolean,
    ) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(contentPendingIntent(openRunner))
            .setOngoing(isOngoing)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

    private fun buildPlaybackState(isPlaying: Boolean): PlaybackStateCompat =
        PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_STOP or
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT,
            )
            .setState(
                if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN,
                1.0f,
            )
            .build()

    private fun servicePendingIntent(action: String): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).setAction(action)
        return PendingIntent.getService(this, action.hashCode(), intent, PENDING_INTENT_FLAGS)
    }

    private fun contentPendingIntent(openRunner: Boolean): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        // 살아있는 인스턴스를 재사용해 onNewIntent 로 신호가 전달되도록 한다.
        launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (openRunner) launch.putExtra(EXTRA_OPEN_RUNNER, true)
        // PendingIntent 동일성은 extra 를 구분하지 않으므로 요청 코드로 두 변형을 분리한다.
        val requestCode = if (openRunner) 1 else 0
        return PendingIntent.getActivity(this, requestCode, launch, PENDING_INTENT_FLAGS)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Playback",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Metronome / training playback controls"
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private val notificationManager: NotificationManager
        get() = getSystemService()!!

    override fun onDestroy() {
        scope.cancel()
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun mmss(totalSec: Int): String {
        val s = totalSec.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }

    companion object {
        private const val TAG = "PlaybackService"
        private const val CHANNEL_ID = "playback"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_PLAY = "com.paceup.action.PLAY"
        const val ACTION_PAUSE = "com.paceup.action.PAUSE"
        const val ACTION_STOP = "com.paceup.action.STOP"

        const val ACTION_TRAIN_SHOW = "com.paceup.action.TRAIN_SHOW"
        const val ACTION_TRAIN_PAUSE_RESUME = "com.paceup.action.TRAIN_PAUSE_RESUME"
        const val ACTION_TRAIN_SKIP = "com.paceup.action.TRAIN_SKIP"
        const val ACTION_TRAIN_STOP = "com.paceup.action.TRAIN_STOP"

        /**
         * 트레이닝 알림 탭 시 시작 화면(달력)이 아니라 진행 중 러너로 복귀시키기 위한 신호.
         * 콘텐츠 인텐트에 실어 보내면 MainActivity 가 onCreate/onNewIntent 에서 읽어 navigate 한다.
         */
        const val EXTRA_OPEN_RUNNER = "com.paceup.extra.OPEN_RUNNER"

        private val PENDING_INTENT_FLAGS =
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        // ---- 메트로놈 ----
        fun play(context: Context) {
            context.startForegroundService(
                Intent(context, PlaybackService::class.java).setAction(ACTION_PLAY),
            )
        }

        fun pause(context: Context) {
            context.startService(Intent(context, PlaybackService::class.java).setAction(ACTION_PAUSE))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, PlaybackService::class.java).setAction(ACTION_STOP))
        }

        // ---- 트레이닝(엔진은 호출 측에서 먼저 start 한 뒤 서비스를 띄운다) ----
        fun showTraining(context: Context) {
            context.startForegroundService(
                Intent(context, PlaybackService::class.java).setAction(ACTION_TRAIN_SHOW),
            )
        }

        fun pauseResumeTraining(context: Context) {
            context.startService(
                Intent(context, PlaybackService::class.java).setAction(ACTION_TRAIN_PAUSE_RESUME),
            )
        }

        fun skipTraining(context: Context) {
            context.startService(Intent(context, PlaybackService::class.java).setAction(ACTION_TRAIN_SKIP))
        }

        fun stopTraining(context: Context) {
            context.startService(Intent(context, PlaybackService::class.java).setAction(ACTION_TRAIN_STOP))
        }
    }
}
