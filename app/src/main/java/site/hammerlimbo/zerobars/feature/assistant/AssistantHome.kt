package site.hammerlimbo.zerobars.feature.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.EmptyState
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Home's tab for a chat mode: where answers will come from now, the mode's own panel, a new chat, recent chats and memory. */
@Composable
fun AssistantHome(
    container: AppContainer,
    openChat: (String?) -> Unit,
    openMemory: () -> Unit,
    mode: ChatMode = ChatMode.Assistant,
    openModes: (() -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null,
) {
    val p = LocalZb.current
    val engine = container.assistant
    val all by engine.store.chats.collectAsStateWithLifecycle()
    val chats = all.filter { it.mode == mode.key }
    val memory by engine.store.memory.collectAsStateWithLifecycle()
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val device by container.ai.status.collectAsStateWithLifecycle()
    val choice by container.prefs.assistantModel.collectAsStateWithLifecycle()
    val route = remember(choice, online, device) { engine.route(choice) }
    val scope = rememberCoroutineScope()

    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
        Text(mode.headline, style = MaterialTheme.typography.displaySmall, color = p.ink)
        Spacer(Modifier.height(10.dp))
        Text(mode.intro, style = MaterialTheme.typography.bodyLarge, color = p.ink2)
        Spacer(Modifier.height(14.dp))
        RouteBand(route)
        Spacer(Modifier.height(14.dp))
        // Field work is a chat first; its manuals are optional, so they come after the chat button.
        val extraFirst = mode != ChatMode.Field
        if (extra != null && extraFirst) { extra(); Spacer(Modifier.height(14.dp)) }
        ZbButton(if (mode == ChatMode.Assistant) "New chat" else "New ${mode.title.lowercase()} chat", { openChat(null) }, style = ZbButtonStyle.Primary, icon = R.drawable.ic_edit_square, height = 64.dp)
        if (extra != null && !extraFirst) { Spacer(Modifier.height(22.dp)); extra() }
        // Always point to the other modes (they open from the side menu), with or without earlier chats.
        if (openModes != null) {
            Spacer(Modifier.height(22.dp))
            Surface(
                onClick = openModes, shape = RoundedCornerShape(14.dp), color = p.paper2, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Sym(R.drawable.ic_menu, tint = p.moss)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Try other modes", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Text("Trail, Flight, Disaster and Field work, each with its own tools.", style = MaterialTheme.typography.bodyMedium, color = p.ink2)
                    }
                    Sym(R.drawable.ic_chevron_right, tint = p.ink2)
                }
            }
        }
        if (chats.isNotEmpty()) {
            Text("Recent chats", Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium, color = p.ink)
            Hairline()
            chats.take(8).forEach { c ->
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(onClick = { openChat(c.id) }, color = Color.Transparent, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Column(Modifier.padding(vertical = 10.dp)) {
                            Text(c.title, style = MaterialTheme.typography.bodyLarge, color = p.ink, maxLines = 1)
                            Text(whenText(c.updatedMillis) + " · ${c.messages.size} messages", style = MaterialTheme.typography.bodySmall, color = p.ink2)
                        }
                    }
                    Surface(
                        onClick = { scope.launch { engine.store.deleteChat(c.id) } }, shape = CircleShape, color = Color.Transparent,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Delete chat ${c.title}" },
                    ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_delete, size = 20.dp, tint = p.ink3) } }
                }
                Hairline()
            }
        }
    }
}

/** One line saying where the next answer will come from, in plain words. */
@Composable
fun RouteBand(route: Route) {
    val p = LocalZb.current
    val (icon, words, bg) = when (route) {
        Route.Cloud -> Triple(R.drawable.ic_cloud, "Online now: answers are made online.", p.paper2)
        Route.Device -> Triple(R.drawable.ic_smartphone, "No signal needed: answers are made on this phone.", p.greenTint)
        // Before anything is sent, so not the "your message is kept" wording used after a message.
        is Route.Unavailable -> Triple(
            R.drawable.ic_signal_cellular_off,
            if (route.words == Routing.OFFLINE_NO_DEVICE) "No signal, and on-device AI isn't available on this phone right now: chat answers come once there is signal." else route.words,
            p.modTint,
        )
    }
    Row(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(10.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Sym(icon, size = 20.dp, tint = p.ink)
        Spacer(Modifier.width(10.dp))
        Text(words, style = MaterialTheme.typography.bodyMedium, color = p.ink)
    }
}

private fun whenText(ms: Long): String {
    val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    return if (t.toLocalDate() == LocalDate.now()) "Today " + DateTimeFormatter.ofPattern("HH:mm", Locale.UK).format(t)
    else DateTimeFormatter.ofPattern("d MMM", Locale.UK).format(t)
}

/** Everything the assistant remembers. Kept on this phone; sent with a question only so the answer can use it. */
@Composable
fun MemoryScreen(container: AppContainer, onBack: () -> Unit) {
    val p = LocalZb.current
    val store = container.assistant.store
    val memory by store.memory.collectAsStateWithLifecycle()
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding().imePadding()) {
        ZbTopBar("Memory", online, onBack = onBack, subtitle = "Assistant")
        Hairline()
        Text(
            "The assistant uses these in every chat. They stay on this phone, and go online only inside a question that is answered online.",
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2,
        )
        if (memory.isEmpty()) {
            EmptyState("Nothing remembered yet", "In any chat, say \"Remember that I'm vegetarian\" or \"My name is Sam\". Say \"Forget…\" to remove something.", Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(memory, key = { it.id }) { m ->
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.text, Modifier.weight(1f).padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge, color = p.ink)
                        Surface(
                            onClick = { scope.launch { store.deleteMemory(m.id) } }, shape = CircleShape, color = Color.Transparent,
                            modifier = Modifier.size(48.dp).semantics { contentDescription = "Forget ${m.text}" },
                        ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_delete, size = 20.dp, tint = p.ink3) } }
                    }
                    Hairline(Modifier.padding(horizontal = 20.dp))
                }
                item {
                    TextButton(onClick = { scope.launch { store.clearMemory() } }, modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp)) {
                        Text("Forget everything", color = p.high, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Hairline()
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(MemoryRules.ITEM_MAX) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                placeholder = { Text("Add something to remember") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) scope.launch { store.remember(draft); draft = "" } }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.width(8.dp))
            ZbButton("Add", { if (draft.isNotBlank()) scope.launch { store.remember(draft); draft = "" } }, Modifier.width(96.dp), style = ZbButtonStyle.Line)
        }
    }
}
