package com.vidv13.dashcode.ui.codes

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.HorizontalPagerScaffold
import androidx.wear.compose.material3.Text
import com.vidv13.dashcode.data.local.QrCode
import com.vidv13.dashcode.shared.QrEncoder

// The largest square inside a circle is 0.707 of its diameter; anything bigger loses its corners on a round watch
private const val QR_SCREEN_FRACTION = 0.68f

@Composable
fun CodesRoute(viewModel: CodesViewModel = hiltViewModel()) {
    val codes by viewModel.codes.collectAsStateWithLifecycle()
    val isAmbient = rememberIsAmbient()
    if (!codes.isNullOrEmpty()) KeepScreenOn()
    CodesScreen(codes = codes, isAmbient = isAmbient)
}

@Composable
fun CodesScreen(codes: List<QrCode>?, isAmbient: Boolean = false) {
    when {
        codes == null -> Box(Modifier.fillMaxSize().background(Color.Black))
        codes.isEmpty() -> EmptyState()
        else -> CodePager(codes, isAmbient)
    }
}

@Composable
private fun CodePager(codes: List<QrCode>, isAmbient: Boolean) {
    val pagerState = rememberPagerState(pageCount = { codes.size })
    HorizontalPagerScaffold(
        pagerState = pagerState,
        pageIndicator = {
            if (codes.size > 1 && !isAmbient) {
                HorizontalPageIndicator(
                    pagerState = pagerState,
                    selectedColor = Color.Black,
                    unselectedColor = Color.Gray,
                    backgroundColor = Color.White
                )
            }
        }
    ) {
        HorizontalPager(
            state = pagerState,
            rotaryScrollableBehavior = RotaryScrollableDefaults.snapBehavior(pagerState)
        ) { page ->
            codes.getOrNull(page)?.let { CodePage(it, isAmbient) }
        }
    }
}

@Composable
private fun CodePage(code: QrCode, isAmbient: Boolean) {
    val bitmap = remember(code.content) { qrBitmap(code.content) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isAmbient) Color.Black else Color.White),
        contentAlignment = Alignment.Center
    ) {
        val qrSize = minOf(maxWidth, maxHeight) * QR_SCREEN_FRACTION
        if (bitmap == null) {
            Text(
                text = "\"${code.name}\" is too long to show as a QR code",
                color = if (isAmbient) Color.White else Color.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.size(qrSize)
            )
        } else {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR code for ${code.name}",
                filterQuality = FilterQuality.None,
                modifier = Modifier
                    .background(Color.White)
                    .padding(if (isAmbient) 6.dp else 0.dp)
                    .size(qrSize)
            )
        }
        if (!isAmbient) {
            Text(
                text = code.name,
                color = Color.Black,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .fillMaxWidth(0.45f)
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Add a code in the DashCode app on your phone",
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 28.dp)
        )
    }
}

private fun qrBitmap(content: String): Bitmap? {
    val matrix = QrEncoder.encode(content) ?: return null
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}
