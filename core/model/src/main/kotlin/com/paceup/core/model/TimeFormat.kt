package com.paceup.core.model

/** 초를 시계 표기로. 1시간 미만은 `m:ss`, 이상은 `h:mm:ss`. */
fun formatClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val hours = s / 3600
    val minutes = (s % 3600) / 60
    val seconds = s % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/** 페이스(sec/km)를 `m:ss` 표기로. null(쉼)이면 대시. */
fun formatPace(secPerKm: Int?): String =
    if (secPerKm == null) "—" else "%d:%02d".format(secPerKm / 60, secPerKm % 60)

/**
 * `m:ss` / `mm:ss` 문자열을 초로 파싱한다. 형식이 잘못되면 null.
 * 초가 60 이상이어도 분으로 올림해 받는다(예: 5:60 → 6:00).
 * 구간 시간 입력과 팔레트 페이스 입력에 공용으로 쓴다.
 */
fun parseMmSs(text: String): Int? {
    val parts = text.trim().split(":")
    if (parts.size != 2) return null
    val minutes = parts[0].toIntOrNull() ?: return null
    val seconds = parts[1].toIntOrNull() ?: return null
    if (minutes < 0 || seconds < 0) return null
    return minutes * 60 + seconds
}
