package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UiState
import com.example.data.repository.AiChatTurn
import com.example.ui.components.GlassCard
import com.example.ui.theme.AzurePulse
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue

@Composable
fun BlueAiScreen(
    turns: List<AiChatTurn>,
    streamState: UiState<String>,
    aiEnabled: Boolean,
    onSendPrompt: (String) -> Unit,
    onResetChat: () -> Unit
) {
    var promptInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size, streamState) {
        if (turns.isNotEmpty()) {
            listState.animateScrollToItem(turns.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Header with holographic AI orb avatar
        GlassCard(
            cornerRadius = 0.dp,
            glowBorder = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_blue_ai_avatar),
                    contentDescription = "Blue AI hologram avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("BLUE AI ASSISTANT", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "English • සිංහල • Singlish • Powered by Firebase AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow
                    )
                }
                IconButton(onClick = onResetChat, modifier = Modifier.testTag("reset_blue_ai_button")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset AI conversation")
                }
            }
        }

        if (!aiEnabled) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("Blue AI has been disabled by system administrator.", color = MaterialTheme.colorScheme.error)
            }
            return
        }

        // Quick Prompt Chips
        val quickPrompts = listOf(
            "Translate 'I will meet you at 5 PM' to Sinhala and Singlish",
            "Machan, meeting eka postpone karanna kiyala polite email ekak liyanna",
            "සුභ උදෑසනක්! අද මගේ දවස සැලසුම් කරන්න උදව් කරන්න",
            "Suggest 3 smart group chat icebreakers"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { chipText ->
                AssistChip(
                    onClick = { onSendPrompt(chipText) },
                    label = { Text(chipText.take(36) + if (chipText.length > 36) "..." else "") }
                )
            }
        }

        // Chat Transcript
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(turns) { turn ->
                AiBubble(isUser = turn.isUser, text = turn.text)
            }
            if (streamState is UiState.Loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CyanGlow, strokeWidth = 2.dp)
                        Text("Blue AI is thinking...", style = MaterialTheme.typography.bodyMedium, color = CyanGlow)
                    }
                }
            } else if (streamState is UiState.Success && streamState.data.isNotBlank()) {
                item {
                    AiBubble(isUser = false, text = streamState.data)
                }
            } else if (streamState is UiState.Error) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = streamState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Input bar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    placeholder = { Text("Ask Blue AI in EN / සිංහල / Singlish...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blue_ai_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (promptInput.isNotBlank() && streamState !is UiState.Loading) {
                            onSendPrompt(promptInput)
                            promptInput = ""
                        }
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ElectricBlue)
                        .testTag("blue_ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Blue AI", tint = Color(0xFF001429))
                }
            }
        }
    }
}

@Composable
private fun AiBubble(isUser: Boolean, text: String) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isUser) Brush.linearGradient(listOf(AzurePulse, ElectricBlue))
                    else Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isUser) Color(0xFF001124) else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
