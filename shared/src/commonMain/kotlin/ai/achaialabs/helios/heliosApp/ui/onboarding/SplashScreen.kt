package ai.achaialabs.helios.heliosApp.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Brand palette, taken from the launcher icon (orange solar system on black).
private val SpaceBlack = Color(0xFF000000)
private val SpaceWarm = Color(0xFF1C0B02)
private val SunCore = Color(0xFFFFE0B2)
private val SunGold = Color(0xFFFFB300)
private val SunOrange = Color(0xFFFF6D00)
private val SunDeep = Color(0xFFE64A19)

/** How long the finished intro stays on screen before handing off to the app. */
private const val SPLASH_HOLD_MS = 500L

private const val WORDMARK = "HELIOS"

private class Star(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val speed: Float
)

private class Orbit(
    val radiusX: Float, // fraction of the system's half-width
    val radiusY: Float,
    val planetRadius: Float, // fraction of the system's half-width
    val periodScale: Float, // planet speed multiplier
    val startAngle: Float,
    val ringed: Boolean
)

private val orbits = listOf(
    Orbit(0.40f, 0.17f, 0.045f, 1.6f, 0.6f, ringed = false),
    Orbit(0.64f, 0.28f, 0.065f, 1.0f, 2.4f, ringed = true),
    Orbit(0.90f, 0.39f, 0.055f, 0.65f, 4.4f, ringed = false)
)

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    // ---- One-shot intro timeline ----
    val sunScale = remember { Animatable(0f) }
    val orbitDraw = remember { Animatable(0f) }
    val planets = remember { Animatable(0f) }
    val wordmark = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val sceneFade = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // App start-up (DI, SDK init) blocks the main thread for a while. Wait
        // until frames are really being drawn, otherwise the intro plays
        // "behind" the frozen first frame and is mostly skipped.
        repeat(3) { withFrameNanos { } }

        // Ends when every intro animation has finished, then holds briefly.
        coroutineScope {
            runIntro(sceneFade, sunScale, orbitDraw, planets, wordmark, tagline)
        }
        delay(SPLASH_HOLD_MS)
        onSplashFinished()
    }

    SplashContent(sceneFade, sunScale, orbitDraw, planets, wordmark, tagline)
}

