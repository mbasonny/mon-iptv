package io.github.mbasonny.moniptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palette AutereTv : nuit profonde + dégradé braise (orange -> magenta)
val Bg = Color(0xFF07090F)
val Surface1 = Color(0xFF0F1320)
val Surface2 = Color(0xFF161B2C)
val Line = Color(0xFF232A40)
val Ink = Color(0xFFF2F4FA)
val Mute = Color(0xFF8D97B0)
val Accent = Color(0xFFFF8A1F)
val Accent2 = Color(0xFFFF2E7E)
val Ok = Color(0xFF34D399)
val BrandGradient = Brush.linearGradient(listOf(Color(0xFFFFB020), Accent, Accent2))
val HeroGradient = Brush.verticalGradient(listOf(Color(0xFF1A1030), Bg))

// Compatibilité avec les écrans existants
val Panel = Surface1
val Brand = Color(0xFF1B2140)

const val APP_NAME = "AutereTv"

@Composable
fun AutereTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Accent, onPrimary = Color.Black, secondary = Accent2,
        background = Bg, surface = Surface1, surfaceVariant = Surface2, onSurface = Ink, onBackground = Ink,
        outline = Line, secondaryContainer = Surface2, onSecondaryContainer = Ink,
    ),
    content = content,
)

/** Logo : carré arrondi en dégradé avec les initiales ATV. */
@Composable
fun AtvLogo(size: Dp = 40.dp) {
    Box(
        Modifier.size(size).background(BrandGradient, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Text("ATV", color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.36f).sp, letterSpacing = (-0.5).sp)
    }
}

/** Contour en dégradé + léger zoom sur l'élément qui a le focus (télécommande). */
fun Modifier.focusBorder(radius: Int = 14): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .scale(if (focused) 1.04f else 1f)
        .then(if (focused) Modifier.border(3.dp, BrandGradient, RoundedCornerShape(radius.dp)) else Modifier)
}
