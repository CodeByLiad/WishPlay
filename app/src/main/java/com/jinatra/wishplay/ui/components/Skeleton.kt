package com.jinatra.wishplay.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A grey shape with a light passing over it, standing where content is still loading. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    val x by rememberInfiniteTransition(label = "skeleton").animateFloat(
        -1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "shine"
    )
    Box(modifier.clip(RoundedCornerShape(corner)).drawBehind {
        drawRect(Color(0x2A8A8A96))
        drawRect(Brush.linearGradient(
            listOf(Color.Transparent, Color(0x33FFFFFF), Color.Transparent),
            start = Offset(size.width * x - size.width / 2, 0f), end = Offset(size.width * x + size.width / 2, size.height)
        ))
    })
}

/** The shape of one game row: cover, two lines and a button. */
@Composable
fun SkeletonRow(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp).semantics { contentDescription = "Loading" }, verticalAlignment = Alignment.CenterVertically) {
        Skeleton(Modifier.size(56.dp, 68.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Skeleton(Modifier.fillMaxWidth(.8f).height(16.dp), 8.dp)
            Skeleton(Modifier.fillMaxWidth(.45f).height(12.dp), 6.dp)
        }
        Skeleton(Modifier.size(56.dp, 34.dp), 17.dp)
    }
}
