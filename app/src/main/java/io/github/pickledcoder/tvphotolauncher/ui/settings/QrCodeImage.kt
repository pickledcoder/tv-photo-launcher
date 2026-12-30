package io.github.pickledcoder.tvphotolauncher.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** Renders a scannable QR code for TV sign-in and Google Photos Picker URLs. */
@Composable
fun QrCodeImage(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
) {
    val bitmap =
        remember(content) {
            runCatching {
                val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 360, 360)
                val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565)
                for (x in 0 until matrix.width) {
                    for (y in 0 until matrix.height) {
                        bmp.setPixel(
                            x,
                            y,
                            if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE,
                        )
                    }
                }
                bmp.asImageBitmap()
            }.getOrNull()
        }

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(8.dp),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "QR Code",
                modifier = Modifier.size(size),
            )
        }
    }
}
