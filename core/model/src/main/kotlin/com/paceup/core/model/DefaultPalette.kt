package com.paceup.core.model

/**
 * 첫 실행 시 시드되는 기본 전역 팔레트(8 페이스 + 쉼색).
 * 회복~스프린트까지 30초 간격으로 촘촘히 깔아 다양한 인터벌을 바로 쓸 수 있게 한다.
 * 슬롯 개수에 상한은 없으며 사용자는 이후 자유롭게 추가·편집한다(PRD F1.3).
 */
object DefaultPalette {
    val slots: List<PaceColor> = listOf(
        PaceColor(id = "recovery", colorArgb = 0xFF009688.toInt(), paceSecPerKm = 420, label = "회복"),
        PaceColor(id = "easy", colorArgb = 0xFF4CAF50.toInt(), paceSecPerKm = 360, label = "이지"),
        PaceColor(id = "steady", colorArgb = 0xFF8BC34A.toInt(), paceSecPerKm = 330, label = "스테디"),
        PaceColor(id = "marathon", colorArgb = 0xFF2196F3.toInt(), paceSecPerKm = 300, label = "마라톤"),
        PaceColor(id = "tempo", colorArgb = 0xFFFF9800.toInt(), paceSecPerKm = 270, label = "템포"),
        PaceColor(id = "threshold", colorArgb = 0xFFFF5722.toInt(), paceSecPerKm = 240, label = "역치"),
        PaceColor(id = "interval", colorArgb = 0xFFF44336.toInt(), paceSecPerKm = 210, label = "인터벌"),
        PaceColor(id = "sprint", colorArgb = 0xFF9C27B0.toInt(), paceSecPerKm = 180, label = "스프린트"),
        PaceColor(id = "rest", colorArgb = 0xFF9E9E9E.toInt(), paceSecPerKm = null, label = "쉼"),
    )
}
