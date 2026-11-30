package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ProductVisualStyle

/**
 * Tactile 3D-elevated container with crisp top highlight border and spring press bounce.
 */
@Composable
fun Tactile3DCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 8.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tactile_scale"
    )
    val animatedElevation by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isPressed && onClick != null) 2.dp else elevation,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tactile_elevation"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = animatedElevation,
                shape = shape,
                ambientColor = Color(0xFF0E7C47).copy(alpha = 0.16f),
                spotColor = Color(0xFF0E7C47).copy(alpha = 0.22f)
            )
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent
                    )
                )
            ),
            content = content
        )
    }
}

/**
 * Interactive 3D Tilt Stage: user can drag across the product stage to inspect it in 3D space.
 */
@Composable
fun Interactive3DProductStage(
    visualStyle: ProductVisualStyle,
    accentColor: Color,
    softColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    var targetRotationX by remember { mutableFloatStateOf(0f) }
    var targetRotationY by remember { mutableFloatStateOf(0f) }

    val animRotationX by animateFloatAsState(
        targetValue = targetRotationX,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "rotX"
    )
    val animRotationY by animateFloatAsState(
        targetValue = targetRotationY,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "rotY"
    )
    val density = LocalDensity.current.density

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        targetRotationX = 0f
                        targetRotationY = 0f
                    },
                    onDragCancel = {
                        targetRotationX = 0f
                        targetRotationY = 0f
                    }
                ) { change, dragAmount ->
                    change.consume()
                    targetRotationY = (targetRotationY + dragAmount.x * 0.25f).coerceIn(-18f, 18f)
                    targetRotationX = (targetRotationX - dragAmount.y * 0.25f).coerceIn(-14f, 14f)
                }
            }
            .graphicsLayer {
                rotationX = animRotationX
                rotationY = animRotationY
                cameraDistance = 14f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Product3DVisual(
            visualStyle = visualStyle,
            accentColor = accentColor,
            softColor = softColor,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Combines studio-rendered 3D photography assets with volumetric 3D Canvas objects
 * so every product in AgroBozor looks dimensional and tactile.
 */
@Composable
fun Product3DVisual(
    visualStyle: ProductVisualStyle,
    accentColor: Color,
    softColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val drawableRes = when (visualStyle) {
        ProductVisualStyle.SEEDS_PACK -> R.drawable.img_agro_seeds_3d
        ProductVisualStyle.FERTILIZER_BOTTLE -> R.drawable.img_agro_fertilizer_3d
        ProductVisualStyle.TOOLS_SHEARS -> R.drawable.img_agro_tools_3d
        ProductVisualStyle.HERO_FARM_KIT -> R.drawable.img_hero_agro_3d
        else -> null
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        softColor,
                        accentColor.copy(alpha = 0.14f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle glossy 3D top specular sheen overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.18f),
                                Color.Transparent,
                                accentColor.copy(alpha = 0.08f)
                            )
                        )
                    )
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                draw3DPedestalAndAura(accentColor)
                when (visualStyle) {
                    ProductVisualStyle.DRIP_IRRIGATION_3D -> draw3DDripIrrigation()
                    ProductVisualStyle.APPLE_SAPLING_3D -> draw3DAppleSapling()
                    ProductVisualStyle.SOIL_SENSOR_3D -> draw3DSoilSensor()
                    ProductVisualStyle.TOMATO_HARVEST_3D -> draw3DTomatoHarvest()
                    ProductVisualStyle.STRAWBERRY_BOX_3D -> draw3DStrawberryBox()
                    ProductVisualStyle.NPK_GRANULES_3D -> draw3DNpkBag()
                    ProductVisualStyle.WATERMELON_SEEDS_3D -> draw3DWatermelon()
                    ProductVisualStyle.BRASS_SPRAYER_3D -> draw3DBrassSprayer()
                    else -> Unit
                }
            }
        }
    }
}

private fun DrawScope.draw3DPedestalAndAura(accent: Color) {
    val w = size.width
    val h = size.height
    // Ambient radial glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.45f),
            radius = w * 0.48f
        ),
        center = Offset(w * 0.5f, h * 0.45f),
        radius = w * 0.48f
    )
    // Floating 3D contact shadow oval
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.86f),
            radius = w * 0.34f
        ),
        topLeft = Offset(w * 0.18f, h * 0.79f),
        size = Size(w * 0.64f, h * 0.14f)
    )
}