private fun CoroutineScope.runIntro(
    sceneFade: Animatable<Float, *>,
    sunScale: Animatable<Float, *>,
    orbitDraw: Animatable<Float, *>,
    planets: Animatable<Float, *>,
    wordmark: Animatable<Float, *>,
    tagline: Animatable<Float, *>
) {
        launch { sceneFade.animateTo(1f, tween(600)) }
        launch {
            sunScale.animateTo(
                1f,
                spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessVeryLow)
            )
        }
        launch {
            delay(150)
            orbitDraw.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
        launch {
            delay(650)
            planets.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
        launch {
            delay(800)
            wordmark.animateTo(1f, tween(900, easing = LinearEasing))
        }
        launch {
            delay(1400)
            tagline.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
}

@Composable
private fun SplashContent(
    sceneFade: Animatable<Float, *>,
    sunScale: Animatable<Float, *>,
    orbitDraw: Animatable<Float, *>,
    planets: Animatable<Float, *>,
    wordmark: Animatable<Float, *>,
    tagline: Animatable<Float, *>
) {

    // ---- Continuous motion (read only in draw / graphicsLayer lambdas) ----
    val infinite = rememberInfiniteTransition(label = "splash")
    val orbitTime by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "orbitTime"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "twinkle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val raysRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing)),
        label = "rays"
    )
    val shine by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "shine"
    )

    val stars = remember {
        val random = Random(42)
        List(110) {
            Star(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = 0.5f + random.nextFloat() * 1.3f,
                phase = random.nextFloat() * (2 * PI).toFloat(),
                speed = 0.6f + random.nextFloat() * 1.2f
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceBlack)
    ) {
        // Background: warm nebula glow + twinkling starfield
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = sceneFade.value }
        ) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SunDeep.copy(alpha = 0.22f + 0.06f * pulse),
                        SpaceWarm.copy(alpha = 0.6f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.40f),
                    radius = size.maxDimension * 0.62f
                )
            )
            val density = density
            stars.forEach { star ->
                val glow = 0.5f + 0.5f * sin(twinkle * star.speed + star.phase)
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f + 0.68f * glow),
                    radius = star.radius * density,
                    center = Offset(star.x * size.width, star.y * size.height)
                )
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
        // Fits portrait, landscape and tablets: bounded by width and by height.
        val systemWidth = minOf(maxWidth * 0.86f, maxHeight * 0.45f * 1.15f, 440.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated solar system
            Canvas(
                modifier = Modifier
                    .width(systemWidth)
                    .aspectRatio(1.15f)
            ) {
                drawSolarSystem(
                    sunScale = sunScale.value,
                    orbitDraw = orbitDraw.value,
                    planetsAlpha = planets.value,
                    orbitTime = orbitTime,
                    pulse = pulse,
                    raysRotation = raysRotation,
                    twinkle = twinkle
                )
            }

            Spacer(Modifier.height(20.dp))

            // Wordmark: letters rise in one by one, then a light sweep runs across them
            Row(
                modifier = Modifier
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val sweep = shine * size.width
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    SunOrange,
                                    SunGold,
                                    Color.White,
                                    SunGold,
                                    SunOrange
                                ),
                                start = Offset(sweep - size.width * 0.6f, 0f),
                                end = Offset(sweep + size.width * 0.6f, size.height)
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    }
            ) {
                WORDMARK.forEachIndexed { index, letter ->
                    Text(
                        text = letter.toString(),
                        style = TextStyle(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 10.sp,
                            color = SunOrange
                        ),
                        modifier = Modifier.graphicsLayer {
                            val steps = WORDMARK.length + 2f
                            val local = (wordmark.value * steps - index).coerceIn(0f, 1f)
                            alpha = local
                            translationY = (1f - local) * 28.dp.toPx()
                            val scale = 0.6f + 0.4f * local
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "AI PROMPTS · IMAGES · VIDEOS",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 3.sp,
                    color = Color.White.copy(alpha = 0.6f)
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = tagline.value
                    translationY = (1f - tagline.value) * 12.dp.toPx()
                }
            )
        }
        }

        // Bottom branding
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer {
                    alpha = tagline.value
                    translationY = (1f - tagline.value) * 20.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "from",
                style = TextStyle(
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.35f)
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "ACHAIALABS",
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp,
                    color = SunOrange.copy(alpha = 0.85f)
                )
            )
        }
    }
}

