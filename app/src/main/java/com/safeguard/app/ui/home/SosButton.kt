package com.safeguard.app.ui.home

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safeguard.app.R
import com.safeguard.app.ui.theme.RedContainer
import com.safeguard.app.ui.theme.RedDark
import com.safeguard.app.ui.theme.RedPrimary
import kotlinx.coroutines.launch

@Composable
fun SosButton(
    onTap: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val holdProgress = remember { Animatable(0f) }

    fun triggerHaptic(durationMs: Long = 100) {
        val vibrator = context.getSystemService(Vibrator::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(durationMs)
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            triggerHaptic(50)
                            onTap()
                        },
                        onPress = {
                            val animJob = coroutineScope.launch {
                                holdProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 2000, easing = LinearEasing)
                                )
                            }
                            val completed = tryAwaitRelease()
                            animJob.cancel()
                            if (!completed || holdProgress.value >= 0.98f) {
                                triggerHaptic(300)
                                onHold()
                            }
                            holdProgress.snapTo(0f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Animated Canvas drawing the pulsing circle and hold progress arc
            Canvas(modifier = Modifier.size(200.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (size.minDimension / 2f) - 16.dp.toPx()

                // Outer ambient glow ring
                drawCircle(
                    color = RedContainer.copy(alpha = 0.5f),
                    radius = baseRadius + 12.dp.toPx(),
                    center = center
                )

                // Main red button body
                drawCircle(
                    color = RedPrimary,
                    radius = baseRadius,
                    center = center
                )

                // Hold progress border (if held)
                if (holdProgress.value > 0f) {
                    drawArc(
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = holdProgress.value * 360f,
                        useCenter = false,
                        topLeft = Offset(16.dp.toPx(), 16.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - 32.dp.toPx(),
                            size.height - 32.dp.toPx()
                        ),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.sos_button_label),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = Color.White
                )
                if (holdProgress.value > 0f) {
                    Text(
                        text = "HOLD",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (holdProgress.value > 0f) {
                stringResource(R.string.sos_holding_hint)
            } else {
                stringResource(R.string.sos_tap_hint)
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