private fun DrawScope.draw3DWatermelon() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.48f
    val r = minOf(w, h) * 0.31f

    // 3D sphere shading
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF4ADE80), Color(0xFF15803D), Color(0xFF064E3B)),
            center = Offset(cx - r * 0.3f, cy - r * 0.3f),
            radius = r * 1.45f
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    // Watermelon dark stripes following 3D curvature
    for (offset in listOf(-0.45f, 0f, 0.45f)) {
        val path = Path().apply {
            moveTo(cx + r * offset * 0.4f, cy - r * 0.92f)
            quadraticTo(cx + r * offset * 1.35f, cy, cx + r * offset * 0.4f, cy + r * 0.92f)
        }
        drawPath(
            path = path,
            color = Color(0xFF052E16).copy(alpha = 0.45f),
            style = Stroke(width = r * 0.15f, cap = StrokeCap.Round)
        )
    }
    // Glossy 3D highlight
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.6f), Color.Transparent)
        ),
        topLeft = Offset(cx - r * 0.55f, cy - r * 0.62f),
        size = Size(r * 0.55f, r * 0.32f)
    )
    // Cute sprout stem
    drawLine(
        color = Color(0xFF3F6212),
        start = Offset(cx, cy - r * 0.95f),
        end = Offset(cx + r * 0.14f, cy - r * 1.2f),
        strokeWidth = r * 0.12f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.draw3DAppleSapling() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // 3D Terracotta / Eco Pot
    val potPath = Path().apply {
        moveTo(cx - w * 0.18f, h * 0.62f)
        lineTo(cx + w * 0.18f, h * 0.62f)
        lineTo(cx + w * 0.13f, h * 0.84f)
        lineTo(cx - w * 0.13f, h * 0.84f)
        close()
    }
    drawPath(
        path = potPath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFB45309), Color(0xFFF59E0B), Color(0xFF92400E)),
            startX = cx - w * 0.18f,
            endX = cx + w * 0.18f
        )
    )
    // Trunk
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(cx, h * 0.64f),
        end = Offset(cx, h * 0.34f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
    // Layered 3D foliage spheres
    val canopies = listOf(
        Triple(Offset(cx - w * 0.12f, h * 0.38f), w * 0.14f, Color(0xFF15803D)),
        Triple(Offset(cx + w * 0.12f, h * 0.39f), w * 0.13f, Color(0xFF16A34A)),
        Triple(Offset(cx, h * 0.27f), w * 0.17f, Color(0xFF22C55E))
    )
    canopies.forEach { (center, radius, base) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF86EFAC), base, Color(0xFF065F46)),
                center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
                radius = radius * 1.4f
            ),
            radius = radius,
            center = center
        )
    }
    // Glossy 3D red apples
    listOf(
        Offset(cx - w * 0.11f, h * 0.36f),
        Offset(cx + w * 0.08f, h * 0.29f),
        Offset(cx + w * 0.13f, h * 0.42f)
    ).forEach { pos ->
        val ar = w * 0.045f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFCA5A5), Color(0xFFEF4444), Color(0xFF991B1B)),
                center = Offset(pos.x - ar * 0.3f, pos.y - ar * 0.3f),
                radius = ar * 1.4f
            ),
            radius = ar,
            center = pos
        )
    }
}

private fun DrawScope.draw3DDripIrrigation() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f

    // Coiled 3D black-emerald pipe ring
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF334155), Color(0xFF0F172A))
        ),
        radius = minOf(w, h) * 0.28f,
        center = Offset(cx - w * 0.05f, cy + h * 0.04f),
        style = Stroke(width = w * 0.075f)
    )
    drawCircle(
        color = Color(0xFF38BDF8),
        radius = minOf(w, h) * 0.28f,
        center = Offset(cx - w * 0.05f, cy + h * 0.04f),
        style = Stroke(width = w * 0.014f)
    )

    // Floating 3D glossy water droplet
    val dx = cx + w * 0.17f
    val dy = cy - h * 0.16f
    val dropR = w * 0.12f
    val dropPath = Path().apply {
        moveTo(dx, dy - dropR * 1.3f)
        cubicTo(
            dx + dropR * 1.15f, dy - dropR * 0.1f,
            dx + dropR * 1.05f, dy + dropR * 1.1f,
            dx, dy + dropR * 1.1f
        )
        cubicTo(
            dx - dropR * 1.05f, dy + dropR * 1.1f,
            dx - dropR * 1.15f, dy - dropR * 0.1f,
            dx, dy - dropR * 1.3f
        )
        close()
    }
    drawPath(
        path = dropPath,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE0F2FE), Color(0xFF0EA5E9), Color(0xFF0369A1)),
            center = Offset(dx - dropR * 0.3f, dy),
            radius = dropR * 1.6f
        )
    )
}

