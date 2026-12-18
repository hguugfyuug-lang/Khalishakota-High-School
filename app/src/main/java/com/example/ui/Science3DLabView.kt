package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BoardPriorityCatalog
import com.example.data.model.BuiltinScience3DScenes
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.PriorityTier
import com.example.data.model.Science3DPart
import com.example.data.model.Science3DScene
import com.example.data.model.StudentProfile
import kotlinx.coroutines.delay

@Composable
fun ImmersiveFullscreen3DView(
    scene: Science3DScene,
    selectedPartId: String?,
    isSpeaking: Boolean,
    onSelectPart: (Science3DPart, Boolean) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onExitFullscreen: () -> Unit,
) {
    BackHandler(onBack = onExitFullscreen)

    var yaw by remember(scene.id) { mutableFloatStateOf(0.45f) }
    var pitch by remember(scene.id) { mutableFloatStateOf(0.22f) }
    var zoom by remember(scene.id) { mutableFloatStateOf(1.12f) }
    var autoRotate by remember(scene.id) { mutableStateOf(true) }
    var animTime by remember(scene.id) { mutableFloatStateOf(0f) }
    var showPartOverlay by remember(scene.id) { mutableStateOf(false) }

    LaunchedEffect(scene.id) {
        while (true) {
            delay(32L)
            animTime += 0.032f
            if (autoRotate) {
                yaw += 0.0075f
            }
        }
    }

    val selectedPart = scene.parts.firstOrNull { it.id == selectedPartId } ?: scene.parts.firstOrNull()
    val selectedIdx = scene.parts.indexOfFirst { it.id == selectedPart?.id }.coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF02040A)),
    ) {
        // Pure unobstructed 100% fullscreen 3D model
        RealisticScience3DViewport(
            scene = scene,
            selectedPartId = if (showPartOverlay) selectedPart?.id else null,
            yaw = yaw,
            pitch = pitch,
            zoom = zoom,
            animTime = animTime,
            explodeFactor = 0f,
            xRayMode = false,
            showLabels = true,
            onRotateAndZoom = { dYaw, dPitch, gZoom ->
                if (kotlin.math.abs(dYaw) > 0.002f || kotlin.math.abs(dPitch) > 0.002f) {
                    autoRotate = false
                }
                yaw += dYaw
                pitch = (pitch + dPitch).coerceIn(-1.35f, 1.35f)
                if (gZoom != 1f) {
                    zoom = (zoom * gZoom).coerceIn(0.65f, 2.5f)
                }
            },
            onTapPart = { part ->
                autoRotate = false
                showPartOverlay = true
                onSelectPart(part, true)
            },
            onTapEmptyCanvas = {
                showPartOverlay = false
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Single discrete corner Back arrow (no top bar, no tabs, no other controls)
        Surface(
            color = Color(0x66060F1E),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(14.dp),
        ) {
            IconButton(
                onClick = onExitFullscreen,
                modifier = Modifier.testTag("exit_fullscreen_3d_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "ফিরে যান",
                    tint = Color.White,
                )
            }
        }

        // Compact translucent part card only when user taps a 3D part; tapping empty space hides it
        AnimatedVisibility(
            visible = showPartOverlay && selectedPart != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(14.dp),
        ) {
            selectedPart?.let { part ->
                Surface(
                    color = Color(0xD8081426),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = part.nameBn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFFD54F),
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = part.roleBn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF80DEEA),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val speech = "${part.nameBn}। ${part.roleBn}। ${part.explanationBn}"
                                        if (isSpeaking) onStopSpeaking() else onSpeakText(speech)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "অংশের ব্যাখ্যা শুনুন",
                                        tint = Color.White,
                                    )
                                }
                                IconButton(onClick = { showPartOverlay = false }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "বন্ধ করুন",
                                        tint = Color(0xFFB0BEC5),
                                    )
                                }
                            }
                        }

                        Text(
                            text = part.explanationBn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFECEFF1),
                        )

                        if (scene.parts.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        val prevIdx = if (selectedIdx <= 0) scene.parts.lastIndex else selectedIdx - 1
                                        onSelectPart(scene.parts[prevIdx], true)
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "আগের অংশ",
                                        tint = Color.White,
                                    )
                                }
                                Text(
                                    text = "${selectedIdx + 1} / ${scene.parts.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF80DEEA),
                                )
                                IconButton(
                                    onClick = {
                                        val nextIdx = (selectedIdx + 1) % scene.parts.size
                                        onSelectPart(scene.parts[nextIdx], true)
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "পরের অংশ",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Science3DLabSection(
    scene: Science3DScene,
    selectedPartId: String?,
    isGenerating3D: Boolean,
    isSpeaking: Boolean,
    onSelectBuiltinScene: (Science3DScene) -> Unit,
    onSelectPart: (Science3DPart, Boolean) -> Unit,
    onGenerateCustom3D: (String) -> Unit,
    onEnterFullscreen3D: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    var topicInput by remember { mutableStateOf("") }
    var yaw by remember(scene.id) { mutableFloatStateOf(0.45f) }
    var pitch by remember(scene.id) { mutableFloatStateOf(0.24f) }
    var zoom by remember(scene.id) { mutableFloatStateOf(1.0f) }
    var autoRotate by remember { mutableStateOf(true) }
    var animTime by remember { mutableFloatStateOf(0f) }
    var isExploded by remember(scene.id) { mutableStateOf(false) }
    var xRayMode by remember(scene.id) { mutableStateOf(false) }
    var showLabels by remember { mutableStateOf(true) }

    val explodeFactor by animateFloatAsState(
        targetValue = if (isExploded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "explode_3d",
    )

    // Continuous 30 FPS physics/orbital animation loop (keeps running smoothly even if autoRotate paused)
    LaunchedEffect(scene.id) {
        while (true) {
            delay(32L)
            animTime += 0.032f
            if (autoRotate) {
                yaw += 0.0085f
            }
        }
    }

    val selectedPart = scene.parts.firstOrNull { it.id == selectedPartId } ?: scene.parts.firstOrNull()
    val selectedIdx = scene.parts.indexOfFirst { it.id == selectedPart?.id }.coerceAtLeast(0)

    val quickTopics = remember {
        listOf(
            "ডিএনএ (DNA Double Helix)",
            "মানুষের চোখ ও লেন্স",
            "কিডনি ও নেফ্রন",
            "তড়িৎ চুম্বকীয় আবেশ",
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Custom AI 3D Generator Prompt
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "3D বিজ্ঞান স্টুডিও (ধরে ধরে বুঝুন)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "যেকোনো বিষয় লিখুন বা নিচের বাস্তবসম্মত 3D মডেল দুই আঙুলে জুম করে, ঘুরিয়ে ও অংশে ট্যাপ করে বুঝুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it },
                        label = { Text("যেকোনো বিষয় (যেমন: ডিএনএ, কিডনি, চোখ)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("science_3d_topic_input"),
                    )
                    Button(
                        onClick = { onGenerateCustom3D(topicInput) },
                        enabled = !isGenerating3D,
                        modifier = Modifier.height(54.dp).testTag("generate_3d_button"),
                    ) {
                        if (isGenerating3D) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "3D বানান")
                        }
                    }
                }

                // Instant AI 3D Suggestion Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickTopics) { suggestion ->
                        AssistChip(
                            onClick = {
                                topicInput = suggestion
                                onGenerateCustom3D(suggestion)
                            },
                            label = { Text(suggestion) },
                            leadingIcon = {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                        )
                    }
                }

                // Built-in Realistic 3D Model Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BuiltinScience3DScenes.allScenes, key = { it.id }) { preset ->
                        FilterChip(
                            selected = scene.id == preset.id,
                            onClick = { onSelectBuiltinScene(preset) },
                            label = { Text(preset.titleBn) },
                        )
                    }
                }
            }
        }

        // 2. Interactive Realistic 3D Studio Viewport
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF071326)),
        ) {
            Column {
                // Top Header Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = scene.titleBn,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${scene.subjectBn} • ঘোরান, জুম করুন ও অংশে ট্যাপ করুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF80DEEA),
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onEnterFullscreen3D,
                            modifier = Modifier.testTag("enter_fullscreen_3d_button"),
                        ) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "পূর্ণ স্ক্রিন 3D", tint = Color(0xFFFFD54F))
                        }
                        IconButton(onClick = { autoRotate = !autoRotate }) {
                            Icon(
                                imageVector = if (autoRotate) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "স্বয়ংক্রিয় ঘূর্ণন",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = { zoom = (zoom - 0.16f).coerceIn(0.6f, 2.1f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "জুম আউট", tint = Color.White)
                        }
                        IconButton(onClick = { zoom = (zoom + 0.16f).coerceIn(0.6f, 2.1f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "জুম ইন", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                yaw = 0.45f
                                pitch = 0.24f
                                zoom = 1.0f
                                isExploded = false
                                xRayMode = false
                            }
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "রিসেট 3D", tint = Color.White)
                        }
                    }
                }

                // 3D Viewport Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    RealisticScience3DViewport(
                        scene = scene,
                        selectedPartId = selectedPart?.id,
                        yaw = yaw,
                        pitch = pitch,
                        zoom = zoom,
                        animTime = animTime,
                        explodeFactor = explodeFactor,
                        xRayMode = xRayMode,
                        showLabels = showLabels,
                        onRotateAndZoom = { dYaw, dPitch, gZoom ->
                            if (kotlin.math.abs(dYaw) > 0.002f || kotlin.math.abs(dPitch) > 0.002f) {
                                autoRotate = false
                            }
                            yaw += dYaw
                            pitch = (pitch + dPitch).coerceIn(-1.35f, 1.35f)
                            if (gZoom != 1f) {
                                zoom = (zoom * gZoom).coerceIn(0.6f, 2.2f)
                            }
                        },
                        onTapPart = { part ->
                            autoRotate = false
                            onSelectPart(part, true)
                        },
                    )

                    // Bottom floating guide bar
                    Surface(
                        color = Color(0xCC060F1D),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.TouchApp, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                            Text(
                                text = "${selectedPart?.nameBn?.substringBefore(" (") ?: "অংশ বাছুন"} (${selectedIdx + 1}/${scene.parts.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Studio Inspection Controls: Labels, X-Ray, Explode
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = showLabels,
                            onClick = { showLabels = !showLabels },
                            label = { Text("৩ডি নাম", color = if (showLabels) MaterialTheme.colorScheme.onPrimaryContainer else Color.White) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (showLabels) MaterialTheme.colorScheme.primary else Color(0xFF80DEEA),
                                )
                            },
                            modifier = Modifier.testTag("toggle_3d_labels"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = xRayMode,
                            onClick = { xRayMode = !xRayMode },
                            label = { Text("ভেতর দেখুন (X-Ray)", color = if (xRayMode) MaterialTheme.colorScheme.onPrimaryContainer else Color.White) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (xRayMode) MaterialTheme.colorScheme.primary else Color(0xFF80DEEA),
                                )
                            },
                            modifier = Modifier.testTag("toggle_3d_xray"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = isExploded,
                            onClick = { isExploded = !isExploded },
                            label = { Text("অংশ ছড়িয়ে দেখুন", color = if (isExploded) MaterialTheme.colorScheme.onPrimaryContainer else Color.White) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.OpenWith,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isExploded) MaterialTheme.colorScheme.primary else Color(0xFF80DEEA),
                                )
                            },
                            modifier = Modifier.testTag("toggle_3d_explode"),
                        )
                    }
                }
            }
        }

        // Scene Overview Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = scene.summaryBn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp),
            )
        }

        // 3. Part-by-Part Guided Selector ("ধরে ধরে বুঝুন")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            scene.parts.forEach { part ->
                FilterChip(
                    selected = part.id == selectedPart?.id,
                    onClick = {
                        autoRotate = false
                        onSelectPart(part, true)
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(part.colorArgb))
                        )
                    },
                    label = { Text(part.nameBn) },
                )
            }
        }

        // 4. Selected Part Detailed Explanation Card + Guided Tour Next/Prev
        AnimatedVisibility(visible = selectedPart != null) {
            selectedPart?.let { part ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = part.nameBn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = part.roleBn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val speech = "${part.nameBn}। ${part.roleBn}। ${part.explanationBn}"
                                    if (isSpeaking) onStopSpeaking() else onSpeakText(speech)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "অংশের ব্যাখ্যা শুনুন",
                                )
                            }
                        }

                        Text(
                            text = part.explanationBn,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        // Links connected to this part
                        val relatedLinks = scene.links.filter { it.fromId == part.id || it.toId == part.id }
                        if (relatedLinks.isNotEmpty()) {
                            val linkDesc = relatedLinks.joinToString(" • ") { l ->
                                val otherId = if (l.fromId == part.id) l.toId else l.fromId
                                val otherName = scene.parts.firstOrNull { it.id == otherId }?.nameBn ?: otherId
                                if (l.labelBn.isNotBlank()) "$otherName (${l.labelBn})" else otherName
                            }
                            Text(
                                text = "সম্পর্কিত অংশ: $linkDesc",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Step-by-step Guided Tour buttons ("একে একে ধরে বুঝুন")
                        if (scene.parts.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val prevIdx = if (selectedIdx <= 0) scene.parts.lastIndex else selectedIdx - 1
                                        onSelectPart(scene.parts[prevIdx], true)
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("আগের অংশ")
                                }
                                Button(
                                    onClick = {
                                        val nextIdx = (selectedIdx + 1) % scene.parts.size
                                        onSelectPart(scene.parts[nextIdx], true)
                                    },
                                    modifier = Modifier.weight(1f).testTag("next_3d_part_button"),
                                ) {
                                    Text("পরের অংশ বুঝুন")
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoardChapterPrioritySection(
    profile: StudentProfile,
    priorityStrategyState: AiTextUiState,
    isSpeaking: Boolean,
    onAskPriorityStrategy: (String, String) -> Unit,
    onStartExamFromChapter: (String, String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    val subjects = remember(profile.studentClass, profile.studyGroup) {
        NctbCurriculumCatalog.subjectsFor(profile.studentClass, profile.groupEnum).map { it.nameBn }
    }
    var selectedSubject by remember(subjects) { mutableStateOf(subjects.firstOrNull().orEmpty()) }
    val guide = remember(selectedSubject, profile.studentClass, profile.studyGroup) {
        BoardPriorityCatalog.getPriorityGuide(selectedSubject, profile.studentClass, profile.groupEnum)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "বোর্ড ও বার্ষিক পরীক্ষার অধ্যায়ভিত্তিক গুরুত্ব (CQ ও MCQ)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = guide.boardStructureBn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj) },
                        )
                    }
                }
            }
        }

        guide.chapters.forEach { ch ->
            val cardColor = when (ch.tier) {
                PriorityTier.HIGH_A_PLUS -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                PriorityTier.MEDIUM_ESSENTIAL -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                PriorityTier.SUPPORTING_MCQ -> MaterialTheme.colorScheme.surface
            }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = cardColor),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ch.chapterTitle,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = ch.tier.badgeBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = "• সৃজনশীল (CQ): ${ch.cqHintBn}\n• MCQ: ${ch.mcqHintBn}\n• সবচেয়ে বেশি আসে: ${ch.hotTopicsBn}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onAskPriorityStrategy(selectedSubject, ch.chapterTitle) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("AI বোর্ড সাজেশন")
                        }
                        Button(
                            onClick = { onStartExamFromChapter(selectedSubject, ch.chapterTitle, ch.hotTopicsBn) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("CQ/MCQ পরীক্ষা")
                        }
                    }
                }
            }
        }

        // AI Priority Strategy Result
        when (priorityStrategyState) {
            is AiTextUiState.Loading -> {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is AiTextUiState.Streaming, is AiTextUiState.Success -> {
                val txt = if (priorityStrategyState is AiTextUiState.Streaming) priorityStrategyState.text
                else (priorityStrategyState as AiTextUiState.Success).text
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("বোর্ড কমন ও CQ/MCQ কৌশল", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            IconButton(onClick = { if (isSpeaking) onStopSpeaking() else onSpeakText(txt) }) {
                                Icon(if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "সাজেশন শুনুন")
                            }
                        }
                        Text(txt, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            is AiTextUiState.Error -> {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(priorityStrategyState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
                }
            }
            is AiTextUiState.Idle -> Unit
        }
    }
}
