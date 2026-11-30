package rs.majstor.parkiranje.ui

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import rs.majstor.parkiranje.data.toSerbianCyrillic

private val PlateFont = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))

/** Srpska registarska tablica: plava traka sa "SRB", oznaka mesta, grb sa ćiriličnom oznakom, broj-slova. */
@Composable
fun LicensePlate(
    area: String,
    number: String,
    letters: String,
    modifier: Modifier = Modifier,
    faded: Boolean = false,
) {
    BoxWithConstraints(modifier.aspectRatio(4.4f)) {
        val w = maxWidth
        val density = LocalDensity.current
        val shape = RoundedCornerShape(w * 0.028f)
        val ink = if (faded) Color(0xFFB0B0B0) else Color(0xFF111111)
        val mainSize = with(density) { (w * 0.15f).toSp() }
        Row(
            Modifier
                .fillMaxSize()
                .shadow(6.dp, shape)
                .clip(shape)
                .background(Color.White)
                .border(w * 0.011f, Color(0xFF111111), shape)
                .padding(w * 0.016f),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(w * 0.095f)
                    .clip(RoundedCornerShape(topStart = w * 0.016f, bottomStart = w * 0.016f))
                    .background(PlateBlue),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    "SRB",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = with(density) { (w * 0.033f).toSp() },
                    modifier = Modifier.padding(bottom = w * 0.018f),
                )
            }
            Row(
                Modifier.weight(1f).fillMaxHeight(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(area.ifBlank { "BG" }, fontFamily = PlateFont, fontSize = mainSize, color = ink, maxLines = 1, softWrap = false)
                Spacer(Modifier.width(w * 0.018f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Shield(Modifier.size(w * 0.055f, w * 0.068f), faded)
                    Text(
                        area.ifBlank { "BG" }.toSerbianCyrillic(),
                        fontSize = with(density) { (w * 0.03f).toSp() },
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(w * 0.018f))
                Text(
                    "${number.ifBlank { "000" }}-${letters.ifBlank { "AA" }}",
                    fontFamily = PlateFont, fontSize = mainSize, color = ink, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun Shield(modifier: Modifier, faded: Boolean) {
    val red = if (faded) Color(0xFFE0B4B6) else Color(0xFFC6363C)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.58f)
            cubicTo(w, h * 0.85f, w * 0.7f, h * 0.95f, w / 2, h)
            cubicTo(w * 0.3f, h * 0.95f, 0f, h * 0.85f, 0f, h * 0.58f)
            close()
        }
        drawPath(path, red)
        val bar = w * 0.16f
        drawRect(Color.White, Offset(w / 2 - bar / 2, h * 0.12f), Size(bar, h * 0.72f))
        drawRect(Color.White, Offset(w * 0.16f, h * 0.4f - bar / 2), Size(w * 0.68f, bar))
    }
}
