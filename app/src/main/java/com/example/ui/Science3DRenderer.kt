package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.data.model.Science3DAtmosphere
import com.example.data.model.Science3DPart
import com.example.data.model.Science3DScene
import com.example.data.model.Science3DShape
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Projected3DPart(
    val part: Science3DPart,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val sr: Float,
    val wx: Float,
    val wy: Float,
    val wz: Float,
)

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class ProjectedVec3(val sx: Float, val sy: Float, val sz: Float, val wx: Float, val wy: Float, val wz: Float)

private data class StarSeed(val x: Float, val y: Float, val z: Float, val size: Float, val phase: Float)

private data class NucleonSeed(val x: Float, val y: Float, val z: Float, val isProton: Boolean)

private val StarFieldSeeds: List<StarSeed> = List(75) { i ->
    val s1 = sin((i + 1) * 12.9898f) * 43758.545f
    val s2 = sin((i + 1) * 78.233f) * 24634.634f
    val s3 = sin((i + 1) * 39.425f) * 19283.412f
    val f1 = s1 - kotlin.math.floor(s1)
    val f2 = s2 - kotlin.math.floor(s2)
    val f3 = s3 - kotlin.math.floor(s3)
    StarSeed(
        x = (f1 - 0.5f) * 3.4f,
        y = (f2 - 0.5f) * 2.6f,
        z = (f3 - 0.5f) * 2.6f,
        size = 1.2f + (i % 4) * 0.65f,
        phase = i * 0.43f,
    )
}

private val NucleusClusterSeeds: List<NucleonSeed> = listOf(
    NucleonSeed(0f, 0f, 0f, true),
    NucleonSeed(0.38f, 0.14f, 0.22f, false),
    NucleonSeed(-0.36f, -0.16f, 0.24f, true),
    NucleonSeed(0.12f, -0.38f, -0.22f, false),
    NucleonSeed(-0.18f, 0.36f, -0.20f, true),
    NucleonSeed(0.28f, -0.22f, 0.34f, true),
    NucleonSeed(-0.30f, 0.24f, 0.30f, false),
    NucleonSeed(0.34f, 0.26f, -0.26f, false),
    NucleonSeed(-0.34f, -0.26f, -0.28f, true),
    NucleonSeed(0.04f, 0.44f, 0.12f, false),
    NucleonSeed(-0.04f, -0.44f, 0.14f, true),
    NucleonSeed(0.02f, 0.04f, -0.44f, false),
)

