package io.github.mbasonny.moniptv.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Accent = Color(0xFFFFB020)
val Brand = Color(0xFF0B1F4B)
val Bg = Color(0xFF0A0F1D)
val Panel = Color(0xFF111A2E)
val Mute = Color(0xFF9AA6BF)

/** Contour accent + léger zoom sur l'élément qui a le focus (télécommande). */
fun Modifier.focusBorder(radius: Int = 12): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .scale(if (focused) 1.04f else 1f)
        .border(3.dp, if (focused) Accent else Color.Transparent, RoundedCornerShape(radius.dp))
}
