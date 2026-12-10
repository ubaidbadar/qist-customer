package pk.qist.customer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import pk.qist.customer.ui.theme.Canvas
import pk.qist.customer.ui.theme.Divider

/** A transparent glyph reserves the same font-scaled line height as the loaded text. */
@Composable
internal fun SkeletonTypographyLine(width: Dp, height: Dp, style: TextStyle, reserveText: String = "0", onNavy: Boolean = false) {
    Box(contentAlignment = Alignment.CenterStart) {
        Text(reserveText, style = style, color = Color.Transparent)
        SkeletonBar(width, height, onNavy = onNavy)
    }
}

@Composable
internal fun SkeletonBar(width: Dp, height: Dp, shape: Shape = CircleShape, onNavy: Boolean = false) {
    SkeletonBlock(Modifier.widthIn(max = width).fillMaxWidth().height(height), shape, onNavy)
}

@Composable
internal fun SkeletonBlock(modifier: Modifier, shape: Shape = CircleShape, onNavy: Boolean = false) {
    val brush = remember { Brush.horizontalGradient(listOf(Divider, Canvas, Divider)) }
    val fill = if (onNavy) Modifier.background(Color.White.copy(alpha = 0.14f), shape) else Modifier.background(brush, shape)
    Box(modifier.then(fill))
}