@Composable
fun RealisticScience3DViewport(
    scene: Science3DScene,
    selectedPartId: String?,
    yaw: Float,
    pitch: Float,
    zoom: Float,
    animTime: Float,
    explodeFactor: Float,
    xRayMode: Boolean,
    showLabels: Boolean,
    onRotateAndZoom: (deltaYaw: Float, deltaPitch: Float, zoomFactor: Float) -> Unit,
    onTapPart: (Science3DPart) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    var projectedCache by remember { mutableStateOf<List<Projected3DPart>>(emptyList()) }

    val bgBrush = remember(scene.atmosphere) {
        when (scene.atmosphere) {
            Science3DAtmosphere.SPACE_COSMOS -> Brush.radialGradient(
                colors = listOf(Color(0xFF101D38), Color(0xFF060B17), Color(0xFF02040A)),
            )
            Science3DAtmosphere.QUANTUM_LAB -> Brush.verticalGradient(
                colors = listOf(Color(0xFF071326), Color(0xFF0D213F), Color(0xFF06101E)),
            )
            Science3DAtmosphere.ANATOMY_BIO -> Brush.radialGradient(
                colors = listOf(Color(0xFF132A2E), Color(0xFF0A171C), Color(0xFF050B0E)),
            )
            Science3DAtmosphere.OPTICS_DARK -> Brush.verticalGradient(
                colors = listOf(Color(0xFF0A0C16), Color(0xFF111626), Color(0xFF070910)),
            )
            Science3DAtmosphere.CHEMISTRY_STUDIO -> Brush.radialGradient(
                colors = listOf(Color(0xFF132242), Color(0xFF0A1328), Color(0xFF050914)),
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .pointerInput(scene.id) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    onRotateAndZoom(pan.x * 0.0105f, pan.y * 0.0105f, gestureZoom)
                }
            }
            .pointerInput(scene.id) {
                detectTapGestures { tapOffset ->
                    val hit = projectedCache
                        .sortedByDescending { it.sz }
                        .firstOrNull { proj ->
                            val hitR = (proj.sr + 26f).coerceAtLeast(48f)
                            hypot(tapOffset.x - proj.sx, tapOffset.y - proj.sy) <= hitR
                        }
                    if (hit != null) {
                        onTapPart(hit.part)
                    }
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseScale = (minOf(size.width, size.height) * 0.36f) * zoom
        val focal = 3.4f

        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        fun projectPoint(px: Float, py: Float, pz: Float): ProjectedVec3 {
            val x1 = px * cosY - pz * sinY
            val z1 = px * sinY + pz * cosY
            val y2 = py * cosP - z1 * sinP
            val z2 = py * sinP + z1 * cosP
            val persp = focal / (focal - z2).coerceAtLeast(0.55f)
            return ProjectedVec3(
                sx = cx + x1 * baseScale * persp,
                sy = cy + y2 * baseScale * persp,
                sz = z2,
                wx = x1,
                wy = y2,
                wz = z2,
            )
        }

        // 1. Atmosphere Backdrop (Stars / Studio Stage Spotlight / Optical Grid)
        drawAtmosphereStage(
            atmosphere = scene.atmosphere,
            animTime = animTime,
            yaw = yaw,
            pitch = pitch,
            project = ::projectPoint,
        )

        // 2. Compute animated 3D world positions (+ Explode separation)
        val heartbeatPulse = if (scene.id == "human_heart") 1f + 0.045f * sin(animTime * 4.4f) else 1f
        val worldPositions = scene.parts.associate { part ->
            val rawPos = if (part.orbitRadius > 0.01f) {
                val angle = animTime * part.orbitSpeed + Math.toRadians(part.orbitTiltDeg.toDouble()).toFloat()
                val tiltX = Math.toRadians(part.orbitTiltXDeg.toDouble()).toFloat()
                val ox = part.orbitRadius * cos(angle)
                val ozFlat = part.orbitRadius * sin(angle)
                val oy = -ozFlat * sin(tiltX)
                val oz = ozFlat * cos(tiltX)
                Vec3(ox, oy, oz)
            } else {
                Vec3(part.x, part.y, part.z)
            }

            val explodeGain = 1f + explodeFactor * 0.48f
            val finalPos = Vec3(
                rawPos.x * explodeGain * heartbeatPulse,
                rawPos.y * explodeGain * heartbeatPulse,
                rawPos.z * explodeGain * heartbeatPulse,
            )
            part.id to finalPos
        }

        // 3. Back half of 3D orbit rings (behind center)
        if (scene.showOrbitGuides) {
            drawOrbitGuidesPass(
                scene = scene,
                frontHalf = false,
                animTime = animTime,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
        }

        // 4. Scene-specific back structural shells (Plant Cell rear faces / Heart myocardium glow)
        if (scene.id == "plant_cell") {
            drawPlantCellHexShell(
                frontPass = false,
                xRayMode = xRayMode,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
        } else if (scene.id == "human_heart") {
            drawHeartMyocardiumShell(
                frontPass = false,
                xRayMode = xRayMode,
                pulse = heartbeatPulse,
                project = ::projectPoint,
            )
        }

        // 5. Project all parts
        val projected = scene.parts.map { part ->
            val wp = worldPositions[part.id] ?: Vec3(part.x, part.y, part.z)
            val p = projectPoint(wp.x, wp.y, wp.z)
            val persp = focal / (focal - p.sz).coerceAtLeast(0.55f)
            val sr = (part.radius * baseScale * persp).coerceIn(14f, 118f)
            Projected3DPart(part, p.sx, p.sy, p.sz, sr, wp.x, wp.y, wp.z)
        }
        projectedCache = projected
        val projById = projected.associateBy { it.part.id }

        // 6. Cast soft studio floor shadow beneath non-space scenes
        if (scene.atmosphere != Science3DAtmosphere.SPACE_COSMOS) {
            val floorSpot = projectPoint(0f, 0.88f, 0f)
            drawOvalShadow(
                center = Offset(floorSpot.sx, floorSpot.sy),
                rx = baseScale * 0.92f,
                ry = baseScale * 0.24f,
            )
        }

        // 7. Volumetric 3D Links, Optical Dispersion Rays & Animated Blood Flow
        drawSceneLinksAndFlows(
            scene = scene,
            projById = projById,
            animTime = animTime,
            project = ::projectPoint,
        )

        // 8. Depth-Sorted 3D Parts (Painter's Algorithm Back -> Front)
        projected.sortedBy { it.sz }.forEach { p ->
            val isSelected = p.part.id == selectedPartId
            drawRealistic3DPart(
                proj = p,
                sceneId = scene.id,
                isSelected = isSelected,
                animTime = animTime,
                xRayMode = xRayMode,
                project = ::projectPoint,
            )
        }

        // 9. Front half of 3D orbit rings & Plant Cell front transparent wall
        if (scene.showOrbitGuides) {
            drawOrbitGuidesPass(
                scene = scene,
                frontHalf = true,
                animTime = animTime,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
        }
        if (scene.id == "plant_cell") {
            drawPlantCellHexShell(
                frontPass = true,
                xRayMode = xRayMode,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
        } else if (scene.id == "human_heart") {
            drawHeartMyocardiumShell(
                frontPass = true,
                xRayMode = xRayMode,
                pulse = heartbeatPulse,
                project = ::projectPoint,
            )
        }

        // 10. Water Molecule 104.5 degree glowing bond angle arc
        if (scene.id == "water_molecule") {
            drawWaterAngleArc(projById = projById, textMeasurer = textMeasurer)
        }

        // 11. Floating 3D Bengali Pin Labels
        if (showLabels) {
            drawFloating3DLabels(
                projected = projected,
                selectedPartId = selectedPartId,
                textMeasurer = textMeasurer,
            )
        }
    }
}

private fun DrawScope.drawAtmosphereStage(
    atmosphere: Science3DAtmosphere,
    animTime: Float,
    yaw: Float,
    pitch: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    when (atmosphere) {
        Science3DAtmosphere.SPACE_COSMOS -> {
            // Nebula cloud subtle radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x284FC3F7), Color(0x147C4DFF), Color.Transparent),
                    center = Offset(size.width * 0.55f, size.height * 0.45f),
                    radius = size.maxDimension * 0.55f,
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.55f, size.height * 0.45f),
            )
            val cosY = cos(yaw * 0.35f)
            val sinY = sin(yaw * 0.35f)
            val cosP = cos(pitch * 0.35f)
            val sinP = sin(pitch * 0.35f)
            StarFieldSeeds.forEach { st ->
                val x1 = st.x * cosY - st.z * sinY
                val z1 = st.x * sinY + st.z * cosY
                val y2 = st.y * cosP - z1 * sinP
                val px = size.width * 0.5f + x1 * size.width * 0.34f
                val py = size.height * 0.5f + y2 * size.height * 0.38f
                if (px in 0f..size.width && py in 0f..size.height) {
                    val twinkle = (0.45f + 0.55f * (0.5f + 0.5f * sin(animTime * 2.2f + st.phase))).coerceIn(0.25f, 1f)
                    drawCircle(
                        color = Color(0xFFE1F5FE).copy(alpha = twinkle * 0.85f),
                        radius = st.size,
                        center = Offset(px, py),
                    )
                }
            }
        }
        else -> {
            val gridAccent = when (atmosphere) {
                Science3DAtmosphere.ANATOMY_BIO -> Color(0x284DB6AC)
                Science3DAtmosphere.OPTICS_DARK -> Color(0x269FA8DA)
                Science3DAtmosphere.CHEMISTRY_STUDIO -> Color(0x2864B5F6)
                else -> Color(0x2A4DD0E1)
            }
            // Perspective laboratory stage grid
            for (g in -3..3) {
                val v = g * 0.34f
                val p1 = project(-1.02f, 0.88f, v)
                val p2 = project(1.02f, 0.88f, v)
                drawLine(gridAccent, Offset(p1.sx, p1.sy), Offset(p2.sx, p2.sy), strokeWidth = 1.2f)
                val q1 = project(v, 0.88f, -1.02f)
                val q2 = project(v, 0.88f, 1.02f)
                drawLine(gridAccent, Offset(q1.sx, q1.sy), Offset(q2.sx, q2.sy), strokeWidth = 1.2f)
            }
            // Concentric glowing calibration ring on floor
            var prev: Offset? = null
            for (step in 0..40) {
                val ang = (step / 40f) * (2f * PI.toFloat())
                val pt = project(0.95f * cos(ang), 0.88f, 0.95f * sin(ang))
                val cur = Offset(pt.sx, pt.sy)
                prev?.let { drawLine(gridAccent.copy(alpha = 0.42f), it, cur, strokeWidth = 1.6f) }
                prev = cur
            }
        }
    }
}

private fun DrawScope.drawOvalShadow(center: Offset, rx: Float, ry: Float) {
    val path = Path()
    for (i in 0..32) {
        val ang = (i / 32f) * 2f * PI.toFloat()
        val x = center.x + rx * cos(ang)
        val y = center.y + ry * sin(ang)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66000000), Color(0x22000000), Color.Transparent),
            center = center,
            radius = rx,
        ),
    )
}

private fun DrawScope.drawOrbitGuidesPass(
    scene: Science3DScene,
    frontHalf: Boolean,
    animTime: Float,
    explodeFactor: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val orbitSpecs = scene.parts
        .filter { it.orbitRadius > 0.01f }
        .map { Triple(it.orbitRadius * (1f + explodeFactor * 0.48f), it.orbitTiltXDeg, it.colorArgb) }
        .distinctBy { "${it.first}_${it.second}" }

    orbitSpecs.forEach { (r, tiltXDeg, colLong) ->
        val tiltX = Math.toRadians(tiltXDeg.toDouble()).toFloat()
        val ringColor = Color(colLong).copy(alpha = if (frontHalf) 0.55f else 0.24f)
        var prev: ProjectedVec3? = null
        for (step in 0..48) {
            val ang = (step / 48f) * (2f * PI.toFloat())
            val ox = r * cos(ang)
            val ozFlat = r * sin(ang)
            val oy = -ozFlat * sin(tiltX)
            val oz = ozFlat * cos(tiltX)
            val cur = project(ox, oy, oz)
            prev?.let { p ->
                val midZ = (p.sz + cur.sz) * 0.5f
                val drawThis = if (frontHalf) midZ >= 0f else midZ < 0f
                if (drawThis) {
                    drawLine(
                        color = ringColor,
                        start = Offset(p.sx, p.sy),
                        end = Offset(cur.sx, cur.sy),
                        strokeWidth = if (frontHalf) 2.3f else 1.4f,
                    )
                }
            }
            prev = cur
        }
    }

    // Orbiting motion trails behind particles (front/back matched)
    scene.parts.filter { it.orbitRadius > 0.01f }.forEach { part ->
        val r = part.orbitRadius * (1f + explodeFactor * 0.48f)
        val tiltX = Math.toRadians(part.orbitTiltXDeg.toDouble()).toFloat()
        val headAngle = animTime * part.orbitSpeed + Math.toRadians(part.orbitTiltDeg.toDouble()).toFloat()
        val trailSteps = 8
        var prevTrail: ProjectedVec3? = null
        for (i in 0..trailSteps) {
            val ang = headAngle - i * 0.08f * (if (part.orbitSpeed >= 0f) 1f else -1f)
            val ox = r * cos(ang)
            val ozFlat = r * sin(ang)
            val oy = -ozFlat * sin(tiltX)
            val oz = ozFlat * cos(tiltX)
            val cur = project(ox, oy, oz)
            prevTrail?.let { p ->
                val midZ = (p.sz + cur.sz) * 0.5f
                val drawThis = if (frontHalf) midZ >= 0f else midZ < 0f
                if (drawThis) {
                    val fade = (1f - i / trailSteps.toFloat()).coerceIn(0.05f, 0.85f)
                    drawLine(
                        color = Color(part.colorArgb).copy(alpha = fade * 0.65f),
                        start = Offset(p.sx, p.sy),
                        end = Offset(cur.sx, cur.sy),
                        strokeWidth = (4.5f * fade).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round,
                    )
                }
            }
            prevTrail = cur
        }
    }
}

private fun DrawScope.drawPlantCellHexShell(
    frontPass: Boolean,
    xRayMode: Boolean,
    explodeFactor: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val scale = (0.94f + explodeFactor * 0.25f)
    val rx = 0.88f * scale
    val ry = 0.72f * scale
    val depth = 0.42f * scale

    val hexPts = (0 until 6).map { i ->
        val a = Math.toRadians((i * 60 + 30).toDouble()).toFloat()
        Pair(rx * cos(a), ry * sin(a))
    }
    val frontVerts = hexPts.map { project(it.first, it.second, depth) }
    val backVerts = hexPts.map { project(it.first, it.second, -depth) }

    val wallStroke = if (xRayMode) Color(0x9969F0AE) else Color(0xBB43A047)
    val wallFill = if (xRayMode) Color(0x1243A047) else Color(0x282E7D32)

    // Draw side quads + end cap depending on front/back Z
    val avgFrontZ = frontVerts.map { it.sz }.average().toFloat()
    val avgBackZ = backVerts.map { it.sz }.average().toFloat()

    for (i in 0 until 6) {
        val next = (i + 1) % 6
        val f1 = frontVerts[i]
        val f2 = frontVerts[next]
        val b1 = backVerts[i]
        val b2 = backVerts[next]
        val quadZ = (f1.sz + f2.sz + b1.sz + b2.sz) * 0.25f
        val isFrontSide = quadZ >= 0f
        if (isFrontSide == frontPass) {
            val p = Path().apply {
                moveTo(f1.sx, f1.sy)
                lineTo(f2.sx, f2.sy)
                lineTo(b2.sx, b2.sy)
                lineTo(b1.sx, b1.sy)
                close()
            }
            drawPath(p, color = wallFill.copy(alpha = if (frontPass) 0.14f else 0.22f))
            drawPath(p, color = wallStroke, style = Stroke(width = 2.2f))
        }
    }

    if ((avgBackZ >= 0f) == frontPass) {
        val backPath = Path().apply {
            backVerts.forEachIndexed { idx, v -> if (idx == 0) moveTo(v.sx, v.sy) else lineTo(v.sx, v.sy) }
            close()
        }
        drawPath(backPath, color = wallFill)
        drawPath(backPath, color = wallStroke, style = Stroke(width = 2.5f))
    }

    if ((avgFrontZ >= 0f) == frontPass) {
        val frontPath = Path().apply {
            frontVerts.forEachIndexed { idx, v -> if (idx == 0) moveTo(v.sx, v.sy) else lineTo(v.sx, v.sy) }
            close()
        }
        drawPath(frontPath, color = wallFill.copy(alpha = if (xRayMode) 0.06f else 0.12f))
        drawPath(frontPath, color = wallStroke, style = Stroke(width = 3.0f))
    }
}

private fun DrawScope.drawHeartMyocardiumShell(
    frontPass: Boolean,
    xRayMode: Boolean,
    pulse: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    // Sculpted 3D heart parametric outline behind/in front of the 4 chambers
    val steps = 36
    val pts = (0..steps).map { s ->
        val t = (s / steps.toFloat()) * 2f * PI.toFloat()
        val hx = 16f * sin(t) * sin(t) * sin(t)
        val hy = -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t))
        val scale = 0.041f * pulse
        val zOffset = if (frontPass) 0.06f else -0.06f
        project(hx * scale, hy * scale + 0.08f, zOffset)
    }

    val heartPath = Path().apply {
        pts.forEachIndexed { idx, v ->
            if (idx == 0) moveTo(v.sx, v.sy) else lineTo(v.sx, v.sy)
        }
        close()
    }

    if (!frontPass) {
        drawPath(
            path = heartPath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0x45E53935), Color(0x28880E4F), Color(0x124A148C)),
                center = Offset(pts[0].sx, pts[0].sy + 40f),
                radius = 300f,
            ),
        )
        drawPath(
            path = heartPath,
            color = Color(0x66FF8A80),
            style = Stroke(width = 2.6f),
        )
    } else if (!xRayMode) {
        drawPath(
            path = heartPath,
            color = Color(0x38FF5252),
            style = Stroke(width = 2.0f),
        )
    }
}