private fun DrawScope.draw3DSoilSensor() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // Metallic 3D probe rod
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFFE2E8F0), Color(0xFF475569)),
            startX = cx - w * 0.03f,
            endX = cx + w * 0.03f
        ),
        topLeft = Offset(cx - w * 0.028f, h * 0.48f),
        size = Size(w * 0.056f, h * 0.35f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    // 3D Emerald Sensor Head
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF22C55E), Color(0xFF0E7C47))
        ),
        topLeft = Offset(cx - w * 0.16f, h * 0.14f),
        size = Size(w * 0.32f, h * 0.38f),
        cornerRadius = CornerRadius(28f, 28f)
    )
    // Digital LCD screen
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - w * 0.11f, h * 0.19f),
        size = Size(w * 0.22f, h * 0.16f),
        cornerRadius = CornerRadius(14f, 14f)
    )
    // Glowing signal arcs
    drawArc(
        color = Color(0xFF4ADE80),
        startAngle = 215f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - w * 0.06f, h * 0.22f),
        size = Size(w * 0.12f, h * 0.12f),
        style = Stroke(width = 5f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.draw3DTomatoHarvest() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // 3D Wooden Crate
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFD97706), Color(0xFF92400E))
        ),
        topLeft = Offset(cx - w * 0.28f, h * 0.50f),
        size = Size(w * 0.56f, h * 0.30f),
        cornerRadius = CornerRadius(18f, 18f)
    )
    // Crate slats
    drawLine(
        color = Color(0xFF78350F),
        start = Offset(cx - w * 0.26f, h * 0.65f),
        end = Offset(cx + w * 0.26f, h * 0.65f),
        strokeWidth = 5f
    )
    // Glossy 3D tomatoes & apples nestled on top
    val fruits = listOf(
        Triple(Offset(cx - w * 0.14f, h * 0.44f), w * 0.12f, Color(0xFFEF4444)),
        Triple(Offset(cx + w * 0.13f, h * 0.45f), w * 0.115f, Color(0xFFDC2626)),
        Triple(Offset(cx, h * 0.37f), w * 0.135f, Color(0xFFF87171))
    )
    fruits.forEach { (pos, r, tint) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFECACA), tint, Color(0xFF991B1B)),
                center = Offset(pos.x - r * 0.3f, pos.y - r * 0.3f),
                radius = r * 1.45f
            ),
            radius = r,
            center = pos
        )
        drawCircle(
            color = Color(0xFF16A34A),
            radius = r * 0.22f,
            center = Offset(pos.x, pos.y - r * 0.85f)
        )
    }
}

private fun DrawScope.draw3DStrawberryBox() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // Kraft eco box
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFE7D3B5), Color(0xFFC29B6C))
        ),
        topLeft = Offset(cx - w * 0.26f, h * 0.52f),
        size = Size(w * 0.52f, h * 0.28f),
        cornerRadius = CornerRadius(20f, 20f)
    )
    // Glossy 3D strawberries
    listOf(
        Offset(cx - w * 0.13f, h * 0.44f),
        Offset(cx + w * 0.13f, h * 0.44f),
        Offset(cx, h * 0.34f)
    ).forEach { pos ->
        val r = w * 0.115f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFDA4AF), Color(0xFFE11D48), Color(0xFF881337)),
                center = Offset(pos.x - r * 0.3f, pos.y - r * 0.3f),
                radius = r * 1.5f
            ),
            radius = r,
            center = pos
        )
        drawCircle(
            color = Color(0xFF22C55E),
            radius = r * 0.32f,
            center = Offset(pos.x, pos.y - r * 0.78f)
        )
    }
}

private fun DrawScope.draw3DNpkBag() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // 3D Fertilizer sack body
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF0E7C47), Color(0xFF22C55E), Color(0xFF095832)),
            startX = cx - w * 0.22f,
            endX = cx + w * 0.22f
        ),
        topLeft = Offset(cx - w * 0.22f, h * 0.22f),
        size = Size(w * 0.44f, h * 0.58f),
        cornerRadius = CornerRadius(32f, 32f)
    )
    // Golden badge emblem on sack
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309))
        ),
        radius = w * 0.11f,
        center = Offset(cx, h * 0.48f)
    )
    // Floating granules
    listOf(
        Offset(cx + w * 0.25f, h * 0.30f),
        Offset(cx - w * 0.26f, h * 0.36f),
        Offset(cx + w * 0.28f, h * 0.42f)
    ).forEach { pos ->
        drawCircle(
            color = Color(0xFFFBBF24),
            radius = w * 0.032f,
            center = pos
        )
    }
}

private fun DrawScope.draw3DBrassSprayer() {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // Glass lower reservoir
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE0F2FE), Color(0xFFBAE6FD), Color(0xFF7DD3FC)),
            center = Offset(cx - w * 0.06f, h * 0.58f),
            radius = w * 0.25f
        ),
        radius = w * 0.20f,
        center = Offset(cx, h * 0.62f)
    )
    // Brass 3D dome cap
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFF92400E)),
            center = Offset(cx - w * 0.05f, h * 0.36f),
            radius = w * 0.20f
        ),
        radius = w * 0.15f,
        center = Offset(cx, h * 0.42f)
    )
    // Brass nozzle & pump rod
    drawLine(
        color = Color(0xFFB45309),
        start = Offset(cx, h * 0.28f),
        end = Offset(cx, h * 0.18f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFD97706),
        start = Offset(cx + w * 0.08f, h * 0.34f),
        end = Offset(cx + w * 0.27f, h * 0.27f),
        strokeWidth = w * 0.038f,
        cap = StrokeCap.Round
    )
}
