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
import androidx.compose.ui.geometry.Rect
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
import kotlin.math.max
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

private val StarFieldSeeds: List<StarSeed> = List(85) { i ->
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
    onTapEmptyCanvas: () -> Unit = {},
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
                colors = listOf(Color(0xFF142D32), Color(0xFF09161B), Color(0xFF04090C)),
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
                            val maxDimScale = max(proj.part.scaleX, proj.part.scaleY).coerceIn(0.8f, 1.8f)
                            val hitR = (proj.sr * maxDimScale + 26f).coerceAtLeast(52f)
                            hypot(tapOffset.x - proj.sx, tapOffset.y - proj.sy) <= hitR
                        }
                    if (hit != null) {
                        onTapPart(hit.part)
                    } else {
                        onTapEmptyCanvas()
                    }
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseScale = (minOf(size.width, size.height) * 0.37f) * zoom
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

        // 2. Realistic lub-dub cardiac contraction wave for heart scenes
        val isHeartScene = scene.id == "human_heart" ||
            scene.parts.count { it.shape == Science3DShape.HEART_CHAMBER } >= 3
        val lubDubPulse = if (isHeartScene) {
            val phase = (animTime * 1.15f) % 1f
            val lub = kotlin.math.exp(-((phase - 0.14f) * (phase - 0.14f)) / 0.0045f) * 0.065f
            val dub = kotlin.math.exp(-((phase - 0.34f) * (phase - 0.34f)) / 0.006f) * 0.038f
            1f + lub + dub
        } else {
            1f
        }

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

            val explodeGain = 1f + explodeFactor * 0.50f
            val finalPos = Vec3(
                rawPos.x * explodeGain * lubDubPulse,
                rawPos.y * explodeGain * lubDubPulse,
                rawPos.z * explodeGain * lubDubPulse,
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

        // 4. Scene-specific back structural shells
        when {
            scene.id == "plant_cell" -> drawPlantCellHexShell(
                frontPass = false,
                xRayMode = xRayMode,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
            isHeartScene -> drawHeartMyocardiumShell(
                frontPass = false,
                xRayMode = xRayMode,
                pulse = lubDubPulse,
                animTime = animTime,
                project = ::projectPoint,
            )
            scene.id == "dna_helix" || scene.parts.any { it.shape == Science3DShape.DNA_HELIX_CORE } -> {
                drawDnaDoubleHelixPass(
                    frontPass = false,
                    animTime = animTime,
                    explodeFactor = explodeFactor,
                    project = ::projectPoint,
                )
            }
            scene.id == "human_eye" || scene.parts.count { it.shape == Science3DShape.EYE_GLOBE } >= 1 -> {
                drawEyeScleraCutaway(
                    frontPass = false,
                    xRayMode = xRayMode,
                    project = ::projectPoint,
                )
            }
        }

        // 5. Project all parts
        val projected = scene.parts.map { part ->
            val wp = worldPositions[part.id] ?: Vec3(part.x, part.y, part.z)
            val p = projectPoint(wp.x, wp.y, wp.z)
            val persp = focal / (focal - p.sz).coerceAtLeast(0.55f)
            val sr = (part.radius * baseScale * persp).coerceIn(14f, 136f)
            Projected3DPart(part, p.sx, p.sy, p.sz, sr, wp.x, wp.y, wp.z)
        }
        projectedCache = projected
        val projById = projected.associateBy { it.part.id }

        // 6. Cast soft studio floor shadow beneath non-space scenes
        if (scene.atmosphere != Science3DAtmosphere.SPACE_COSMOS) {
            val floorSpot = projectPoint(0f, 0.90f, 0f)
            drawOvalShadow(
                center = Offset(floorSpot.sx, floorSpot.sy),
                rx = baseScale * 0.95f,
                ry = baseScale * 0.24f,
            )
        }

        // 7. Volumetric 3D Links, Optical Dispersion Rays & Animated Flows
        drawSceneLinksAndFlows(
            scene = scene,
            isHeartScene = isHeartScene,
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

        // 9. Front structural overlays
        if (scene.showOrbitGuides) {
            drawOrbitGuidesPass(
                scene = scene,
                frontHalf = true,
                animTime = animTime,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
        }
        when {
            scene.id == "plant_cell" -> drawPlantCellHexShell(
                frontPass = true,
                xRayMode = xRayMode,
                explodeFactor = explodeFactor,
                project = ::projectPoint,
            )
            isHeartScene -> drawHeartMyocardiumShell(
                frontPass = true,
                xRayMode = xRayMode,
                pulse = lubDubPulse,
                animTime = animTime,
                project = ::projectPoint,
            )
            scene.id == "dna_helix" || scene.parts.any { it.shape == Science3DShape.DNA_HELIX_CORE } -> {
                drawDnaDoubleHelixPass(
                    frontPass = true,
                    animTime = animTime,
                    explodeFactor = explodeFactor,
                    project = ::projectPoint,
                )
            }
            scene.id == "human_eye" || scene.parts.count { it.shape == Science3DShape.EYE_GLOBE } >= 1 -> {
                drawEyeScleraCutaway(
                    frontPass = true,
                    xRayMode = xRayMode,
                    project = ::projectPoint,
                )
            }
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
                Science3DAtmosphere.ANATOMY_BIO -> Color(0x244DB6AC)
                Science3DAtmosphere.OPTICS_DARK -> Color(0x249FA8DA)
                Science3DAtmosphere.CHEMISTRY_STUDIO -> Color(0x2664B5F6)
                else -> Color(0x264DD0E1)
            }
            for (g in -3..3) {
                val v = g * 0.34f
                val p1 = project(-1.02f, 0.90f, v)
                val p2 = project(1.02f, 0.90f, v)
                drawLine(gridAccent, Offset(p1.sx, p1.sy), Offset(p2.sx, p2.sy), strokeWidth = 1.1f)
                val q1 = project(v, 0.90f, -1.02f)
                val q2 = project(v, 0.90f, 1.02f)
                drawLine(gridAccent, Offset(q1.sx, q1.sy), Offset(q2.sx, q2.sy), strokeWidth = 1.1f)
            }
            var prevOuter: Offset? = null
            var prevInner: Offset? = null
            var prevMid: Offset? = null
            for (step in 0..48) {
                val ang = (step / 48f) * (2f * PI.toFloat())
                val ca = cos(ang)
                val sa = sin(ang)
                val outerPt = project(0.96f * ca, 0.90f, 0.96f * sa)
                val midPt = project(0.76f * ca, 0.90f, 0.76f * sa)
                val innerPt = project(0.48f * ca, 0.90f, 0.48f * sa)
                val curO = Offset(outerPt.sx, outerPt.sy)
                val curM = Offset(midPt.sx, midPt.sy)
                val curI = Offset(innerPt.sx, innerPt.sy)
                prevOuter?.let { drawLine(gridAccent.copy(alpha = 0.56f), it, curO, strokeWidth = 2.2f) }
                prevMid?.let { drawLine(gridAccent.copy(alpha = 0.34f), it, curM, strokeWidth = 1.4f) }
                prevInner?.let { drawLine(gridAccent.copy(alpha = 0.28f), it, curI, strokeWidth = 1.2f) }
                prevOuter = curO
                prevMid = curM
                prevInner = curI
            }
            // Subtle studio spotlight cone glow from top-left
            val floorCenter = project(0f, 0.90f, 0f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gridAccent.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(floorCenter.sx, floorCenter.sy),
                    radius = size.minDimension * 0.44f,
                ),
                radius = size.minDimension * 0.44f,
                center = Offset(floorCenter.sx, floorCenter.sy),
            )
        }
    }
}