private fun DrawScope.drawSceneLinksAndFlows(
    scene: Science3DScene,
    projById: Map<String, Projected3DPart>,
    animTime: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    if (scene.id == "prism_light") {
        val white = projById["white_ray"]
        val prism = projById["prism_core"]
        val red = projById["red_ray"]
        val green = projById["green_ray"]
        val violet = projById["violet_ray"]
        if (white != null && prism != null) {
            // Bright white incident beam with outer glow
            drawLine(Color(0x44FFFDE7), Offset(white.sx, white.sy), Offset(prism.sx, prism.sy), strokeWidth = 14f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFFFFF), Offset(white.sx, white.sy), Offset(prism.sx, prism.sy), strokeWidth = 4.5f, cap = StrokeCap.Round)
        }
        if (prism != null && red != null && violet != null) {
            val rainbowColors = listOf(
                Color(0xFFFF1744), // লাল
                Color(0xFFFF6D00), // কমলা
                Color(0xFFFFEA00), // হলুদ
                Color(0xFF00E676), // সবুজ
                Color(0xFF00E5FF), // আসমানি
                Color(0xFF2979FF), // নীল
                Color(0xFFD500F9), // বেগুনি
            )
            rainbowColors.forEachIndexed { idx, col ->
                val t = idx / (rainbowColors.size - 1).toFloat()
                val tx = red.sx + (violet.sx - red.sx) * t
                val ty = red.sy + (violet.sy - red.sy) * t
                drawLine(col.copy(alpha = 0.28f), Offset(prism.sx, prism.sy), Offset(tx, ty), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(col.copy(alpha = 0.92f), Offset(prism.sx, prism.sy), Offset(tx, ty), strokeWidth = 3.2f, cap = StrokeCap.Round)

                // Moving photon pulse along beam
                val photonT = ((animTime * 0.65f + idx * 0.11f) % 1f)
                val px = prism.sx + (tx - prism.sx) * photonT
                val py = prism.sy + (ty - prism.sy) * photonT
                drawCircle(col, radius = 4.2f, center = Offset(px, py))
                drawCircle(Color.White, radius = 2.0f, center = Offset(px, py))
            }
            green?.let {
                drawLine(Color(0x4400E676), Offset(prism.sx, prism.sy), Offset(it.sx, it.sy), strokeWidth = 8f)
            }
        }
        return
    }

    scene.links.forEachIndexed { idx, link ->
        val a = projById[link.fromId] ?: return@forEachIndexed
        val b = projById[link.toId] ?: return@forEachIndexed
        val start = Offset(a.sx, a.sy)
        val end = Offset(b.sx, b.sy)

        when {
            scene.id == "human_heart" -> {
                val isOxygenated = link.fromId in listOf("lungs_node", "la", "lv")
                val vesselColor = if (isOxygenated) Color(0xFFFF5252) else Color(0xFF448AFF)
                // Curved 3D vessel tube
                val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f - 18f)
                val tubePath = Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(mid.x, mid.y, end.x, end.y)
                }
                drawPath(tubePath, color = vesselColor.copy(alpha = 0.25f), style = Stroke(width = 14f, cap = StrokeCap.Round))
                drawPath(tubePath, color = vesselColor.copy(alpha = 0.78f), style = Stroke(width = 6.5f, cap = StrokeCap.Round))
                drawPath(tubePath, color = Color.White.copy(alpha = 0.32f), style = Stroke(width = 2.0f, cap = StrokeCap.Round))

                // Flowing animated blood corpuscles (2 per vessel)
                for (dot in 0..1) {
                    val t = ((animTime * 0.55f + idx * 0.17f + dot * 0.5f) % 1f)
                    val omt = 1f - t
                    val bx = omt * omt * start.x + 2f * omt * t * mid.x + t * t * end.x
                    val by = omt * omt * start.y + 2f * omt * t * mid.y + t * t * end.y
                    drawCircle(Color.White, radius = 5.2f, center = Offset(bx, by))
                    drawCircle(vesselColor, radius = 3.6f, center = Offset(bx, by))
                }
            }
            scene.id == "water_molecule" && !link.dashed -> {
                // Thick 3D shaded covalent bond rod with specular ridge
                drawLine(Color(0x55000000), start + Offset(2f, 3f), end + Offset(2f, 3f), strokeWidth = 15f, cap = StrokeCap.Round)
                drawLine(Color(0xFFB0BEC5), start, end, strokeWidth = 12f, cap = StrokeCap.Round)
                drawLine(Color(0xFFECEFF1), start - Offset(1.5f, 1.5f), end - Offset(1.5f, 1.5f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                // Shared electron glow at midpoint
                val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
                val pulseR = 6f + 2f * sin(animTime * 4f + idx)
                drawCircle(Color(0x884FC3F7), radius = pulseR * 1.8f, center = mid)
                drawCircle(Color(0xFFE1F5FE), radius = pulseR * 0.7f, center = mid)
            }
            else -> {
                val baseColor = if (link.dashed) Color(0x9980DEEA) else Color(0xCC4DD0E1)
                drawLine(
                    color = baseColor.copy(alpha = 0.25f),
                    start = start,
                    end = end,
                    strokeWidth = if (link.dashed) 4f else 8f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = baseColor,
                    start = start,
                    end = end,
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round,
                    pathEffect = if (link.dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null,
                )
            }
        }
    }

    // Subtle 3D origin axis reference for non-space labs
    if (scene.atmosphere == Science3DAtmosphere.OPTICS_DARK) {
        val left = project(-0.95f, 0f, 0f)
        val right = project(0.95f, 0f, 0f)
        drawLine(
            color = Color(0x33FFFFFF),
            start = Offset(left.sx, left.sy),
            end = Offset(right.sx, right.sy),
            strokeWidth = 1.4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        )
    }
}

private fun DrawScope.drawRealistic3DPart(
    proj: Projected3DPart,
    sceneId: String,
    isSelected: Boolean,
    animTime: Float,
    xRayMode: Boolean,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val center = Offset(proj.sx, proj.sy)
    val bodyColor = Color(proj.part.colorArgb)
    val alphaFactor = if (xRayMode) 0.55f else 1f

    if (isSelected) {
        val pulseR = proj.sr + 9f + 3f * sin(animTime * 5f)
        drawCircle(
            color = Color(0x44FFD54F),
            radius = pulseR + 5f,
            center = center,
        )
        drawCircle(
            color = Color(0xFFFFD54F),
            radius = pulseR,
            center = center,
            style = Stroke(width = 3.8f),
        )
    }

    when (proj.part.shape) {
        Science3DShape.NUCLEUS_CLUSTER -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55FF6D00), Color.Transparent),
                    center = center,
                    radius = proj.sr * 1.85f,
                ),
                radius = proj.sr * 1.85f,
                center = center,
            )
            // Depth-sorted 12 protons + neutrons
            val nucleons = NucleusClusterSeeds.map { n ->
                val p = project(
                    proj.wx + n.x * proj.part.radius * 0.9f,
                    proj.wy + n.y * proj.part.radius * 0.9f,
                    proj.wz + n.z * proj.part.radius * 0.9f,
                )
                Triple(p, n.isProton, proj.sr * 0.34f)
            }.sortedBy { it.first.sz }

            nucleons.forEach { (np, isProton, nr) ->
                val nColor = if (isProton) Color(0xFFFF3D00) else Color(0xFF455A64)
                drawGlossySphere(Offset(np.sx, np.sy), nr, nColor, alpha = alphaFactor)
            }
        }

        Science3DShape.SUN_STAR -> {
            val flarePulse = 1f + 0.06f * sin(animTime * 3.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x99FFAB00), Color(0x44FF6D00), Color.Transparent),
                    center = center,
                    radius = proj.sr * 2.1f * flarePulse,
                ),
                radius = proj.sr * 2.1f * flarePulse,
                center = center,
            )
            // Solar flare spikes
            for (r in 0 until 12) {
                val ang = animTime * 0.25f + r * (PI.toFloat() / 6f)
                val inner = center + Offset(cos(ang), sin(ang)) * (proj.sr * 0.9f)
                val outer = center + Offset(cos(ang), sin(ang)) * (proj.sr * (1.28f + 0.14f * sin(animTime * 4f + r)))
                drawLine(Color(0x88FFD54F), inner, outer, strokeWidth = 4f, cap = StrokeCap.Round)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFE0), Color(0xFFFFCA28), Color(0xFFFF6D00), Color(0xFFD84315)),
                    center = center - Offset(proj.sr * 0.25f, proj.sr * 0.25f),
                    radius = proj.sr * 1.35f,
                ),
                radius = proj.sr,
                center = center,
            )
        }

        Science3DShape.PLANET_EARTH -> {
            // 23.5 deg tilted glowing rotation axis
            val axisTilt = Math.toRadians(23.5).toFloat()
            val axisLen = proj.sr * 1.48f
            val dx = sin(axisTilt) * axisLen
            val dy = cos(axisTilt) * axisLen
            drawLine(Color(0x9980DEEA), center + Offset(dx, -dy), center + Offset(-dx, dy), strokeWidth = 2.4f)

            // Atmosphere rim glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x7740C4FF), Color.Transparent),
                    center = center,
                    radius = proj.sr * 1.28f,
                ),
                radius = proj.sr * 1.28f,
                center = center,
            )
            // Ocean sphere
            drawGlossySphere(center, proj.sr, Color(0xFF1565C0), alpha = alphaFactor)

            // Clipped rotating green continents + polar caps
            val clipCircle = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(center.x - proj.sr, center.y - proj.sr, center.x + proj.sr, center.y + proj.sr))
            }
            clipPath(clipCircle) {
                val spinShift = (animTime * 0.4f) % (2f * PI.toFloat())
                val c1x = center.x + sin(spinShift) * proj.sr * 0.45f
                val c2x = center.x + sin(spinShift + 2.3f) * proj.sr * 0.55f
                drawCircle(Color(0xCC43A047), radius = proj.sr * 0.36f, center = Offset(c1x, center.y - proj.sr * 0.14f))
                drawCircle(Color(0xCC66BB6A), radius = proj.sr * 0.28f, center = Offset(c2x, center.y + proj.sr * 0.22f))
                // Polar ice cap + cloud wisp
                drawCircle(Color(0xAAFFFFFF), radius = proj.sr * 0.28f, center = Offset(center.x, center.y - proj.sr * 0.92f))
                drawLine(
                    Color(0x66FFFFFF),
                    Offset(center.x - proj.sr * 0.6f, center.y + proj.sr * 0.05f),
                    Offset(center.x + proj.sr * 0.4f, center.y - proj.sr * 0.12f),
                    strokeWidth = proj.sr * 0.12f,
                    cap = StrokeCap.Round,
                )
            }

            // Orbiting Moon
            val moonAng = animTime * 2.4f
            val moonPos = center + Offset(cos(moonAng) * proj.sr * 1.65f, sin(moonAng) * proj.sr * 0.72f)
            drawGlossySphere(moonPos, (proj.sr * 0.26f).coerceAtLeast(5f), Color(0xFFBDBDBD), alpha = alphaFactor)
        }

        Science3DShape.PLANET_RINGED -> {
            // Back half of Saturn rings
            drawArcRing(center, proj.sr * 2.05f, proj.sr * 0.58f, -18f, isBackHalf = true)
            drawGlossySphere(center, proj.sr, bodyColor, alpha = alphaFactor)
            // Subtle atmospheric bands clipped
            val clipCircle = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(center.x - proj.sr, center.y - proj.sr, center.x + proj.sr, center.y + proj.sr))
            }
            clipPath(clipCircle) {
                drawLine(Color(0x44FFF8E1), center - Offset(proj.sr, proj.sr * 0.25f), center + Offset(proj.sr, -proj.sr * 0.25f), strokeWidth = proj.sr * 0.22f)
                drawLine(Color(0x338D6E63), center - Offset(proj.sr, -proj.sr * 0.18f), center + Offset(proj.sr, proj.sr * 0.18f), strokeWidth = proj.sr * 0.18f)
            }
            // Front half of Saturn rings
            drawArcRing(center, proj.sr * 2.05f, proj.sr * 0.58f, -18f, isBackHalf = false)
        }

        Science3DShape.GLASS_PRISM -> {
            draw3DTriangularPrism(
                wx = proj.wx,
                wy = proj.wy,
                wz = proj.wz,
                halfSize = proj.part.radius * 1.1f,
                xRayMode = xRayMode,
                isSelected = isSelected,
                project = project,
            )
        }

        Science3DShape.LIGHT_BEAM_SOURCE -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xAAFFF59D), Color(0x33FBC02D), Color.Transparent),
                    center = center,
                    radius = proj.sr * 1.85f,
                ),
                radius = proj.sr * 1.85f,
                center = center,
            )
            drawGlossySphere(center, proj.sr * 0.78f, Color(0xFFFFF9C4), alpha = 1f)
        }

        Science3DShape.ORGANELLE_CAPSULE -> {
            val angleDeg = if (proj.part.id.contains("chloro")) -24f else 28f
            val w = proj.sr * 2.35f
            val h = proj.sr * 1.25f
            rotate(degrees = angleDeg, pivot = center) {
                val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
                // Soft glow
                drawRoundRect(
                    color = bodyColor.copy(alpha = 0.25f),
                    topLeft = topLeft - Offset(4f, 4f),
                    size = Size(w + 8f, h + 8f),
                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                )
                // 3D Capsule body
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.65f * alphaFactor),
                            bodyColor.copy(alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.38f, green = bodyColor.green * 0.38f, blue = bodyColor.blue * 0.38f, alpha = alphaFactor),
                        ),
                        start = topLeft,
                        end = topLeft + Offset(w, h),
                    ),
                    topLeft = topLeft,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f),
                    topLeft = topLeft,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                    style = Stroke(width = 2.2f),
                )

                // Internal organelle texture: grana stacks vs cristae folds
                if (proj.part.id.contains("chloro")) {
                    for (stack in -1..1) {
                        val sx = center.x + stack * (w * 0.22f)
                        for (disc in -1..1) {
                            drawRoundRect(
                                color = Color(0xCC69F0AE),
                                topLeft = Offset(sx - w * 0.08f, center.y + disc * (h * 0.16f) - 2.5f),
                                size = Size(w * 0.16f, 5f),
                                cornerRadius = CornerRadius(3f, 3f),
                            )
                        }
                    }
                } else {
                    val cristae = Path().apply {
                        val xStart = center.x - w * 0.34f
                        val stepW = (w * 0.68f) / 6f
                        moveTo(xStart, center.y)
                        for (k in 1..6) {
                            val cyOff = if (k % 2 == 0) h * 0.24f else -h * 0.24f
                            lineTo(xStart + stepW * k, center.y + cyOff)
                        }
                    }
                    drawPath(cristae, color = Color(0xDDFFE082), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                }
            }
        }

        Science3DShape.VACUOLE_SAC -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        bodyColor.copy(alpha = 0.42f),
                        bodyColor.copy(alpha = 0.72f),
                    ),
                    center = center - Offset(proj.sr * 0.32f, proj.sr * 0.32f),
                    radius = proj.sr * 1.45f,
                ),
                radius = proj.sr,
                center = center,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = proj.sr,
                center = center,
                style = Stroke(width = 2.4f),
            )
            // Specular highlight droplet
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = proj.sr * 0.18f,
                center = center - Offset(proj.sr * 0.36f, proj.sr * 0.36f),
            )
        }

        Science3DShape.LUNGS_PAIR -> {
            val breathe = 1f + 0.055f * sin(animTime * 2.3f)
            val lobeW = proj.sr * 0.85f * breathe
            val lobeH = proj.sr * 1.35f * breathe
            // Trachea stem
            drawLine(
                Color(0xFF90CAF9),
                center - Offset(0f, lobeH * 0.8f),
                center - Offset(0f, lobeH * 0.15f),
                strokeWidth = 6.5f,
                cap = StrokeCap.Round,
            )
            // Left & right spongy lung lobes
            listOf(-1f, 1f).forEach { dir ->
                val lc = center + Offset(dir * lobeW * 0.68f, 0f)
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFCDD2), bodyColor, bodyColor.copy(red = bodyColor.red * 0.5f)),
                        center = lc - Offset(lobeW * 0.2f, lobeH * 0.25f),
                        radius = lobeH,
                    ),
                    topLeft = Offset(lc.x - lobeW * 0.5f, lc.y - lobeH * 0.5f),
                    size = Size(lobeW, lobeH),
                    cornerRadius = CornerRadius(lobeW * 0.48f, lobeW * 0.48f),
                )
            }
        }

        Science3DShape.CUBE_WALL -> {
            draw3DCube(
                wx = proj.wx,
                wy = proj.wy,
                wz = proj.wz,
                half = proj.part.radius * 0.82f,
                color = bodyColor,
                alpha = alphaFactor,
                project = project,
            )
        }

        Science3DShape.CYLINDER_CORE -> {
            val cw = proj.sr * 1.15f
            val ch = proj.sr * 1.9f
            val topLeft = Offset(center.x - cw / 2f, center.y - ch / 2f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        bodyColor.copy(red = bodyColor.red * 0.42f, green = bodyColor.green * 0.42f, blue = bodyColor.blue * 0.42f, alpha = alphaFactor),
                        Color.White.copy(alpha = 0.72f * alphaFactor),
                        bodyColor.copy(alpha = alphaFactor),
                        bodyColor.copy(red = bodyColor.red * 0.35f, green = bodyColor.green * 0.35f, blue = bodyColor.blue * 0.35f, alpha = alphaFactor),
                    ),
                    startX = topLeft.x,
                    endX = topLeft.x + cw,
                ),
                topLeft = topLeft,
                size = Size(cw, ch),
                cornerRadius = CornerRadius(cw * 0.42f, cw * 0.42f),
            )
        }

        Science3DShape.HEART_CHAMBER -> {
            drawGlossySphere(center, proj.sr, bodyColor, alpha = alphaFactor)
            // Subtle muscular fiber arc
            drawArc(
                color = Color.White.copy(alpha = 0.25f),
                startAngle = 200f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = center - Offset(proj.sr * 0.7f, proj.sr * 0.7f),
                size = Size(proj.sr * 1.4f, proj.sr * 1.4f),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round),
            )
        }

        Science3DShape.HELIX_NODE, Science3DShape.SPHERE -> {
            drawGlossySphere(center, proj.sr, bodyColor, alpha = alphaFactor)
            if (sceneId == "plant_cell" && proj.part.id == "nucleus_cell") {
                // Dark nucleolus inside nucleus
                drawGlossySphere(
                    center = center + Offset(proj.sr * 0.14f, -proj.sr * 0.1f),
                    radius = proj.sr * 0.36f,
                    color = Color(0xFF311B92),
                    alpha = alphaFactor,
                )
            } else if (proj.part.shape == Science3DShape.HELIX_NODE) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.4f),
                    radius = proj.sr * 1.25f,
                    center = center,
                    style = Stroke(width = 1.8f),
                )
            }
        }
    }
}

