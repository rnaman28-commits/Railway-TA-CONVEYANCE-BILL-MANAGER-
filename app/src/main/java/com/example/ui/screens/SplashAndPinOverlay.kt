package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldCream
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.RailwayNavy
import com.example.ui.theme.RailwayNavyDeep
import com.example.ui.theme.RailwayNavyElevated
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun RailwaySplashOverlay(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 850, easing = LinearEasing))
        delay(120)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(RailwayNavyElevated, RailwayNavy, RailwayNavyDeep)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 44.dp, horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .border(2.5.dp, BrassGoldLight.copy(alpha = 0.7f), RoundedCornerShape(32.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.railway_ta_icon_1797080797647),
                    contentDescription = "Indian Railways Emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "INDIAN",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                color = BrassGoldLight
            )
            Text(
                text = "RAILWAYS",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                color = BrassGoldCream
            )
            Spacer(modifier = Modifier.height(24.dp))
            LinearProgressIndicator(
                progress = { progress.value },
                color = BrassGoldLight,
                trackColor = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .width(220.dp)
                    .height(8.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Loading App... ${(progress.value * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = BrassGoldCream.copy(alpha = 0.88f)
            )
        }

        Surface(
            color = BrassGoldLight,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Text(
                text = "TA & Conveyance Calculator",
                style = MaterialTheme.typography.labelLarge,
                color = RailwayNavyDeep,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
fun PinAppLockOverlay(
    expectedPin: String,
    onUnlocked: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }
    val shakeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun handleDigit(d: String) {
        if (entered.length >= 4) return
        entered += d
        errorText = ""
        if (entered.length == 4) {
            if (entered == expectedPin) {
                entered = ""
                onUnlocked()
            } else {
                errorText = "Incorrect PIN. Try again."
                scope.launch {
                    listOf(-18f, 18f, -12f, 12f, 0f).forEach { target ->
                        shakeOffset.animateTo(target, tween(55))
                    }
                    entered = ""
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(RailwayNavyElevated, RailwayNavy, RailwayNavyDeep)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BrassGold.copy(alpha = 0.18f))
                        .border(1.dp, BrassGoldLight.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "App Locked",
                        tint = BrassGoldLight,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Railway TA Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Text(
                    text = "Enter your 4-digit PIN to unlock",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )

                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    repeat(4) { index ->
                        val filled = index < entered.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) BrassGoldLight else Color.Transparent)
                                .border(2.dp, BrassGoldLight, CircleShape)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFCA5A5),
                    modifier = Modifier.height(20.dp)
                )
            }

            // Numeric Keypad
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { digit ->
                            PinKeyButton(label = digit, onClick = { handleDigit(digit) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    PinKeyButton(
                        label = "CLR",
                        isAccent = true,
                        onClick = {
                            entered = ""
                            errorText = ""
                        }
                    )
                    PinKeyButton(label = "0", onClick = { handleDigit("0") })
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable { if (entered.isNotEmpty()) entered = entered.dropLast(1) }
                            .testTag("pin_backspace_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Text(
                text = "Indian Railways • Offline Security",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    isAccent: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(onClick = onClick)
            .testTag("pin_key_$label"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = if (isAccent) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineSmall,
            color = if (isAccent) BrassGoldLight else Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}
