package com.example.daylens.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Forest = Color(0xFF466A50)
val Ink = Color(0xFF1B1E1A)
val Sage = Color(0xFFB9CFB9)
val Parchment = Color(0xFFFAF8F3)
val Muted = Color(0xFF55574F)
val Violet = Color(0xFF87769A)
val Clay = Color(0xFFC87C60)
val Night = Color(0xFF191D1A)
val NightGreen = Color(0xFFA4C8AC)

object DaylensSpace {
    val Small = 8.dp
    val Medium = 16.dp
    val Large = 24.dp
    val Screen = 20.dp
    val Card = 20.dp
}

val DaylensShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