private fun DrawScope.drawGlossySphere(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float = 1f,
) {
    // Soft ambient glow
    drawCircle(
        color = color.copy(alpha = 0.22f * alpha),
        radius = radius * 1.28f,
        center = center,
    )
    // Primary directional sphere shading (top-left light source)
    val specularCenter = Offset(center.x - radius * 0.36f, center.y - radius * 0.36f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f * alpha),
                color.copy(alpha = alpha),
                color.copy(red = color.red * 0.46f, green = color.green * 0.46f, blue = color.blue * 0.46f, alpha = alpha),
                color.copy(red = color.red * 0.24f, green = color.green * 0.24f, blue = color.blue * 0.24f, alpha = alpha),
            ),
            center = specularCenter,
            radius = radius * 1.68f,
        ),
        radius = radius,
        center = center,
    )
    // Back-scatter Fresnel rim highlight on bottom-right edge
    drawArc(
        color = Color.White.copy(alpha = 0.28f * alpha),
        startAngle = 15f,
        sweepAngle = 75f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 0.92f),
        size = Size(radius * 1.84f, radius * 1.84f),
        style = Stroke(width = (radius * 0.08f).coerceIn(1.5f, 4f), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawArcRing(
    center: Offset,
    rx: Float,
    ry: Float,
    tiltDeg: Float,
    isBackHalf: Boolean,
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val startAngle = if (isBackHalf) 180f else 0f
        drawArc(
            color = Color(0xCCFFE0B2),
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = (rx * 0.14f).coerceIn(4f, 11f), cap = StrokeCap.Round),
        )
        drawArc(
            color = Color(0x77FFB300),
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - rx * 0.78f, center.y - ry * 0.78f),
            size = Size(rx * 1.56f, ry * 1.56f),
            style = Stroke(width = (rx * 0.07f).coerceIn(2f, 5f), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.draw3DTriangularPrism(
    wx: Float,
    wy: Float,
    wz: Float,
    halfSize: Float,
    xRayMode: Boolean,
    isSelected: Boolean,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val h = halfSize * 1.15f
    val d = halfSize * 0.85f
    // Equilateral triangle vertices on XY, extruded along Z
    val tri = listOf(
        Pair(0f, -h),
        Pair(-h * 0.92f, h * 0.72f),
        Pair(h * 0.92f, h * 0.72f),
    )
    val front = tri.map { project(wx + it.first, wy + it.second, wz + d) }
    val back = tri.map { project(wx + it.first, wy + it.second, wz - d) }

    val faces = listOf(
        listOf(back[0], back[1], back[2]),
        listOf(front[0], front[1], back[1], back[0]),
        listOf(front[1], front[2], back[2], back[1]),
        listOf(front[2], front[0], back[0], back[2]),
        listOf(front[0], front[1], front[2]),
    ).sortedBy { f -> f.map { it.sz }.average() }

    val glassAlpha = if (xRayMode) 0.16f else 0.30f
    faces.forEachIndexed { idx, verts ->
        val p = Path().apply {
            verts.forEachIndexed { i, v -> if (i == 0) moveTo(v.sx, v.sy) else lineTo(v.sx, v.sy) }
            close()
        }
        val shade = 0.7f + 0.3f * (idx / 4f)
        drawPath(
            path = p,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE0F7FA).copy(alpha = glassAlpha * shade),
                    Color(0xFF4DD0E1).copy(alpha = glassAlpha * 0.85f),
                    Color(0xFF0097A7).copy(alpha = glassAlpha * 0.65f),
                ),
            ),
        )
        drawPath(
            path = p,
            color = if (isSelected) Color(0xFFFFD54F) else Color(0xCC80DEEA),
            style = Stroke(width = if (isSelected) 3.2f else 2.2f),
        )
    }
}

