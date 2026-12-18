package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Math300Progress
import com.example.data.model.BuiltinFlashcards
import com.example.data.model.GrammarLabCatalog
import com.example.data.model.GrammarLanguage
import com.example.data.model.StudyFlashcardItem

@Composable
fun FlashcardDeckSection(
    mathProgress: Math300Progress,
    isSpeaking: Boolean,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onMarkWeakMathSolved: (Int) -> Unit,
) {
    var filterMode by remember { mutableStateOf("ALL") }
    val deck = remember(mathProgress, filterMode) {
        mutableStateListOf<StudyFlashcardItem>().apply {
            addAll(BuiltinFlashcards.buildSpacedDeck(mathProgress, filterMode))
        }
    }
    var currentIndex by remember(filterMode) { mutableIntStateOf(0) }
    var isFlipped by remember(filterMode, currentIndex) { mutableStateOf(false) }
    var masteredCount by remember(filterMode) { mutableIntStateOf(0) }

    val safeIndex = if (deck.isEmpty()) 0 else currentIndex.coerceIn(0, deck.lastIndex)
    val currentCard = deck.getOrNull(safeIndex)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "স্মার্ট ফ্ল্যাশকার্ড ও স্পেসড রিভিশন",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "কঠিন পড়া বা গণিতের দুর্বল MCQ কার্ডগুলো 'আবার মনে করান' চাপলে কয়েকটি কার্ড পর ফিরে আসবে!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterMode == "ALL",
                            onClick = { filterMode = "ALL" },
                            label = { Text("মিশ্র ডেক") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterMode == "MATH_WEAK",
                            onClick = { filterMode = "MATH_WEAK" },
                            label = { Text("দুর্বল গণিত রিভিশন") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterMode == "CONCEPTS",
                            onClick = { filterMode = "CONCEPTS" },
                            label = { Text("বিজ্ঞান ও বোর্ড সংজ্ঞা") },
                        )
                    }
                }
                if (deck.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { ((masteredCount.toFloat() / deck.size.toFloat()).coerceIn(0f, 1f)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "কার্ড ${safeIndex + 1} / ${deck.size} • আয়ত্ত হয়েছে: $masteredCount টি",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        if (currentCard != null) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isFlipped) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp)
                    .clickable { isFlipped = !isFlipped }
                    .testTag("flashcard_card"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = currentCard.subjectBn,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val txt = if (isFlipped) currentCard.backAnswerBn else currentCard.frontQuestionBn
                                    if (isSpeaking) onStopSpeaking() else onSpeakText(txt)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                    contentDescription = "কার্ড শুনুন",
                                )
                            }
                            IconButton(onClick = { isFlipped = !isFlipped }) {
                                Icon(Icons.Default.Flip, contentDescription = "কার্ড উল্টান")
                            }
                        }
                    }

                    if (!isFlipped) {
                        Text(
                            text = "প্রশ্ন (উত্তর দেখতে কার্ডে ট্যাপ করুন):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = currentCard.frontQuestionBn,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    } else {
                        Text(
                            text = "উত্তর ও সূত্র:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            text = currentCard.backAnswerBn,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "💡 ${currentCard.tipBn}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        // Spaced repetition: re-insert card 2 positions ahead
                        if (deck.size > 1) {
                            val removed = deck.removeAt(safeIndex)
                            val reinsertIdx = (safeIndex + 2).coerceAtMost(deck.size)
                            deck.add(reinsertIdx, removed)
                            if (currentIndex >= deck.size) currentIndex = 0
                        }
                        isFlipped = false
                    },
                    modifier = Modifier.weight(1f).testTag("flashcard_repeat_button"),
                ) {
                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("আবার মনে করান")
                }

                Button(
                    onClick = {
                        currentCard.mathQuestionId?.let(onMarkWeakMathSolved)
                        masteredCount += 1
                        if (currentIndex + 1 < deck.size) {
                            currentIndex += 1
                        } else {
                            currentIndex = 0
                        }
                        isFlipped = false
                    },
                    modifier = Modifier.weight(1f).testTag("flashcard_known_button"),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("মনে আছে ✓")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrammarLabSection(
    grammarCoachState: AiTextUiState,
    isSpeaking: Boolean,
    onAskGrammarCoach: (String, String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    var selectedLang by remember { mutableStateOf(GrammarLanguage.ENGLISH_2ND) }
    val topics = remember(selectedLang) {
        GrammarLabCatalog.topics.filter { it.language == selectedLang }
    }
    var selectedTopicId by remember(selectedLang) {
        mutableStateOf(topics.firstOrNull()?.id.orEmpty())
    }
    val activeTopic = topics.firstOrNull { it.id == selectedTopicId } ?: topics.first()

    val quizList = remember(selectedLang) {
        GrammarLabCatalog.quizItems.filter { it.language == selectedLang }
    }
    val chosenMap = remember(selectedLang) { mutableStateMapOf<Int, Int>() }
    var userSentence by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Language Selector & Topic Chips
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "English & বাংলা ২য় পত্র গ্রামার ল্যাব",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GrammarLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = { Text(lang.labelBn) },
                            modifier = Modifier.weight(1f).testTag("grammar_lang_${lang.name}"),
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    topics.forEach { topic ->
                        FilterChip(
                            selected = activeTopic.id == topic.id,
                            onClick = { selectedTopicId = topic.id },
                            label = { Text(topic.titleBn) },
                        )
                    }
                }
            }
        }

        // Golden Rules Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "📌 ${activeTopic.titleBn} — বোর্ডের মূল নিয়ম",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                activeTopic.rulesBn.forEachIndexed { idx, rule ->
                    Text("${idx + 1}. $rule", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.size(4.dp))
                Text("উদাহরণ:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                activeTopic.examplesBn.forEach { ex ->
                    Text("• $ex", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Interactive AI Grammar Checker
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI ব্যাকরণ যাচাই ও সমাধান", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = userSentence,
                    onValueChange = { userSentence = it },
                    label = {
                        Text(
                            if (selectedLang == GrammarLanguage.ENGLISH_2ND) {
                                "বাক্য বা প্রশ্ন লিখুন (যেমন: He go to school yesterday)"
                            } else {
                                "শব্দ বা বাক্য লিখুন (যেমন: 'নিরবধি' সন্ধি বা কারক)"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("grammar_ai_input"),
                )
                Button(
                    onClick = {
                        onAskGrammarCoach(
                            selectedLang.labelBn,
                            activeTopic.titleBn,
                            userSentence.ifBlank { activeTopic.examplesBn.firstOrNull() ?: activeTopic.titleBn },
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("grammar_ai_check_button"),
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("AI দিয়ে ভুল ধরুন ও নিয়ম জানুন")
                }

                when (grammarCoachState) {
                    is AiTextUiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is AiTextUiState.Streaming, is AiTextUiState.Success -> {
                        val txt = if (grammarCoachState is AiTextUiState.Streaming) grammarCoachState.text
                        else (grammarCoachState as AiTextUiState.Success).text
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("শিক্ষা গুরুর গ্রামার বিশ্লেষণ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { if (isSpeaking) onStopSpeaking() else onSpeakText(txt) }) {
                                        Icon(if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp, contentDescription = "শুনুন")
                                    }
                                }
                                Text(txt, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    is AiTextUiState.Error -> {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(grammarCoachState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
                        }
                    }
                    is AiTextUiState.Idle -> Unit
                }
            }
        }

        // Interactive Board MCQ Quiz
        val correctCount = quizList.count { chosenMap[it.id] == it.correctIndex }
        Text(
            text = "বোর্ড MCQ প্র্যাকটিস ($correctCount / ${quizList.size} সঠিক)",
            style = MaterialTheme.typography.titleMedium,
        )

        quizList.forEach { item ->
            val selectedOpt = chosenMap[item.id]
            val isCorrect = selectedOpt != null && selectedOpt == item.correctIndex
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        selectedOpt == null -> MaterialTheme.colorScheme.surface
                        isCorrect -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    }
                ),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = item.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    item.options.forEachIndexed { oIdx, opt ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            RadioButton(
                                selected = selectedOpt == oIdx,
                                onClick = { chosenMap[item.id] = oIdx },
                            )
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selectedOpt != null && oIdx == item.correctIndex) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    AnimatedVisibility(visible = selectedOpt != null) {
                        Text(
                            text = "💡 ${item.ruleHintBn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
