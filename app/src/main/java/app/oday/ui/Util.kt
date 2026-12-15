package app.oday.ui

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.composed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription

fun Modifier.drawWithLine(): Modifier = this.drawBehind {
    drawLine(C.line, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), strokeWidth = 1f)
}

fun SemanticsPropertyReceiver.contentDescription2(text: String) { contentDescription = text }

fun Modifier.horizontalScroll2(): Modifier = this.composed { this.horizontalScroll(rememberScrollState()) }

/** 키(예: 글자 종류 탭)마다 스크롤 위치를 따로 기억하는 가로 스크롤. 탭을 바꿨다 돌아와도 각자의 위치가 남는다. */
fun Modifier.horizontalScrollPer(key: Any): Modifier = this.composed {
    val states = remember { HashMap<Any, androidx.compose.foundation.ScrollState>() }
    this.horizontalScroll(states.getOrPut(key) { androidx.compose.foundation.ScrollState(0) })
}

/** 점선 알약 테두리(1dp). */
fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color): Modifier = this.drawBehind {
    val sw = 1.dp.toPx()
    drawRoundRect(
        color, topLeft = Offset(sw / 2, sw / 2), size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
        style = androidx.compose.ui.graphics.drawscope.Stroke(sw, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}