private fun DrawScope.draw3DCube(
    wx: Float,
    wy: Float,
    wz: Float,
    half: Float,
    color: Color,
    alpha: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val corners = listOf(
        project(wx - half, wy - half, wz - half), // 0
        project(wx + half, wy - half, wz - half), // 1
        project(wx + half, wy + half, wz - half), // 2
        project(wx - half, wy + half, wz - half), // 3
        project(wx - half, wy - half, wz + half), // 4
        project(wx + half, wy - half, wz + half), // 5
        project(wx + half, wy + half, wz + half), // 6
        project(wx - half, wy + half, wz + half), // 7
    )
    val quads = listOf(
        listOf(0, 1, 2, 3),
        listOf(4, 5, 6, 7),
        listOf(0, 1, 5, 4),
        listOf(2, 3, 7, 6),
        listOf(0, 3, 7, 4),
        listOf(1, 2, 6, 5),
    ).map { idxs -> idxs.map { corners[it] } }
        .sortedBy { q -> q.map { it.sz }.average() }

    quads.takeLast(4).forEachIndexed { idx, q ->
        val p = Path().apply {
            q.forEachIndexed { i, v -> if (i == 0) moveTo(v.sx, v.sy) else lineTo(v.sx, v.sy) }
            close()
        }
        val shade = 0.55f + 0.15f * idx
        drawPath(
            path = p,
            color = color.copy(
                red = (color.red * shade).coerceIn(0f, 1f),
                green = (color.green * shade).coerceIn(0f, 1f),
                blue = (color.blue * shade).coerceIn(0f, 1f),
                alpha = 0.85f * alpha,
            ),
        )
        drawPath(p, color = Color.White.copy(alpha = 0.45f * alpha), style = Stroke(width = 1.8f))
    }
}

