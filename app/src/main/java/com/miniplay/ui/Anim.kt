package com.miniplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.delay

/*
 * Uygulama genelinde kullanılan küçük animasyon yardımcıları.
 */

/** Basılınca hafifçe küçülüp bırakınca yaylanarak geri gelir. interactionSource'u tıklanabilir öğeyle paylaş. */
fun Modifier.pressBounce(interactionSource: MutableInteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressBounce"
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Ekran açılınca öğelerin sırayla aşağıdan süzülerek gelmesi. [index] gecikmeyi belirler. */
fun Modifier.enterStagger(index: Int): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(40L * index)
        progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 40f * density // 40dp aşağıdan
    }
}

/**
 * Sayarak değişen sayı (coin, skor). Artınca kısa bir "nabız" büyümesi yapar.
 */
@Composable
fun AnimatedCounter(
    value: Int,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Bold,
    prefix: String = "",
    modifier: Modifier = Modifier
) {
    val shown by animateIntAsState(value, tween(durationMillis = 450, easing = FastOutSlowInEasing), label = "counter")
    val pulse = remember { Animatable(1f) }
    var last by remember { mutableIntStateOf(value) }
    LaunchedEffect(value) {
        if (value > last) {
            pulse.snapTo(1f)
            pulse.animateTo(1.18f, tween(110))
            pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
        last = value
    }
    Text(
        "$prefix$shown",
        color = color,
        style = TextStyle(fontSize = fontSize, fontWeight = fontWeight),
        modifier = modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
    )
}