private fun DrawScope.drawOvalShadow(center: Offset, rx: Float, ry: Float) {
    val outerPath = Path()
    val corePath = Path()
    for (i in 0..36) {
        val ang = (i / 36f) * 2f * PI.toFloat()
        val ox = center.x + rx * cos(ang)
        val oy = center.y + ry * sin(ang)
        val cx = center.x + rx * 0.58f * cos(ang)
        val cy = center.y + ry * 0.52f * sin(ang)
        if (i == 0) {
            outerPath.moveTo(ox, oy)
            corePath.moveTo(cx, cy)
        } else {
            outerPath.lineTo(ox, oy)
            corePath.lineTo(cx, cy)
        }
    }
    outerPath.close()
    corePath.close()
    drawPath(
        path = outerPath,
        brush = Brush.radialGradient(
            colors = listOf(Color(0x55000000), Color(0x22000000), Color.Transparent),
            center = center,
            radius = rx,
        ),
    )
    // Tight contact ambient occlusion shadow directly beneath the specimen
    drawPath(
        path = corePath,
        brush = Brush.radialGradient(
            colors = listOf(Color(0x88000000), Color(0x33000000), Color.Transparent),
            center = center,
            radius = rx * 0.58f,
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
        .map { Triple(it.orbitRadius * (1f + explodeFactor * 0.50f), it.orbitTiltXDeg, it.colorArgb) }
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

    scene.parts.filter { it.orbitRadius > 0.01f }.forEach { part ->
        val r = part.orbitRadius * (1f + explodeFactor * 0.50f)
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
    animTime: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    // True anatomical asymmetric cardiac silhouette (broad upper base tilting down-left to pointed apex)
    val baseProfile = listOf(
        Vec3(-0.08f, -0.44f, 0f),  // base sulcus between atria
        Vec3(-0.42f, -0.34f, 0f),  // right atrium lateral crest
        Vec3(-0.56f, -0.08f, 0f),  // right margin
        Vec3(-0.44f, 0.34f, 0f),   // right ventricular inferior border
        Vec3(-0.02f, 0.62f, 0f),   // inferior groove
        Vec3(0.32f, 0.72f, 0f),    // true pointed left-tilted cardiac apex
        Vec3(0.55f, 0.42f, 0f),    // left ventricular muscular wall
        Vec3(0.56f, -0.04f, 0f),   // left margin
        Vec3(0.42f, -0.36f, 0f),   // left atrium auricle
        Vec3(0.14f, -0.46f, 0f),   // aortic root shoulder
    )

    val zLayer = if (frontPass) 0.18f else -0.18f
    val pts = baseProfile.map { pt ->
        project(pt.x * pulse, (pt.y + 0.04f) * pulse, zLayer * pulse)
    }

    val heartPath = Path().apply {
        if (pts.isNotEmpty()) {
            val startMid = Offset((pts.last().sx + pts.first().sx) * 0.5f, (pts.last().sy + pts.first().sy) * 0.5f)
            moveTo(startMid.x, startMid.y)
            for (i in pts.indices) {
                val cur = pts[i]
                val next = pts[(i + 1) % pts.size]
                val midX = (cur.sx + next.sx) * 0.5f
                val midY = (cur.sy + next.sy) * 0.5f
                quadraticTo(cur.sx, cur.sy, midX, midY)
            }
            close()
        }
    }

    val centerGlow = project(0.05f, 0.12f, 0f)
    if (!frontPass) {
        // Deep realistic pericardium & layered myocardium shading behind chambers
        drawPath(
            path = heartPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x88C62828),
                    Color(0x667B1126),
                    Color(0x40380714),
                ),
                center = Offset(centerGlow.sx - 24f, centerGlow.sy - 24f),
                radius = size.minDimension * 0.44f,
            ),
        )
        // Subtle oblique myocardial muscle fiber striations
        clipPath(heartPath) {
            for (s in -3..4) {
                val pA = project(-0.62f, -0.18f + s * 0.14f, -0.17f * pulse)
                val pB = project(0.60f, 0.16f + s * 0.14f, -0.17f * pulse)
                drawLine(
                    color = Color(0x26FFAB91),
                    start = Offset(pA.sx, pA.sy),
                    end = Offset(pB.sx, pB.sy),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round,
                )
            }
        }
        drawPath(
            path = heartPath,
            color = Color(0x99FF8A80),
            style = Stroke(width = 3.6f),
        )
    } else if (!xRayMode) {
        // Soft epicardial specular rim & branching coronary vessels with vein contrast
        drawPath(
            path = heartPath,
            color = Color(0x4DFF8A80),
            style = Stroke(width = 2.2f),
        )

        val cRoot = project(0.04f, -0.20f, 0.30f * pulse)
        val cMid = project(0.08f, 0.18f, 0.36f * pulse)
        val cApex = project(0.24f, 0.56f, 0.24f * pulse)
        val cBranchL = project(-0.20f, 0.24f, 0.32f * pulse)
        val cBranchL2 = project(-0.30f, 0.42f, 0.22f * pulse)
        val cBranchR = project(0.36f, 0.22f, 0.26f * pulse)
        val cBranchR2 = project(0.42f, 0.40f, 0.18f * pulse)

        val coronaryPath = Path().apply {
            moveTo(cRoot.sx, cRoot.sy)
            quadraticTo(cMid.sx - 10f, cMid.sy, cApex.sx, cApex.sy)
        }
        val branch1 = Path().apply {
            moveTo(cMid.sx, cMid.sy)
            quadraticTo((cMid.sx + cBranchL.sx) * 0.5f, cMid.sy + 14f, cBranchL.sx, cBranchL.sy)
            quadraticTo(cBranchL.sx - 6f, cBranchL.sy + 14f, cBranchL2.sx, cBranchL2.sy)
        }
        val branch2 = Path().apply {
            moveTo(cMid.sx, cMid.sy)
            quadraticTo((cMid.sx + cBranchR.sx) * 0.5f, cMid.sy - 8f, cBranchR.sx, cBranchR.sy)
            quadraticTo(cBranchR.sx + 4f, cBranchR.sy + 12f, cBranchR2.sx, cBranchR2.sy)
        }

        val vesselAlpha = (0.52f + 0.20f * sin(animTime * 4f)).coerceIn(0.38f, 0.78f)
        // Dark contact edge under coronary arteries for raised 3D vessel feel
        drawPath(coronaryPath, color = Color(0x55200208), style = Stroke(width = 6.8f, cap = StrokeCap.Round))
        drawPath(coronaryPath, color = Color(0xFFFF1744).copy(alpha = vesselAlpha), style = Stroke(width = 4.4f, cap = StrokeCap.Round))
        drawPath(coronaryPath, color = Color.White.copy(alpha = vesselAlpha * 0.45f), style = Stroke(width = 1.4f, cap = StrokeCap.Round))

        drawPath(branch1, color = Color(0x440D1B2A), style = Stroke(width = 5.0f, cap = StrokeCap.Round))
        drawPath(branch1, color = Color(0xFF2979FF).copy(alpha = vesselAlpha * 0.88f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
        drawPath(branch1, color = Color.White.copy(alpha = vesselAlpha * 0.32f), style = Stroke(width = 1.0f, cap = StrokeCap.Round))

        drawPath(branch2, color = Color(0x55200208), style = Stroke(width = 5.0f, cap = StrokeCap.Round))
        drawPath(branch2, color = Color(0xFFFF5252).copy(alpha = vesselAlpha * 0.92f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
        drawPath(branch2, color = Color.White.copy(alpha = vesselAlpha * 0.35f), style = Stroke(width = 1.0f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawDnaDoubleHelixPass(
    frontPass: Boolean,
    animTime: Float,
    explodeFactor: Float,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val steps = 34
    val radius = 0.36f + explodeFactor * 0.12f
    val heightSpan = 1.44f
    val twist = animTime * 0.9f

    var prevA: ProjectedVec3? = null
    var prevB: ProjectedVec3? = null

    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val y = -heightSpan * 0.5f + t * heightSpan
        val theta = t * 4.2f * PI.toFloat() + twist
        val ax = radius * cos(theta)
        val az = radius * sin(theta)
        val bx = -ax
        val bz = -az

        val pa = project(ax, y, az)
        val pb = project(bx, y, bz)

        // Base-pair rung every 3 steps with realistic hydrogen-bond dots (2 for A-T, 3 for G-C)
        if (i % 3 == 0) {
            val midZ = (pa.sz + pb.sz) * 0.5f
            if ((midZ >= 0f) == frontPass) {
                val depthAlpha = (0.58f + (midZ + 0.5f) * 0.40f).coerceIn(0.45f, 0.98f)
                val midX = (pa.sx + pb.sx) * 0.5f
                val midY = (pa.sy + pb.sy) * 0.5f
                val isGC = (i / 3) % 2 == 0
                val leftCol = if (isGC) Color(0xFFE91E63) else Color(0xFFFFB300)
                val rightCol = if (isGC) Color(0xFF00E676) else Color(0xFF40C4FF)
                val dx = pb.sx - pa.sx
                val dy = pb.sy - pa.sy
                val p1 = Offset(pa.sx + dx * 0.42f, pa.sy + dy * 0.42f)
                val p2 = Offset(pa.sx + dx * 0.58f, pa.sy + dy * 0.58f)
                drawLine(leftCol.copy(alpha = depthAlpha), Offset(pa.sx, pa.sy), p1, strokeWidth = 6.0f, cap = StrokeCap.Round)
                drawLine(rightCol.copy(alpha = depthAlpha), p2, Offset(pb.sx, pb.sy), strokeWidth = 6.0f, cap = StrokeCap.Round)
                // Glossy top specular line on rung
                drawLine(Color.White.copy(alpha = depthAlpha * 0.35f), Offset(pa.sx, pa.sy - 1.5f), Offset(pb.sx, pb.sy - 1.5f), strokeWidth = 1.2f, cap = StrokeCap.Round)
                // Hydrogen bond dots (3 for G-C, 2 for A-T)
                val len = hypot(dx, dy).coerceAtLeast(1f)
                val nx = -dy / len
                val ny = dx / len
                val offsets = if (isGC) listOf(-4.5f, 0f, 4.5f) else listOf(-3.2f, 3.2f)
                offsets.forEach { off ->
                    drawCircle(
                        color = Color.White.copy(alpha = depthAlpha * 0.92f),
                        radius = 2.0f,
                        center = Offset(midX + nx * off, midY + ny * off),
                    )
                }
            }
        }

        prevA?.let { p ->
            val midZ = (p.sz + pa.sz) * 0.5f
            if ((midZ >= 0f) == frontPass) {
                val depthShade = (0.62f + (midZ + 0.5f) * 0.38f).coerceIn(0.45f, 1f)
                drawLine(Color(0x4400E5FF), Offset(p.sx, p.sy), Offset(pa.sx, pa.sy), strokeWidth = 13.5f, cap = StrokeCap.Round)
                drawLine(Color(0xFF00ACC1).copy(alpha = depthShade), Offset(p.sx, p.sy), Offset(pa.sx, pa.sy), strokeWidth = 7.4f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.65f * depthShade), Offset(p.sx - 1.4f, p.sy - 1.4f), Offset(pa.sx - 1.4f, pa.sy - 1.4f), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
        }
        prevB?.let { p ->
            val midZ = (p.sz + pb.sz) * 0.5f
            if ((midZ >= 0f) == frontPass) {
                val depthShade = (0.62f + (midZ + 0.5f) * 0.38f).coerceIn(0.45f, 1f)
                drawLine(Color(0x44B388FF), Offset(p.sx, p.sy), Offset(pb.sx, pb.sy), strokeWidth = 13.5f, cap = StrokeCap.Round)
                drawLine(Color(0xFF7E57C2).copy(alpha = depthShade), Offset(p.sx, p.sy), Offset(pb.sx, pb.sy), strokeWidth = 7.4f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.62f * depthShade), Offset(p.sx - 1.4f, p.sy - 1.4f), Offset(pb.sx - 1.4f, pb.sy - 1.4f), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
        }
        prevA = pa
        prevB = pb
    }
}

private fun DrawScope.drawEyeScleraCutaway(
    frontPass: Boolean,
    xRayMode: Boolean,
    project: (Float, Float, Float) -> ProjectedVec3,
) {
    val pts = (0..32).map { i ->
        val a = (i / 32f) * 2f * PI.toFloat()
        project(0.05f + 0.68f * cos(a), 0.56f * sin(a), if (frontPass) 0.14f else -0.14f)
    }
    val scleraPath = Path().apply {
        pts.forEachIndexed { idx, v -> if (idx == 0) moveTo(v.sx, v.sy) else lineTo(v.sx, v.sy) }
        close()
    }
    if (!frontPass) {
        drawPath(scleraPath, color = Color(0x1EE0F7FA))
        drawPath(scleraPath, color = Color(0x66B2EBF2), style = Stroke(width = 2.8f))
    } else if (!xRayMode) {
        drawPath(scleraPath, color = Color(0x3880DEEA), style = Stroke(width = 2.0f))
    }
}

private fun DrawScope.drawSceneLinksAndFlows(
    scene: Science3DScene,
    isHeartScene: Boolean,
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
            drawLine(Color(0x44FFFDE7), Offset(white.sx, white.sy), Offset(prism.sx, prism.sy), strokeWidth = 14f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFFFFF), Offset(white.sx, white.sy), Offset(prism.sx, prism.sy), strokeWidth = 4.5f, cap = StrokeCap.Round)
        }
        if (prism != null && red != null && violet != null) {
            val rainbowColors = listOf(
                Color(0xFFFF1744),
                Color(0xFFFF6D00),
                Color(0xFFFFEA00),
                Color(0xFF00E676),
                Color(0xFF00E5FF),
                Color(0xFF2979FF),
                Color(0xFFD500F9),
            )
            rainbowColors.forEachIndexed { idx, col ->
                val t = idx / (rainbowColors.size - 1).toFloat()
                val tx = red.sx + (violet.sx - red.sx) * t
                val ty = red.sy + (violet.sy - red.sy) * t
                drawLine(col.copy(alpha = 0.28f), Offset(prism.sx, prism.sy), Offset(tx, ty), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(col.copy(alpha = 0.92f), Offset(prism.sx, prism.sy), Offset(tx, ty), strokeWidth = 3.2f, cap = StrokeCap.Round)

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
            isHeartScene -> {
                val isOxygenated = link.fromId in listOf("lungs_node", "la", "lv") ||
                    link.labelBn.contains("O₂") || link.labelBn.contains("বিশুদ্ধ")
                val vesselColor = if (isOxygenated) Color(0xFFFF5252) else Color(0xFF448AFF)
                val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f - 20f)
                val tubePath = Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(mid.x, mid.y, end.x, end.y)
                }
                drawPath(tubePath, color = vesselColor.copy(alpha = 0.28f), style = Stroke(width = 16f, cap = StrokeCap.Round))
                drawPath(tubePath, color = vesselColor.copy(alpha = 0.84f), style = Stroke(width = 7.2f, cap = StrokeCap.Round))
                drawPath(tubePath, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 2.2f, cap = StrokeCap.Round))

                for (dot in 0..1) {
                    val t = ((animTime * 0.62f + idx * 0.16f + dot * 0.5f) % 1f)
                    val omt = 1f - t
                    val bx = omt * omt * start.x + 2f * omt * t * mid.x + t * t * end.x
                    val by = omt * omt * start.y + 2f * omt * t * mid.y + t * t * end.y
                    drawCircle(Color.White, radius = 5.4f, center = Offset(bx, by))
                    drawCircle(vesselColor, radius = 3.8f, center = Offset(bx, by))
                }
            }
            scene.id == "water_molecule" && !link.dashed -> {
                drawLine(Color(0x55000000), start + Offset(2f, 3f), end + Offset(2f, 3f), strokeWidth = 15f, cap = StrokeCap.Round)
                drawLine(Color(0xFFB0BEC5), start, end, strokeWidth = 12f, cap = StrokeCap.Round)
                drawLine(Color(0xFFECEFF1), start - Offset(1.5f, 1.5f), end - Offset(1.5f, 1.5f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
                val pulseR = 6f + 2f * sin(animTime * 4f + idx)
                drawCircle(Color(0x884FC3F7), radius = pulseR * 1.8f, center = mid)
                drawCircle(Color(0xFFE1F5FE), radius = pulseR * 0.7f, center = mid)
            }
            else -> {
                val baseColor = if (link.dashed) Color(0x9980DEEA) else Color(a.part.colorArgb).copy(alpha = 0.85f)
                val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f - if (link.dashed) 0f else 12f)
                val linkPath = Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(mid.x, mid.y, end.x, end.y)
                }
                drawPath(
                    path = linkPath,
                    color = baseColor.copy(alpha = 0.25f),
                    style = Stroke(width = if (link.dashed) 5f else 10f, cap = StrokeCap.Round),
                )
                drawPath(
                    path = linkPath,
                    color = baseColor,
                    style = Stroke(
                        width = if (link.dashed) 2.6f else 4.2f,
                        cap = StrokeCap.Round,
                        pathEffect = if (link.dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null,
                    ),
                )
                if (!link.dashed) {
                    val pulseT = ((animTime * 0.52f + idx * 0.19f) % 1f)
                    val omt = 1f - pulseT
                    val px = omt * omt * start.x + 2f * omt * pulseT * mid.x + pulseT * pulseT * end.x
                    val py = omt * omt * start.y + 2f * omt * pulseT * mid.y + pulseT * pulseT * end.y
                    drawCircle(Color.White, radius = 4.4f, center = Offset(px, py))
                    drawCircle(baseColor, radius = 2.8f, center = Offset(px, py))
                }
            }
        }
    }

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
    val rawColor = Color(proj.part.colorArgb)
    // Atmospheric depth perspective: distant parts slightly darken so foreground pops clearly
    val depthShade = (0.80f + ((proj.sz + 1.0f) * 0.14f)).coerceIn(0.68f, 1.08f)
    val bodyColor = Color(
        red = (rawColor.red * depthShade).coerceIn(0f, 1f),
        green = (rawColor.green * depthShade).coerceIn(0f, 1f),
        blue = (rawColor.blue * depthShade).coerceIn(0f, 1f),
        alpha = rawColor.alpha,
    )
    val alphaFactor = if (xRayMode) 0.55f else 1f
    val sxFactor = proj.part.scaleX.coerceIn(0.45f, 2.2f)
    val syFactor = proj.part.scaleY.coerceIn(0.45f, 2.2f)
    val rotDeg = proj.part.rotDeg

    if (isSelected) {
        val pulseR = proj.sr * max(sxFactor, syFactor).coerceAtMost(1.45f) + 9f + 3f * sin(animTime * 5f)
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
            val nucleons = NucleusClusterSeeds.map { n ->
                val p = project(
                    proj.wx + n.x * proj.part.radius * 0.9f,
                    proj.wy + n.y * proj.part.radius * 0.9f,
                    proj.wz + n.z * proj.part.radius * 0.9f,
                )
                Triple(p, n.isProton, proj.sr * 0.34f)
            }.sortedBy { it.first.sz }

            nucleons.forEach { (np, isProton, nr) ->
                val nColor = if (isProton) bodyColor else Color(0xFF455A64)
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
            for (r in 0 until 12) {
                val ang = animTime * 0.25f + r * (PI.toFloat() / 6f)
                val inner = center + Offset(cos(ang), sin(ang)) * (proj.sr * 0.9f)
                val outer = center + Offset(cos(ang), sin(ang)) * (proj.sr * (1.28f + 0.14f * sin(animTime * 4f + r)))
                drawLine(Color(0x88FFD54F), inner, outer, strokeWidth = 4f, cap = StrokeCap.Round)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFE0), Color(0xFFFFCA28), bodyColor, Color(0xFFD84315)),
                    center = center - Offset(proj.sr * 0.25f, proj.sr * 0.25f),
                    radius = proj.sr * 1.35f,
                ),
                radius = proj.sr,
                center = center,
            )
        }

        Science3DShape.PLANET_EARTH -> {
            val axisTilt = Math.toRadians(23.5).toFloat()
            val axisLen = proj.sr * 1.48f
            val dx = sin(axisTilt) * axisLen
            val dy = cos(axisTilt) * axisLen
            drawLine(Color(0x9980DEEA), center + Offset(dx, -dy), center + Offset(-dx, dy), strokeWidth = 2.4f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x7740C4FF), Color.Transparent),
                    center = center,
                    radius = proj.sr * 1.28f,
                ),
                radius = proj.sr * 1.28f,
                center = center,
            )
            drawGlossySphere(center, proj.sr, Color(0xFF1565C0), alpha = alphaFactor)

            val clipCircle = Path().apply {
                addOval(Rect(center.x - proj.sr, center.y - proj.sr, center.x + proj.sr, center.y + proj.sr))
            }
            clipPath(clipCircle) {
                val spinShift = (animTime * 0.4f) % (2f * PI.toFloat())
                val c1x = center.x + sin(spinShift) * proj.sr * 0.45f
                val c2x = center.x + sin(spinShift + 2.3f) * proj.sr * 0.55f
                drawCircle(Color(0xCC43A047), radius = proj.sr * 0.36f, center = Offset(c1x, center.y - proj.sr * 0.14f))
                drawCircle(Color(0xCC66BB6A), radius = proj.sr * 0.28f, center = Offset(c2x, center.y + proj.sr * 0.22f))
                drawCircle(Color(0xAAFFFFFF), radius = proj.sr * 0.28f, center = Offset(center.x, center.y - proj.sr * 0.92f))
                drawLine(
                    Color(0x66FFFFFF),
                    Offset(center.x - proj.sr * 0.6f, center.y + proj.sr * 0.05f),
                    Offset(center.x + proj.sr * 0.4f, center.y - proj.sr * 0.12f),
                    strokeWidth = proj.sr * 0.12f,
                    cap = StrokeCap.Round,
                )
                // Soft crescent day/night terminator shadow on far side
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x55040B1A), Color(0xBB02060E)),
                        center = Offset(center.x - proj.sr * 0.42f, center.y - proj.sr * 0.34f),
                        radius = proj.sr * 1.48f,
                    ),
                    radius = proj.sr,
                    center = center,
                )
            }
            // Curved atmospheric scattering rim
            drawArc(
                color = Color(0x884FC3F7),
                startAngle = 155f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(center.x - proj.sr * 1.03f, center.y - proj.sr * 1.03f),
                size = Size(proj.sr * 2.06f, proj.sr * 2.06f),
                style = Stroke(width = (proj.sr * 0.10f).coerceIn(2f, 5f), cap = StrokeCap.Round),
            )

            val moonAng = animTime * 2.4f
            val moonPos = center + Offset(cos(moonAng) * proj.sr * 1.65f, sin(moonAng) * proj.sr * 0.72f)
            drawGlossySphere(moonPos, (proj.sr * 0.26f).coerceAtLeast(5f), Color(0xFFBDBDBD), alpha = alphaFactor)
        }

        Science3DShape.PLANET_RINGED -> {
            drawArcRing(center, proj.sr * 2.15f, proj.sr * 0.60f, -18f, isBackHalf = true)
            drawGlossySphere(center, proj.sr, bodyColor, alpha = alphaFactor)
            val clipCircle = Path().apply {
                addOval(Rect(center.x - proj.sr, center.y - proj.sr, center.x + proj.sr, center.y + proj.sr))
            }
            clipPath(clipCircle) {
                drawLine(Color(0x55FFF8E1), center - Offset(proj.sr, proj.sr * 0.28f), center + Offset(proj.sr, -proj.sr * 0.28f), strokeWidth = proj.sr * 0.22f)
                drawLine(Color(0x44A1887F), center - Offset(proj.sr, -proj.sr * 0.04f), center + Offset(proj.sr, proj.sr * 0.04f), strokeWidth = proj.sr * 0.16f)
                drawLine(Color(0x3D6D4C41), center - Offset(proj.sr, -proj.sr * 0.24f), center + Offset(proj.sr, proj.sr * 0.24f), strokeWidth = proj.sr * 0.14f)
                // Soft terminator shadow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x440B0704), Color(0xAA040302)),
                        center = Offset(center.x - proj.sr * 0.40f, center.y - proj.sr * 0.35f),
                        radius = proj.sr * 1.45f,
                    ),
                    radius = proj.sr,
                    center = center,
                )
            }
            drawArcRing(center, proj.sr * 2.15f, proj.sr * 0.60f, -18f, isBackHalf = false)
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
            val angleDeg = if (rotDeg != 0f) rotDeg else if (proj.part.id.contains("chloro")) -24f else 28f
            val w = proj.sr * 2.15f * sxFactor
            val h = proj.sr * 1.22f * syFactor
            rotate(degrees = angleDeg, pivot = center) {
                val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
                drawRoundRect(
                    color = bodyColor.copy(alpha = 0.25f),
                    topLeft = topLeft - Offset(4f, 4f),
                    size = Size(w + 8f, h + 8f),
                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                )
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
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = proj.sr * 0.18f,
                center = center - Offset(proj.sr * 0.36f, proj.sr * 0.36f),
            )
        }

        Science3DShape.LUNGS_PAIR -> {
            val breathe = 1f + 0.055f * sin(animTime * 2.3f)
            val lobeW = proj.sr * 0.88f * breathe
            val lobeH = proj.sr * 1.38f * breathe
            // Trachea tube + cartilage C-rings
            val tracheaTop = center - Offset(0f, lobeH * 0.84f)
            val tracheaBot = center - Offset(0f, lobeH * 0.14f)
            drawLine(Color(0xFF90CAF9), tracheaTop, tracheaBot, strokeWidth = 8.5f, cap = StrokeCap.Round)
            for (r in 0..4) {
                val ry = tracheaTop.y + (tracheaBot.y - tracheaTop.y) * (r / 4f)
                drawLine(Color(0xFFE3F2FD), Offset(center.x - 5.5f, ry), Offset(center.x + 5.5f, ry), strokeWidth = 1.6f, cap = StrokeCap.Round)
            }
            listOf(-1f, 1f).forEach { dir ->
                val lc = center + Offset(dir * lobeW * 0.68f, 0.02f * lobeH)
                val topL = Offset(lc.x - lobeW * 0.5f, lc.y - lobeH * 0.5f)
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFCDD2), bodyColor, bodyColor.copy(red = bodyColor.red * 0.44f, green = bodyColor.green * 0.44f, blue = bodyColor.blue * 0.44f)),
                        center = lc - Offset(lobeW * 0.2f, lobeH * 0.25f),
                        radius = lobeH,
                    ),
                    topLeft = topL,
                    size = Size(lobeW, lobeH),
                    cornerRadius = CornerRadius(lobeW * 0.48f, lobeW * 0.48f),
                )
                // Glossy pleura highlight rim
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f * alphaFactor),
                    topLeft = topL,
                    size = Size(lobeW, lobeH),
                    cornerRadius = CornerRadius(lobeW * 0.48f, lobeW * 0.48f),
                    style = Stroke(width = 1.6f),
                )
                // Bronchi branching tree inside each lobe
                val branchStart = Offset(center.x, tracheaBot.y)
                val bMid = Offset(lc.x - dir * lobeW * 0.08f, lc.y - lobeH * 0.04f)
                drawLine(Color(0x99E3F2FD), branchStart, bMid, strokeWidth = 3.2f, cap = StrokeCap.Round)
                drawLine(Color(0x77E3F2FD), bMid, Offset(lc.x + dir * lobeW * 0.20f, lc.y - lobeH * 0.22f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                drawLine(Color(0x77E3F2FD), bMid, Offset(lc.x + dir * lobeW * 0.22f, lc.y + lobeH * 0.14f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                drawLine(Color(0x66E3F2FD), bMid, Offset(lc.x - dir * lobeW * 0.12f, lc.y + lobeH * 0.28f), strokeWidth = 1.5f, cap = StrokeCap.Round)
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
            val cw = proj.sr * 1.15f * sxFactor
            val ch = proj.sr * 1.85f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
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
                drawOval(
                    color = Color.White.copy(alpha = 0.38f * alphaFactor),
                    topLeft = Offset(topLeft.x + cw * 0.08f, topLeft.y + 2f),
                    size = Size(cw * 0.84f, cw * 0.32f),
                )
            }
        }

        Science3DShape.HEART_CHAMBER -> {
            // Sculpted muscular anatomical ovoid chamber (rotated & stretched)
            val w = proj.sr * 1.85f * sxFactor
            val h = proj.sr * 2.05f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val tl = Offset(center.x - w / 2f, center.y - h / 2f)
                // Soft muscular outer aura
                drawOval(
                    color = bodyColor.copy(alpha = 0.24f * alphaFactor),
                    topLeft = tl - Offset(4f, 4f),
                    size = Size(w + 8f, h + 8f),
                )
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f * alphaFactor),
                            bodyColor.copy(alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.44f, green = bodyColor.green * 0.44f, blue = bodyColor.blue * 0.44f, alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.22f, green = bodyColor.green * 0.22f, blue = bodyColor.blue * 0.22f, alpha = alphaFactor),
                        ),
                        center = Offset(center.x - w * 0.18f, center.y - h * 0.20f),
                        radius = max(w, h) * 0.9f,
                    ),
                    topLeft = tl,
                    size = Size(w, h),
                )
                // Muscular trabeculae / myocardial fiber striations + specular valve ring accent
                drawArc(
                    color = Color.White.copy(alpha = 0.34f * alphaFactor),
                    startAngle = 195f,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(tl.x + w * 0.12f, tl.y + h * 0.12f),
                    size = Size(w * 0.76f, h * 0.76f),
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = bodyColor.copy(red = bodyColor.red * 0.25f, green = bodyColor.green * 0.25f, blue = bodyColor.blue * 0.25f, alpha = 0.48f * alphaFactor),
                    startAngle = 25f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(tl.x + w * 0.16f, tl.y + h * 0.18f),
                    size = Size(w * 0.68f, h * 0.66f),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round),
                )
                // Glossy valve ring hint on upper chamber rim
                if (proj.part.id.contains("valve") || proj.part.id in listOf("ra", "la", "rv", "lv")) {
                    drawOval(
                        color = Color(0x55FFF59D),
                        topLeft = Offset(center.x - w * 0.22f, tl.y + h * 0.08f),
                        size = Size(w * 0.44f, (h * 0.14f).coerceAtLeast(5f)),
                        style = Stroke(width = 1.6f),
                    )
                }
                drawOval(
                    color = Color.White.copy(alpha = 0.28f * alphaFactor),
                    topLeft = tl,
                    size = Size(w, h),
                    style = Stroke(width = 1.8f),
                )
            }
        }

        Science3DShape.VESSEL_TUBE -> {
            // Curved 3D tubular artery/vein/nerve/duct with open circular lumen
            val w = proj.sr * 0.95f * sxFactor
            val h = proj.sr * 2.15f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val tl = Offset(center.x - w / 2f, center.y - h / 2f)
                drawRoundRect(
                    color = bodyColor.copy(alpha = 0.22f * alphaFactor),
                    topLeft = tl - Offset(3f, 3f),
                    size = Size(w + 6f, h + 6f),
                    cornerRadius = CornerRadius(w * 0.45f, w * 0.45f),
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            bodyColor.copy(red = bodyColor.red * 0.36f, green = bodyColor.green * 0.36f, blue = bodyColor.blue * 0.36f, alpha = alphaFactor),
                            Color.White.copy(alpha = 0.78f * alphaFactor),
                            bodyColor.copy(alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.30f, green = bodyColor.green * 0.30f, blue = bodyColor.blue * 0.30f, alpha = alphaFactor),
                        ),
                        startX = tl.x,
                        endX = tl.x + w,
                    ),
                    topLeft = tl,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w * 0.48f, w * 0.48f),
                )
                // Dark hollow arterial/venous lumen rim at top opening
                drawOval(
                    color = Color(0xCC1A080C),
                    topLeft = Offset(tl.x + w * 0.16f, tl.y + 3f),
                    size = Size(w * 0.68f, (w * 0.34f).coerceAtLeast(6f)),
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.55f * alphaFactor),
                    topLeft = Offset(tl.x + w * 0.12f, tl.y + 2f),
                    size = Size(w * 0.76f, (w * 0.40f).coerceAtLeast(8f)),
                    style = Stroke(width = 1.6f),
                )
            }
        }

        Science3DShape.BRAIN_LOBE -> {
            // Sculpted brain cortex lobe with folded gyri & sulci convolutions
            val w = proj.sr * 1.95f * sxFactor
            val h = proj.sr * 1.75f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val tl = Offset(center.x - w / 2f, center.y - h / 2f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.70f * alphaFactor),
                            bodyColor.copy(alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.45f, green = bodyColor.green * 0.45f, blue = bodyColor.blue * 0.45f, alpha = alphaFactor),
                        ),
                        center = Offset(center.x - w * 0.22f, center.y - h * 0.22f),
                        radius = max(w, h),
                    ),
                    topLeft = tl,
                    size = Size(w, h),
                )
                val sulciColor = bodyColor.copy(
                    red = bodyColor.red * 0.32f,
                    green = bodyColor.green * 0.32f,
                    blue = bodyColor.blue * 0.32f,
                    alpha = 0.85f * alphaFactor,
                )
                val folds = Path().apply {
                    moveTo(tl.x + w * 0.20f, center.y - h * 0.18f)
                    cubicTo(center.x - w * 0.08f, tl.y + h * 0.16f, center.x + w * 0.08f, center.y + h * 0.04f, tl.x + w * 0.80f, center.y - h * 0.12f)
                    moveTo(tl.x + w * 0.24f, center.y + h * 0.14f)
                    cubicTo(center.x - w * 0.05f, center.y - h * 0.02f, center.x + w * 0.12f, center.y + h * 0.34f, tl.x + w * 0.76f, center.y + h * 0.16f)
                    moveTo(tl.x + w * 0.32f, tl.y + h * 0.24f)
                    cubicTo(center.x, tl.y + h * 0.34f, center.x + w * 0.16f, tl.y + h * 0.18f, tl.x + w * 0.68f, tl.y + h * 0.28f)
                }
                // Dual-tone sulci shadow + raised gyri highlight ridge
                drawPath(folds, color = sulciColor, style = Stroke(width = 3.8f, cap = StrokeCap.Round))
                drawPath(
                    Path().apply {
                        moveTo(tl.x + w * 0.20f, center.y - h * 0.21f)
                        cubicTo(center.x - w * 0.08f, tl.y + h * 0.13f, center.x + w * 0.08f, center.y + h * 0.01f, tl.x + w * 0.80f, center.y - h * 0.15f)
                        moveTo(tl.x + w * 0.24f, center.y + h * 0.11f)
                        cubicTo(center.x - w * 0.05f, center.y - h * 0.05f, center.x + w * 0.12f, center.y + h * 0.31f, tl.x + w * 0.76f, center.y + h * 0.13f)
                    },
                    color = Color.White.copy(alpha = 0.26f * alphaFactor),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                )
                drawOval(color = Color.White.copy(alpha = 0.35f * alphaFactor), topLeft = tl, size = Size(w, h), style = Stroke(width = 1.6f))
            }
        }

        Science3DShape.KIDNEY_BEAN -> {
            // Authentic bean-shaped kidney showing fibrous capsule, renal cortex, hilum pelvis, and striated pyramids
            val w = proj.sr * 1.65f * sxFactor
            val h = proj.sr * 2.15f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val beanPath = Path().apply {
                    moveTo(center.x + w * 0.16f, center.y - h * 0.14f)
                    cubicTo(center.x + w * 0.45f, center.y - h * 0.56f, center.x - w * 0.62f, center.y - h * 0.55f, center.x - w * 0.48f, center.y)
                    cubicTo(center.x - w * 0.56f, center.y + h * 0.55f, center.x + w * 0.45f, center.y + h * 0.56f, center.x + w * 0.16f, center.y + h * 0.14f)
                    quadraticTo(center.x - w * 0.06f, center.y, center.x + w * 0.16f, center.y - h * 0.14f)
                    close()
                }
                drawPath(
                    path = beanPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.62f * alphaFactor),
                            bodyColor.copy(alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.42f, green = bodyColor.green * 0.42f, blue = bodyColor.blue * 0.42f, alpha = alphaFactor),
                        ),
                        center = Offset(center.x - w * 0.2f, center.y - h * 0.2f),
                        radius = h,
                    ),
                )
                // Fibrous outer capsule border
                drawPath(beanPath, color = Color(0xAAFFCDD2), style = Stroke(width = 2.6f))
                // Renal pelvis funnel at hilum recess
                drawOval(
                    color = Color(0xCCFFE082),
                    topLeft = Offset(center.x - w * 0.04f, center.y - h * 0.11f),
                    size = Size(w * 0.24f, h * 0.22f),
                )
                // Inner medulla striated pyramids
                for (p in -1..1) {
                    val pyCenter = Offset(center.x - w * 0.16f, center.y + p * h * 0.22f)
                    drawCircle(
                        color = Color(0x995D101D),
                        radius = w * 0.13f,
                        center = pyCenter,
                    )
                    drawLine(
                        color = Color(0x66FF8A80),
                        start = pyCenter - Offset(w * 0.08f, 0f),
                        end = pyCenter + Offset(w * 0.06f, 0f),
                        strokeWidth = 1.4f,
                    )
                }
            }
        }

        Science3DShape.EYE_GLOBE -> {
            // 3D eyeball anterior dome + limbal ring + striated iris + dark pupil + specular cornea reflection
            val r = proj.sr * max(sxFactor, syFactor)
            drawGlossySphere(center, r, Color(0xFFECEFF1), alpha = alphaFactor)
            // Outer dark limbal ring
            drawCircle(Color(0x881A237E), radius = r * 0.59f, center = center)
            // Iris disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.25f), bodyColor, bodyColor.copy(red = bodyColor.red * 0.42f, green = bodyColor.green * 0.42f, blue = bodyColor.blue * 0.42f)),
                    center = center,
                    radius = r * 0.55f,
                ),
                radius = r * 0.55f,
                center = center,
            )
            // Iris radial stroma fibers
            for (k in 0 until 18) {
                val a = k * (PI.toFloat() / 9f)
                drawLine(
                    color = Color.White.copy(alpha = if (k % 2 == 0) 0.36f else 0.18f),
                    start = center + Offset(cos(a), sin(a)) * (r * 0.26f),
                    end = center + Offset(cos(a), sin(a)) * (r * 0.52f),
                    strokeWidth = 1.3f,
                )
            }
            // Dark pupil
            drawCircle(Color(0xFF070A0F), radius = r * 0.27f, center = center)
            // Corneal dome highlight arc + dual specular glints
            drawArc(
                color = Color.White.copy(alpha = 0.42f),
                startAngle = 205f,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.90f, center.y - r * 0.90f),
                size = Size(r * 1.80f, r * 1.80f),
                style = Stroke(width = (r * 0.09f).coerceIn(1.8f, 4.5f), cap = StrokeCap.Round),
            )
            drawCircle(Color.White.copy(alpha = 0.92f), radius = r * 0.12f, center = center - Offset(r * 0.18f, r * 0.18f))
            drawCircle(Color.White.copy(alpha = 0.58f), radius = r * 0.06f, center = center + Offset(r * 0.16f, r * 0.18f))
        }

        Science3DShape.CONE_PYRAMID -> {
            // 3D shaded cone with special volcano strata, molten lava crater & smoke plume
            val isVolcano = sceneId.contains("volcano") ||
                proj.part.id.contains("volcano") ||
                proj.part.id.contains("crater") ||
                proj.part.id.contains("lava")
            val w = proj.sr * 2.1f * sxFactor
            val h = proj.sr * 2.1f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val conePath = Path().apply {
                    if (isVolcano) {
                        moveTo(center.x - w * 0.18f, center.y - h * 0.48f)
                        lineTo(center.x + w * 0.18f, center.y - h * 0.48f)
                    } else {
                        moveTo(center.x, center.y - h * 0.52f)
                    }
                    lineTo(center.x + w * 0.52f, center.y + h * 0.42f)
                    quadraticTo(center.x, center.y + h * 0.62f, center.x - w * 0.52f, center.y + h * 0.42f)
                    close()
                }
                drawPath(
                    path = conePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.55f * alphaFactor),
                            bodyColor.copy(alpha = alphaFactor),
                            bodyColor.copy(red = bodyColor.red * 0.30f, green = bodyColor.green * 0.30f, blue = bodyColor.blue * 0.30f, alpha = alphaFactor),
                        ),
                        startX = center.x - w * 0.52f,
                        endX = center.x + w * 0.52f,
                    ),
                )
                if (isVolcano) {
                    clipPath(conePath) {
                        // Sedimentary volcanic rock strata bands
                        for (b in 1..3) {
                            val by = center.y - h * 0.25f + b * h * 0.20f
                            drawLine(
                                color = Color(0x441B100A),
                                start = Offset(center.x - w * 0.55f, by),
                                end = Offset(center.x + w * 0.55f, by + h * 0.05f),
                                strokeWidth = h * 0.055f,
                            )
                        }
                        // Glowing molten magma streaks down slope
                        val lavaPulse = (0.72f + 0.28f * sin(animTime * 4.5f)).coerceIn(0.55f, 1f)
                        drawLine(
                            color = Color(0xFFFF6D00).copy(alpha = lavaPulse),
                            start = Offset(center.x - w * 0.06f, center.y - h * 0.46f),
                            end = Offset(center.x - w * 0.20f, center.y + h * 0.12f),
                            strokeWidth = (w * 0.045f).coerceIn(2.5f, 6f),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color(0xFFFFAB00).copy(alpha = lavaPulse * 0.9f),
                            start = Offset(center.x + w * 0.08f, center.y - h * 0.46f),
                            end = Offset(center.x + w * 0.22f, center.y + h * 0.05f),
                            strokeWidth = (w * 0.036f).coerceIn(2f, 5f),
                            cap = StrokeCap.Round,
                        )
                    }
                    // Glowing crater mouth
                    val craterPulse = 0.78f + 0.22f * sin(animTime * 5f)
                    drawOval(
                        color = Color(0xFFFF6D00).copy(alpha = craterPulse),
                        topLeft = Offset(center.x - w * 0.19f, center.y - h * 0.54f),
                        size = Size(w * 0.38f, (h * 0.13f).coerceAtLeast(6f)),
                    )
                    drawOval(
                        color = Color(0xFFFFEA00).copy(alpha = craterPulse * 0.85f),
                        topLeft = Offset(center.x - w * 0.12f, center.y - h * 0.52f),
                        size = Size(w * 0.24f, (h * 0.08f).coerceAtLeast(4f)),
                    )
                    // Animated translucent ash/smoke plume particles
                    for (p in 0..3) {
                        val t = ((animTime * 0.42f + p * 0.25f) % 1f)
                        val smokeY = center.y - h * (0.56f + t * 0.65f)
                        val smokeX = center.x + sin(animTime * 1.8f + p * 1.4f) * (w * 0.14f * t)
                        val smokeR = w * (0.10f + t * 0.18f)
                        drawCircle(
                            color = Color(0xFFB0BEC5).copy(alpha = (1f - t) * 0.42f),
                            radius = smokeR,
                            center = Offset(smokeX, smokeY),
                        )
                    }
                }
                drawPath(conePath, color = Color.White.copy(alpha = 0.36f * alphaFactor), style = Stroke(width = 1.8f))
            }
        }

        Science3DShape.DNA_HELIX_CORE -> {
            // Double-ring nucleotide phosphate bead
            drawCircle(
                color = bodyColor.copy(alpha = 0.32f * alphaFactor),
                radius = proj.sr * 1.45f,
                center = center,
                style = Stroke(width = 3.2f),
            )
            drawGlossySphere(center, proj.sr * 0.92f, bodyColor, alpha = alphaFactor)
        }

        Science3DShape.FLOWER_PETAL -> {
            // Botanical teardrop petal / leaf / wing with midrib vein
            val w = proj.sr * 1.5f * sxFactor
            val h = proj.sr * 2.15f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val petal = Path().apply {
                    moveTo(center.x, center.y - h * 0.52f)
                    cubicTo(center.x + w * 0.72f, center.y - h * 0.14f, center.x + w * 0.48f, center.y + h * 0.45f, center.x, center.y + h * 0.52f)
                    cubicTo(center.x - w * 0.48f, center.y + h * 0.45f, center.x - w * 0.72f, center.y - h * 0.14f, center.x, center.y - h * 0.52f)
                    close()
                }
                drawPath(
                    path = petal,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.70f * alphaFactor), bodyColor.copy(alpha = alphaFactor), bodyColor.copy(red = bodyColor.red * 0.55f, alpha = alphaFactor)),
                        startY = center.y - h * 0.5f,
                        endY = center.y + h * 0.5f,
                    ),
                )
                drawLine(Color.White.copy(alpha = 0.55f * alphaFactor), Offset(center.x, center.y - h * 0.42f), Offset(center.x, center.y + h * 0.46f), strokeWidth = 2.0f)
                drawPath(petal, color = Color.White.copy(alpha = 0.45f * alphaFactor), style = Stroke(width = 1.6f))
            }
        }

        Science3DShape.GEAR_WHEEL -> {
            // Precision valve / cog / rotor wheel with animated slow spin
            val r = proj.sr * max(sxFactor, syFactor)
            val teeth = 8
            val spin = animTime * 22f + rotDeg
            rotate(degrees = spin, pivot = center) {
                for (i in 0 until teeth) {
                    val a = i * (2f * PI.toFloat() / teeth)
                    val p1 = center + Offset(cos(a), sin(a)) * (r * 0.72f)
                    val p2 = center + Offset(cos(a), sin(a)) * (r * 1.12f)
                    drawLine(bodyColor.copy(alpha = alphaFactor), p1, p2, strokeWidth = (r * 0.28f).coerceIn(4f, 11f), cap = StrokeCap.Round)
                }
            }
            drawGlossySphere(center, r * 0.80f, bodyColor, alpha = alphaFactor)
            drawCircle(Color(0xCC0D1B2A), radius = r * 0.30f, center = center)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.32f, center = center, style = Stroke(width = 1.6f))
        }

        Science3DShape.DISC_PLATE -> {
            // Biconvex lens / retinal layer / disc plate
            val w = proj.sr * 1.75f * sxFactor
            val h = proj.sr * 1.65f * syFactor
            rotate(degrees = rotDeg, pivot = center) {
                val tl = Offset(center.x - w / 2f, center.y - h / 2f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.78f * alphaFactor), bodyColor.copy(alpha = 0.80f * alphaFactor), bodyColor.copy(red = bodyColor.red * 0.5f, alpha = alphaFactor)),
                        center = Offset(center.x - w * 0.16f, center.y - h * 0.16f),
                        radius = max(w, h),
                    ),
                    topLeft = tl,
                    size = Size(w, h),
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.65f * alphaFactor),
                    topLeft = tl,
                    size = Size(w, h),
                    style = Stroke(width = 2.2f),
                )
            }
        }

        Science3DShape.HELIX_NODE, Science3DShape.SPHERE -> {
            drawGlossySphere(center, proj.sr, bodyColor, alpha = alphaFactor)
            if (sceneId == "plant_cell" && proj.part.id == "nucleus_cell") {
                drawGlossySphere(
                    center = center + Offset(proj.sr * 0.14f, -proj.sr * 0.1f),
                    radius = proj.sr * 0.36f,
                    color = Color(0xFF311B92),
                    alpha = alphaFactor,
                )
            } else if (proj.part.shape == Science3DShape.HELIX_NODE) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f),
                    radius = proj.sr * 1.28f,
                    center = center,
                    style = Stroke(width = 1.9f),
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
    // Soft ambient glow halo
    drawCircle(
        color = color.copy(alpha = 0.22f * alpha),
        radius = radius * 1.32f,
        center = center,
    )
    // Multi-stop Phong diffuse + core shadow gradient
    val specularCenter = Offset(center.x - radius * 0.34f, center.y - radius * 0.36f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.90f * alpha),
                color.copy(
                    red = (color.red * 1.12f).coerceAtMost(1f),
                    green = (color.green * 1.12f).coerceAtMost(1f),
                    blue = (color.blue * 1.12f).coerceAtMost(1f),
                    alpha = alpha,
                ),
                color.copy(alpha = alpha),
                color.copy(red = color.red * 0.44f, green = color.green * 0.44f, blue = color.blue * 0.44f, alpha = alpha),
                color.copy(red = color.red * 0.18f, green = color.green * 0.18f, blue = color.blue * 0.18f, alpha = alpha),
            ),
            center = specularCenter,
            radius = radius * 1.72f,
        ),
        radius = radius,
        center = center,
    )
    // Sharp specular pinpoint highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.86f * alpha),
        radius = (radius * 0.15f).coerceIn(1.5f, 7f),
        center = Offset(center.x - radius * 0.36f, center.y - radius * 0.38f),
    )
    // Subtle dark AO contour edge
    drawCircle(
        color = Color(0x33000000),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.05f).coerceIn(1.0f, 2.2f)),
    )
    // Warm/cool lower Fresnel rim bounce light
    drawArc(
        color = Color.White.copy(alpha = 0.32f * alpha),
        startAngle = 18f,
        sweepAngle = 78f,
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
        // Outer translucent icy ring band
        drawArc(
            color = Color(0xAAFFE0B2),
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = (rx * 0.14f).coerceIn(4f, 11f), cap = StrokeCap.Round),
        )
        // Dark Cassini division gap between outer and inner ring bands
        drawArc(
            color = Color(0xAA0C1018),
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - rx * 0.87f, center.y - ry * 0.87f),
            size = Size(rx * 1.74f, ry * 1.74f),
            style = Stroke(width = (rx * 0.032f).coerceIn(1.4f, 3.2f), cap = StrokeCap.Round),
        )
        // Inner warm dusty ring band
        drawArc(
            color = Color(0x99FFB300),
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - rx * 0.76f, center.y - ry * 0.76f),
            size = Size(rx * 1.52f, ry * 1.52f),
            style = Stroke(width = (rx * 0.08f).coerceIn(2.2f, 6f), cap = StrokeCap.Round),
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
        project(wx - half, wy - half, wz - half),
        project(wx + half, wy - half, wz - half),
        project(wx + half, wy + half, wz - half),
        project(wx - half, wy + half, wz - half),
        project(wx - half, wy - half, wz + half),
        project(wx + half, wy - half, wz + half),
        project(wx + half, wy + half, wz + half),
        project(wx - half, wy + half, wz + half),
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
    data class LabelPlan(
        val proj: Projected3DPart,
        val measured: androidx.compose.ui.text.TextLayoutResult,
        val isSelected: Boolean,
        val pillW: Float,
        val pillH: Float,
        val x: Float,
        var y: Float,
        val placeBelow: Boolean,
    )

    val padH = 8f
    val padV = 4f
    val maxY = (size.height - 36f).coerceAtLeast(16f)

    val plans = projected.sortedBy { it.sz }.map { p ->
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
        val pillW = measured.size.width + padH * 2f
        val pillH = measured.size.height + padV * 2f
        val x = (p.sx - pillW / 2f).coerceIn(8f, (size.width - pillW - 8f).coerceAtLeast(8f))
        val placeBelow = p.sy < size.height * 0.22f
        val rawY = if (placeBelow) p.sy + p.sr + 10f else p.sy - p.sr - pillH - 10f
        LabelPlan(
            proj = p,
            measured = measured,
            isSelected = isSelected,
            pillW = pillW,
            pillH = pillH,
            x = x,
            y = rawY.coerceIn(8f, (maxY - pillH).coerceAtLeast(8f)),
            placeBelow = placeBelow,
        )
    }

    // Lightweight vertical repulsion pass so Bengali labels never pile over each other
    val sortedByY = plans.sortedBy { it.y }
    val minGap = 6f
    for (i in sortedByY.indices) {
        val cur = sortedByY[i]
        for (j in 0 until i) {
            val prev = sortedByY[j]
            val overlapX = cur.x < prev.x + prev.pillW + 4f && cur.x + cur.pillW + 4f > prev.x
            if (overlapX && cur.y < prev.y + prev.pillH + minGap) {
                cur.y = (prev.y + prev.pillH + minGap).coerceIn(8f, (maxY - cur.pillH).coerceAtLeast(8f))
            }
        }
    }

    plans.forEach { plan ->
        val p = plan.proj
        val pillAnchor = Offset(
            plan.x + plan.pillW / 2f,
            if (plan.y >= p.sy) plan.y else plan.y + plan.pillH,
        )
        drawLine(
            color = if (plan.isSelected) Color(0xFFFFD54F) else Color(0x88FFFFFF),
            start = Offset(p.sx, p.sy),
            end = pillAnchor,
            strokeWidth = 1.4f,
        )
        drawRoundRect(
            color = if (plan.isSelected) Color(0xFFFFD54F) else Color(0xBA0A1628),
            topLeft = Offset(plan.x, plan.y),
            size = Size(plan.pillW, plan.pillH),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = if (plan.isSelected) Color.White else Color(0x6680DEEA),
            topLeft = Offset(plan.x, plan.y),
            size = Size(plan.pillW, plan.pillH),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 1.2f),
        )
        drawText(
            textLayoutResult = plan.measured,
            topLeft = Offset(plan.x + padH, plan.y + padV),
        )
    }
}
