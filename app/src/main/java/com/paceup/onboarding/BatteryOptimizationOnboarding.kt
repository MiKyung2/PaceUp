package com.paceup.onboarding

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private const val PREFS_ONBOARDING = "paceup_onboarding"
private const val KEY_BATTERY_PROMPT_DISMISSED = "battery_prompt_dismissed"

/**
 * 첫 실행 시 배터리 최적화 제외를 안내/요청한다.
 *
 * 화면을 끄고 달리는 동안 포그라운드 서비스/타이머가 Doze·제조사 절전에 눌리면
 * 페이스 알림과 메트로놈 비트 타이밍이 밀린다(PRD F0). 이미 제외돼 있거나
 * 사용자가 한 번 닫았으면 다시 묻지 않는다(반복 알림 방지).
 *
 * 시스템 다이얼로그 호출에는 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 권한이 필요하며
 * 매니페스트에 선언돼 있다.
 */
@Composable
fun BatteryOptimizationOnboarding() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(PREFS_ONBOARDING, Context.MODE_PRIVATE)
    }

    var visible by remember {
        mutableStateOf(
            !context.isIgnoringBatteryOptimizations() &&
                !prefs.getBoolean(KEY_BATTERY_PROMPT_DISMISSED, false),
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        // 시스템 요청 다이얼로그는 결과 코드를 신뢰할 수 없어 상태를 직접 재확인한다.
        // 허용됐으면 다음 실행부터 자동으로 숨겨지고, 거부했으면 더 묻지 않도록 기록한다.
        visible = false
        if (!context.isIgnoringBatteryOptimizations()) {
            prefs.edit().putBoolean(KEY_BATTERY_PROMPT_DISMISSED, true).apply()
        }
    }

    if (!visible) return

    AlertDialog(
        // 바깥 터치로 흘려보내지 않고 명시적 선택을 유도한다.
        onDismissRequest = {},
        title = { Text("정확한 타이밍을 위해") },
        text = {
            Text(
                "화면을 끄고 달리는 동안 페이스 알림과 메트로놈 비트가 밀리지 않으려면 " +
                    "배터리 최적화에서 PaceUp을 제외해야 합니다.",
            )
        },
        confirmButton = {
            TextButton(onClick = { launcher.launch(context.batteryOptimizationRequestIntent()) }) {
                Text("제외 설정")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                visible = false
                prefs.edit().putBoolean(KEY_BATTERY_PROMPT_DISMISSED, true).apply()
            }) {
                Text("나중에")
            }
        },
    )
}

private fun Context.isIgnoringBatteryOptimizations(): Boolean {
    val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
    return powerManager.isIgnoringBatteryOptimizations(packageName)
}

@SuppressLint("BatteryLife") // 정확한 백그라운드 타이밍이 핵심 품질 지표라 직접 요청이 정당함(PRD §6).
private fun Context.batteryOptimizationRequestIntent(): Intent =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:$packageName")
    }
