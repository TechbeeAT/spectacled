package at.techbee.spectacled.screens.core.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

/**
 * A border that fades in while [isHighlighted] and fades out after, used to point out entries the
 * user just created. Null while fully faded out, so the item keeps its normal look.
 */
@Composable
fun rememberHighlightBorder(isHighlighted: Boolean): BorderStroke? {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(isHighlighted) {
        alpha.animateTo(
            targetValue = if (isHighlighted) 1f else 0f,
            animationSpec = tween(durationMillis = if (isHighlighted) 300 else 800)
        )
    }
    return if (alpha.value > 0f)
        BorderStroke(3.dp, MaterialTheme.colorScheme.primary.copy(alpha = alpha.value))
    else
        null
}