private fun DrawScope.drawSolarSystem(
    sunScale: Float,
    orbitDraw: Float,
    planetsAlpha: Float,
    orbitTime: Float,
    pulse: Float,
    raysRotation: Float,
    twinkle: Float
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val half = size.width / 2f
    val tilt = -18f
    val sunRadius = half * 0.15f

    // Planet positions on their tilted ellipses. Planets with sin < 0 are
    // "behind" the sun and are drawn before it, the rest after it.
    val planetStates = orbits.map { orbit ->
        val angle = orbitTime * orbit.periodScale + orbit.startAngle
        val local = Offset(
            center.x + cos(angle) * orbit.radiusX * half,
            center.y + sin(angle) * orbit.radiusY * half
        )
        Triple(orbit, local, sin(angle) >= 0f)
    }

    withTransform({ rotate(tilt, center) }) {
        // Orbit rings, drawn progressively
        orbits.forEachIndexed { index, orbit ->
            val local = ((orbitDraw * 1.4f) - index * 0.2f).coerceIn(0f, 1f)
            if (local > 0f) {
                drawArc(
                    color = SunOrange.copy(alpha = 0.45f),
                    startAngle = 90f,
                    sweepAngle = 360f * local,
                    useCenter = false,
                    topLeft = Offset(
                        center.x - orbit.radiusX * half,
                        center.y - orbit.radiusY * half
                    ),
                    size = Size(orbit.radiusX * half * 2, orbit.radiusY * half * 2),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }

        planetStates.filter { !it.third }.forEach { (orbit, pos, _) ->
            drawPlanet(orbit, pos, half, planetsAlpha, front = false)
        }
    }

    drawSun(center, sunRadius, sunScale, pulse, raysRotation)

    withTransform({ rotate(tilt, center) }) {
        planetStates.filter { it.third }.forEach { (orbit, pos, _) ->
            drawPlanet(orbit, pos, half, planetsAlpha, front = true)
        }
    }

    // Four-point sparkles, like the ones on the launcher icon
    val sparkles = listOf(
        Triple(Offset(0.12f, 0.16f), 0.040f, 0f),
        Triple(Offset(0.88f, 0.22f), 0.030f, 1.7f),
        Triple(Offset(0.18f, 0.86f), 0.028f, 3.1f),
        Triple(Offset(0.84f, 0.82f), 0.036f, 4.6f)
    )
    sparkles.forEach { (pos, sizeFraction, phase) ->
        val glow = 0.5f + 0.5f * sin(twinkle * 1.3f + phase)
        drawSparkle(
            center = Offset(pos.x * size.width, pos.y * size.height),
            radius = sizeFraction * size.width * (0.7f + 0.3f * glow) * planetsAlpha,
            color = SunGold.copy(alpha = (0.35f + 0.65f * glow) * planetsAlpha)
        )
    }
}

private fun DrawScope.drawSun(
    center: Offset,
    radius: Float,
    scale: Float,
    pulse: Float,
    raysRotation: Float
) {
    if (scale <= 0f) return
    val r = radius * scale

    // Outer corona
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                SunOrange.copy(alpha = 0.55f),
                SunDeep.copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = center,
            radius = r * (3.4f + 0.5f * pulse)
        ),
        radius = r * (3.4f + 0.5f * pulse),
        center = center
    )

    // Slowly rotating rays
    rotate(raysRotation, center) {
        val rayCount = 12
        repeat(rayCount) { i ->
            val angle = (2 * PI * i / rayCount).toFloat()
            val long = i % 2 == 0
            val inner = r * 1.35f
            val outer = r * (if (long) 2.05f else 1.7f) + r * 0.15f * pulse
            drawLine(
                color = SunGold.copy(alpha = if (long) 0.7f else 0.45f),
                start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                strokeWidth = r * 0.08f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }

    // Sun body
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(SunCore, SunGold, SunOrange, SunDeep),
            center = Offset(center.x - r * 0.3f, center.y - r * 0.3f),
            radius = r * 1.3f
        ),
        radius = r,
        center = center
    )
}

private fun DrawScope.drawPlanet(
    orbit: Orbit,
    pos: Offset,
    half: Float,
    alpha: Float,
    front: Boolean
) {
    if (alpha <= 0f) return
    val r = orbit.planetRadius * half * (0.4f + 0.6f * alpha)
    // Planets behind the sun are slightly dimmer for depth
    val depth = if (front) 1f else 0.7f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                SunGold.copy(alpha = alpha * depth),
                SunOrange.copy(alpha = alpha * depth),
                SunDeep.copy(alpha = alpha * depth)
            ),
            center = Offset(pos.x - r * 0.35f, pos.y - r * 0.35f),
            radius = r * 1.4f
        ),
        radius = r,
        center = pos
    )

    if (orbit.ringed) {
        drawOval(
            color = SunGold.copy(alpha = 0.85f * alpha * depth),
            topLeft = Offset(pos.x - r * 2f, pos.y - r * 0.55f),
            size = Size(r * 4f, r * 1.1f),
            style = Stroke(width = r * 0.22f)
        )
    }
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    if (radius <= 0f) return
    val inner = radius * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
        quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
        quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
        quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}