private fun DrawScope.drawWaterAngleArc(
    projById: Map<String, Projected3DPart>,
    textMeasurer: TextMeasurer,
) {
    val o = projById["oxygen"] ?: return
    val h1 = projById["hydrogen_1"] ?: return
    val h2 = projById["hydrogen_2"] ?: return

    val a1 = Math.toDegrees(atan2((h1.sy - o.sy).toDouble(), (h1.sx - o.sx).toDouble())).toFloat()
    val a2 = Math.toDegrees(atan2((h2.sy - o.sy).toDouble(), (h2.sx - o.sx).toDouble())).toFloat()
    var sweep = a2 - a1
    if (sweep > 180f) sweep -= 360f
    if (sweep < -180f) sweep += 360f

    val arcR = o.sr * 1.42f
    drawArc(
        color = Color(0xFFFFD54F),
        startAngle = a1,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(o.sx - arcR, o.sy - arcR),
        size = Size(arcR * 2f, arcR * 2f),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
    )

    val midRad = Math.toRadians((a1 + sweep * 0.5f).toDouble()).toFloat()
    val labelCenter = Offset(o.sx + cos(midRad) * (arcR + 18f), o.sy + sin(midRad) * (arcR + 18f))
    val measured = textMeasurer.measure(
        text = "১০৪.৫°",
        style = TextStyle(color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold),
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(
            (labelCenter.x - measured.size.width / 2f).coerceIn(6f, size.width - measured.size.width - 6f),
            (labelCenter.y - measured.size.height / 2f).coerceIn(6f, size.height - measured.size.height - 6f),
        ),
    )
}

