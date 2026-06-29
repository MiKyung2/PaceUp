package com.paceup.feature.training

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 색 타임라인 미리보기(PRD F1.2). 각 구간을 시간 비율대로 색 막대로 그리고,
 * 반복 블록은 펼쳐서 표시한다.
 */
@Composable
fun TrainingTimeline(
    slices: List<TimelineSlice>,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(4.dp)
    if (slices.isEmpty()) {
        Box(
            modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        return
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(24.dp)
            .clip(shape),
    ) {
        slices.forEach { slice ->
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(slice.durationSec.toFloat().coerceAtLeast(0.001f))
                    .background(Color(slice.colorArgb)),
            )
        }
    }
}
