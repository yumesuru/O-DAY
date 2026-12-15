package app.oday.ui

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable

/** 두 장 이상을 저장하기 전에 이어 붙인 이미지를 번호로 넘겨 보는 창(시안의 "저장 미리보기"). */
@Composable
fun ExportPreview(pages: List<Bitmap>, onCancel: () -> Unit, onSave: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    androidx.activity.compose.BackHandler(onBack = onCancel)
    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding().clickable(enabled = false) {}) {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(start = 12.dp, end = 24.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.close, "미리보기 닫기", onCancel, size = 22.dp)
            Text("미리보기", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (pages.size > 1) Text("${page + 1} / ${pages.size}", fontSize = 14.sp, color = C.sub)
        }
        if (pages.size > 1) Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 24.dp, end = 24.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            pages.indices.forEach { i ->
                val on = i == page
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(if (on) C.ink else Color.White).border(1.dp, if (on) C.ink else C.line2, CircleShape)
                        .selectable(on, role = Role.Tab) { page = i },
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else C.ink) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 12.dp), contentAlignment = Alignment.TopCenter) {
            val b = pages[page]
            Image(b.asImageBitmap(), "이미지 ${page + 1}", Modifier.width(288.dp).aspectRatio(b.width.toFloat() / b.height).border(1.dp, C.line2), contentScale = ContentScale.Fit)
        }
        Column(Modifier.fillMaxWidth().drawBehind2().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onSave), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Icon(Icons.download, 20.dp, C.ink)
                Text("${pages.size}개 이미지로 저장", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun Modifier.drawBehind2(): Modifier = this.drawBehind {
    drawLine(C.line, androidx.compose.ui.geometry.Offset(0f, 0.5f), androidx.compose.ui.geometry.Offset(size.width, 0.5f), 1f)
}