private fun DrawScope.drawFloating3DLabels(
    projected: List<Projected3DPart>,
    selectedPartId: String?,
    textMeasurer: TextMeasurer,
) {
    projected.sortedBy { it.sz }.forEach { p ->
        val label = p.part.subtitleTagBn.ifBlank { p.part.nameBn.substringBefore(" (").take(14) }
        val isSelected = p.part.id == selectedPartId
        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(
                color = if (isSelected) Color(0xFF1A1A1A) else Color.White,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
        )
        val padH = 8f
        val padV = 4f
        val pillW = measured.size.width + padH * 2f
        val pillH = measured.size.height + padV * 2f

        val targetX = (p.sx - pillW / 2f).coerceIn(8f, (size.width - pillW - 8f).coerceAtLeast(8f))
        val placeBelow = p.sy < size.height * 0.22f
        val targetY = if (placeBelow) {
            (p.sy + p.sr + 10f).coerceIn(8f, (size.height - pillH - 36f).coerceAtLeast(8f))
        } else {
            (p.sy - p.sr - pillH - 10f).coerceIn(8f, (size.height - pillH - 36f).coerceAtLeast(8f))
        }

        // Leader line from sphere edge to pill
        val pillAnchor = Offset(targetX + pillW / 2f, if (placeBelow) targetY else targetY + pillH)
        drawLine(
            color = if (isSelected) Color(0xFFFFD54F) else Color(0x88FFFFFF),
            start = Offset(p.sx, p.sy),
            end = pillAnchor,
            strokeWidth = 1.4f,
        )

        drawRoundRect(
            color = if (isSelected) Color(0xFFFFD54F) else Color(0xAA0A1628),
            topLeft = Offset(targetX, targetY),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = if (isSelected) Color.White else Color(0x5580DEEA),
            topLeft = Offset(targetX, targetY),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 1.2f),
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(targetX + padH, targetY + padV),
        )
    }
}
