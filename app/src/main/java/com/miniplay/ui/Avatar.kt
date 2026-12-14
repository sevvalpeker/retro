package com.miniplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.data.ProfileFrame
import com.miniplay.ui.theme.Pastel
import com.miniplay.ui.theme.UiPrefs

/** Avatar + profil çerçevesi. Hareketli çerçeveler (alev, gökkuşağı, efsane) yavaşça döner. */
@Composable
fun AvatarFrame(avatar: String, frame: ProfileFrame, size: Dp, modifier: Modifier = Modifier) {
    val spin by rememberInfiniteTransition(label = "frame").animateFloat(0f, 360f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "spin")
    val angle = if (frame.animated && !UiPrefs.reduceMotion) spin else 0f
    val cols = frame.colors.map { Color(it) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            val c = Offset(this.size.width / 2, this.size.height / 2)
            val ring = r * if (frame == ProfileFrame.NONE) 0.07f else 0.14f
            rotate(angle, c) {
                drawCircle(Brush.sweepGradient(cols + cols.first(), c), r - ring / 2, c, style = Stroke(ring))
            }
            if (frame == ProfileFrame.LEGEND || frame == ProfileFrame.GOLD) {
                // küçük parıltılar
                for (k in 0 until 4) {
                    val a = Math.toRadians((angle + k * 90).toDouble())
                    drawCircle(Color.White, ring * 0.35f, Offset(c.x + (kotlin.math.cos(a) * (r - ring / 2)).toFloat(), c.y + (kotlin.math.sin(a) * (r - ring / 2)).toFloat()))
                }
            }
        }
        Box(
            Modifier.fillMaxSize(if (frame == ProfileFrame.NONE) 0.86f else 0.74f).clip(CircleShape).background(Pastel.chip),
            contentAlignment = Alignment.Center
        ) { Text(avatar, fontSize = (size.value * 0.4f).sp) }
        if (frame == ProfileFrame.LEGEND) Text("👑", fontSize = (size.value * 0.22f).sp, modifier = Modifier.align(Alignment.TopCenter).offset(y = -(size * 0.08f)))
    }
}
