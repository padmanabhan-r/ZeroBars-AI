package site.hammerlimbo.zerobars.feature.assistant

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.ai.Served
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.prefs.Prefs.ModelChoice
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val HHMM = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)


@Composable
fun ChatScreen(
    container: AppContainer,
    chatId: String?,
    onBack: () -> Unit,
    openTriage: () -> Unit,
    openSos: () -> Unit,
    dialEmergency: () -> Unit,
    openMemory: () -> Unit,
    mode: ChatMode = ChatMode.Assistant,
    openGuide: (String) -> Unit = {},
    openStatus: () -> Unit = {},
) {
    val p = LocalZb.current
    val engine = container.assistant
    val id = rememberSaveable { chatId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString() }
    val chats by engine.store.chats.collectAsStateWithLifecycle()
    val chat = chats.firstOrNull { it.id == id }
    val messages = chat?.messages.orEmpty()
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val device by container.ai.status.collectAsStateWithLifecycle()
    val choice by container.prefs.assistantModel.collectAsStateWithLifecycle()
    val route = remember(choice, online, device, messages.size) { engine.route(choice) }

    var progress by remember { mutableStateOf<Progress?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()

    LaunchedEffect(Unit) { container.ai.warmUp() }
    LaunchedEffect(messages.size, progress) { if (messages.isNotEmpty() || progress != null) list.animateScrollToItem(0) }

    // "What's this?": a photo plus whatever is typed, answered on the phone or online like any message.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var photoFile by remember { mutableStateOf<java.io.File?>(null) }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        val f = photoFile
        if (!ok || f == null || progress != null) return@rememberLauncherForActivityResult
        val q = draft; draft = ""; problem = null
        progress = Progress.Thinking(route == Route.Device)
        scope.launch {
            try { engine.sendPhoto(id, f, q, chat?.mode?.let { ChatMode.of(it) } ?: mode) }
            catch (e: Unanswerable) { problem = e.words }
            finally { progress = null }
        }
    }
    fun takePhoto() {
        val dir = java.io.File(ctx.filesDir, "photos").apply { mkdirs() }
        val f = java.io.File(dir, "chat-${System.currentTimeMillis()}.jpg")
        photoFile = f
        runCatching { camera.launch(androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)) }
    }

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || progress != null) return
        draft = ""; problem = null
        progress = Progress.Thinking(route == Route.Device)
        scope.launch {
            try { engine.send(id, t, chat?.mode?.let { ChatMode.of(it) } ?: mode) { progress = it } }
            catch (e: Unanswerable) { problem = e.words }
            finally { progress = null }
        }
    }

    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding().imePadding()) {
        ZbTopBar(
            title = chat?.title ?: "New chat", online = online, onBack = onBack,
            subtitle = (chat?.mode?.let { ChatMode.of(it) } ?: mode).title + " mode", trailing = { ModelPicker(choice, route, online, device, engine) { container.prefs.setAssistantModel(it) } },
        )
        Hairline()
        Box(Modifier.weight(1f)) {
            if (messages.isEmpty() && progress == null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
                    Text(mode.headline, style = MaterialTheme.typography.headlineMedium, color = p.ink)
                    Spacer(Modifier.height(6.dp))
                    Text(mode.intro, style = MaterialTheme.typography.bodyLarge, color = p.ink2)
                    Spacer(Modifier.height(18.dp))
                    mode.starters.forEach { s ->
                        Surface(
                            onClick = { send(s) }, shape = RoundedCornerShape(12.dp), color = p.paper,
                            border = BorderStroke(1.5.dp, p.rule), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 56.dp),
                        ) {
                            Box(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                                Text(s, style = MaterialTheme.typography.bodyLarge, color = p.ink)
                            }
                        }
                    }
                }
            }
            // The list is drawn only once there is something in it: an empty list on top of the starters swallowed their taps.
            if (messages.isNotEmpty() || progress != null || problem != null) LazyColumn(
                state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
            ) {
                problem?.let { w -> item("problem") { Note(w) } }
                progress?.let { pr -> item("progress") { Pending(pr) } }
                items(messages.reversed(), key = { it.id }) { m ->
                    if (m.role == "user") UserTurn(m, openTriage, dialEmergency, container.emergencyNumber)
                    else AssistantTurn(m, openTriage, openSos, openMemory, openGuide, openStatus) { scope.launch { engine.askAgainOnline(id, m.id) } }
                }
            }
        }
        Hairline()
        Row(Modifier.padding(start = 12.dp, end = 20.dp, top = 10.dp, bottom = 10.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = { takePhoto() }, enabled = progress == null, shape = RoundedCornerShape(16.dp), color = p.paper,
                modifier = Modifier.size(56.dp).semantics { contentDescription = "Take a photo and ask about it" },
            ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_photo_camera, tint = if (progress == null) p.ink else p.ink3) } }
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(AssistantPrompt.MESSAGE_MAX) },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                placeholder = { Text(if (route == Route.Device) "Message (on this phone)" else "Message", style = MaterialTheme.typography.bodyLarge) },
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(12.dp), maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(draft) }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.width(8.dp))
            val can = draft.isNotBlank() && progress == null
            Surface(
                onClick = { send(draft) }, enabled = can, shape = RoundedCornerShape(16.dp), color = if (can) p.moss else p.paper2,
                modifier = Modifier.size(56.dp).semantics { contentDescription = "Send" },
            ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_send_fill, tint = if (can) p.onPrimary else p.ink3) } }
        }
    }
}

/** The manual switch with its state read from the app: for the home screen of every chat mode. */
@Composable
fun ModelSwitch(container: site.hammerlimbo.zerobars.AppContainer) {
    val engine = container.assistant
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val device by container.ai.status.collectAsStateWithLifecycle()
    val choice by container.prefs.assistantModel.collectAsStateWithLifecycle()
    val route = remember(choice, online, device) { engine.route(choice) }
    ModelPicker(choice, route, online, device, engine, compact = true) { container.prefs.setAssistantModel(it) }
}

/** The switch's label: where the next answer comes from. [compact] is the home screen's short form, which never crowds the name. */
fun switchLabel(choice: ModelChoice, route: Route, compact: Boolean): String {
    val phone = if (compact) "On phone" else "On this phone"
    return if (choice == ModelChoice.Auto && route !is Route.Unavailable) {
        if (route == Route.Device) phone else "Online"
    } else when (choice) { ModelChoice.Auto -> "Auto"; ModelChoice.Cloud -> "Online"; ModelChoice.Device -> phone }
}

/** Where the next answer will come from, and the manual switch: Auto, Online or On this phone. */
@Composable
private fun ModelPicker(choice: ModelChoice, route: Route, online: Boolean, device: site.hammerlimbo.zerobars.core.ai.DeviceStatus, engine: AssistantEngine, compact: Boolean = false, pick: (ModelChoice) -> Unit) {
    val p = LocalZb.current
    var open by remember { mutableStateOf(false) }
    val where = when (route) { Route.Cloud -> "Online"; Route.Device -> "On this phone"; is Route.Unavailable -> "Unavailable" }
    val icon = when (route) { Route.Cloud -> R.drawable.ic_cloud; Route.Device -> R.drawable.ic_smartphone; else -> R.drawable.ic_signal_cellular_off }
    Box {
        Surface(
            onClick = { open = true }, shape = RoundedCornerShape(10.dp), color = if (route == Route.Device) p.greenTint else p.paper2,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Model: ${choice.name}, answering $where. Change" },
        ) {
            Row(Modifier.padding(start = if (compact) 8.dp else 10.dp, end = if (compact) 4.dp else 6.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Sym(icon, size = 18.dp, tint = if (route == Route.Device) p.forest else p.ink)
                Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                Text(switchLabel(choice, route, compact),
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge, color = p.ink, maxLines = 1, softWrap = false)
                Sym(R.drawable.ic_chevron_right, Modifier.rotate(90f), size = 18.dp, tint = p.ink2)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = p.paper) {
            val cloudBlock = Routing.cloudBlocked(online, engine.budget.hasLeft(), device)
            val deviceBlock = Routing.deviceBlocked(device)
            ModelOption("Auto", "Online with signal, on this phone without. Recommended.", choice == ModelChoice.Auto, null) { pick(ModelChoice.Auto); open = false }
            ModelOption("Online", "Made online. Longer answers, live weather" + (if (Tool.searchEnabled) ", web search." else " and Wikipedia."), choice == ModelChoice.Cloud, cloudBlock) { pick(ModelChoice.Cloud); open = false }
            ModelOption("On this phone", "Made on this phone. Works with no signal, and nothing leaves the phone.", choice == ModelChoice.Device, deviceBlock) { pick(ModelChoice.Device); open = false }
        }
    }
}

@Composable
private fun ModelOption(title: String, body: String, selected: Boolean, blocked: String?, onPick: () -> Unit) {
    val p = LocalZb.current
    DropdownMenuItem(
        enabled = blocked == null || selected,
        onClick = onPick,
        modifier = Modifier.widthIn(min = 280.dp, max = 320.dp),
        text = {
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = if (blocked == null) p.ink else p.ink3)
                    if (selected) { Spacer(Modifier.width(8.dp)); Stamp("Selected") }
                }
                Text(blocked ?: body, style = MaterialTheme.typography.bodySmall, color = if (blocked == null) p.ink2 else p.modInk)
            }
        },
    )
}

@Composable
private fun UserTurn(m: ChatMessage, openTriage: () -> Unit, dial: () -> Unit, number: String) {
    val p = LocalZb.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        if (m.imagePath.isNotBlank()) {
            val thumb = remember(m.imagePath) { site.hammerlimbo.zerobars.core.ai.PhotoCheck.load(java.io.File(m.imagePath), 480)?.asImageBitmap() }
            if (thumb != null) {
                androidx.compose.foundation.Image(
                    thumb, "Your photo",
                    Modifier.size(180.dp).clip(RoundedCornerShape(16.dp)).background(p.paper2),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                Spacer(Modifier.height(6.dp))
            }
        }
        Text(
            m.text,
            Modifier.widthIn(max = 300.dp).background(p.paper2, RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyLarge, color = p.ink,
        )
        if (m.remembered.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sym(R.drawable.ic_psychology, size = 16.dp, tint = p.moss)
                Spacer(Modifier.width(4.dp))
                Text("Saved to memory", style = MaterialTheme.typography.labelMedium, color = p.moss)
            }
        }
        if (HurtWords.matches(m.text)) {
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().background(p.highTint, RoundedCornerShape(12.dp)).padding(14.dp)) {
                Text("Is someone hurt? Triage walks you through first aid step by step, with no signal.", style = MaterialTheme.typography.bodyLarge, color = p.ink)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZbButton("Start triage", openTriage, Modifier.weight(1f), ZbButtonStyle.Alarm, R.drawable.ic_medical_services_fill)
                    ZbButton("Call $number", dial, Modifier.weight(1f), ZbButtonStyle.LineAlarm, R.drawable.ic_call)
                }
            }
        }
    }
}

@Composable
private fun AssistantTurn(m: ChatMessage, openTriage: () -> Unit, openSos: () -> Unit, openMemory: () -> Unit, openGuide: (String) -> Unit, openStatus: () -> Unit, askOnline: () -> Unit) {
    val p = LocalZb.current
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        m.tools.forEach { t -> ToolCard(t, openTriage, openSos, openMemory, openGuide, openStatus) }
        if (m.tools.isNotEmpty()) Spacer(Modifier.height(8.dp))
        RichTextView(m.text, p.ink)
        Spacer(Modifier.height(8.dp))
        val served = runCatching { Served.valueOf(m.served) }.getOrNull()
        val time = HHMM.format(Instant.ofEpochMilli(m.atMillis).atZone(ZoneId.systemDefault()))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stamp(if (served != null) "${served.words} · $time" else "Memory · $time", color = if (served == Served.CLOUD) p.ink2 else p.moss)
            Spacer(Modifier.weight(1f))
            if (served == Served.ON_DEVICE && m.recheckState.isEmpty()) {
                TextButton(onClick = askOnline, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Ask again online", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(700)), color = p.moss)
                }
            }
        }
        when (m.recheckState) {
            "queued" -> Note("Will ask again online when you have signal. You'll get a notification.", dashed = true)
            "done" -> Column(Modifier.padding(top = 10.dp).fillMaxWidth().background(p.greenTint, RoundedCornerShape(12.dp)).padding(14.dp)) {
                Stamp("Re-checked online")
                Spacer(Modifier.height(6.dp))
                RichTextView(m.recheckAnswer, p.ink)
            }
        }
        if (m.tools.any { it.link.startsWith("http") }) {
            m.tools.filter { it.link.startsWith("http") }.forEach { t ->
                TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.link))) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open source: " + (Uri.parse(t.link).host ?: t.link).removePrefix("www."), style = MaterialTheme.typography.bodySmall, color = p.moss)
                }
            }
        }
    }
}

@Composable
private fun ToolCard(t: ToolUse, openTriage: () -> Unit, openSos: () -> Unit, openMemory: () -> Unit, openGuide: (String) -> Unit, openStatus: () -> Unit) {
    val p = LocalZb.current
    when {
        t.link == "triage" -> { ZbButton("Start triage", openTriage, Modifier.fillMaxWidth().padding(bottom = 6.dp), ZbButtonStyle.Alarm, R.drawable.ic_medical_services_fill); return }
        t.link == "sos" -> { ZbButton("Draft an SOS text", openSos, Modifier.fillMaxWidth().padding(bottom = 6.dp), ZbButtonStyle.Line, R.drawable.ic_sms); return }
        t.link == "status" -> { ZbButton("Send an \"I'm safe\" text", openStatus, Modifier.fillMaxWidth().padding(bottom = 6.dp), ZbButtonStyle.Primary, R.drawable.ic_sms); return }
        t.link.startsWith("guide:") -> { ZbButton(t.summary, { openGuide(t.link.removePrefix("guide:")) }, Modifier.fillMaxWidth().padding(bottom = 6.dp), ZbButtonStyle.Line, R.drawable.ic_warning); return }
    }
    val tool = Tool.byId(t.tool)
    val icon = when (tool) {
        Tool.Timer -> R.drawable.ic_schedule; Tool.Time -> R.drawable.ic_schedule; Tool.Sun -> R.drawable.ic_wb_twilight
        Tool.Location -> R.drawable.ic_my_location; Tool.Battery -> R.drawable.ic_battery_3_bar; Tool.Trip -> R.drawable.ic_hiking
        Tool.Weather -> R.drawable.ic_thermostat; Tool.Remember -> R.drawable.ic_psychology; Tool.Flashlight -> R.drawable.ic_emergency
        Tool.Wiki, Tool.Search -> R.drawable.ic_cloud
        Tool.ZoneTime -> R.drawable.ic_schedule; Tool.QueueTask -> R.drawable.ic_flight; Tool.Manual -> R.drawable.ic_engineering
        else -> R.drawable.ic_check_circle
    }
    var showDetail by remember { mutableStateOf(false) }
    if (showDetail) androidx.compose.material3.AlertDialog(
        onDismissRequest = { showDetail = false },
        confirmButton = { TextButton(onClick = { showDetail = false }) { Text("Close", color = p.moss) } },
        title = { Text(if (tool == Tool.Manual) "From the manual" else (tool?.label ?: "Details"), style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(t.detail, Modifier.heightIn(max = 460.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                style = MaterialTheme.typography.bodyMedium, color = p.ink)
        },
        containerColor = p.paper,
    )
    Surface(
        onClick = { if (t.detail.isNotBlank()) showDetail = true else if (tool == Tool.Remember) openMemory() },
        enabled = tool == Tool.Remember || t.detail.isNotBlank(),
        shape = RoundedCornerShape(10.dp), color = p.paper, border = BorderStroke(1.dp, p.rule),
        modifier = Modifier.padding(bottom = 6.dp),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Sym(icon, size = 18.dp, tint = p.moss)
            Spacer(Modifier.width(8.dp))
            Column {
                Text((tool?.label ?: t.tool).uppercase(), style = MaterialTheme.typography.labelSmall, color = p.ink2)
                Text(t.summary, style = MaterialTheme.typography.bodyMedium, color = p.ink, maxLines = 2)
                if (t.detail.isNotBlank()) Text("Tap to read the passages", style = MaterialTheme.typography.labelSmall, color = p.moss)
            }
        }
    }
}

@Composable
private fun Pending(pr: Progress) {
    val p = LocalZb.current
    when (pr) {
        is Progress.Text -> Column(Modifier.fillMaxWidth()) {
            RichTextView(pr.text, p.ink)
            Spacer(Modifier.height(8.dp))
            Stamp("Writing…", color = p.ink2)
        }
        is Progress.Thinking -> Stamp(if (pr.onDevice) "Thinking on this phone…" else "Thinking online…", color = p.ink2)
        is Progress.UsingTool -> Stamp("Using ${pr.label.lowercase()}…", color = p.moss)
    }
}

@Composable
private fun Note(words: String, dashed: Boolean = false) {
    val p = LocalZb.current
    Text(
        words,
        Modifier.padding(top = if (dashed) 10.dp else 0.dp).fillMaxWidth()
            .background(if (dashed) p.paper2 else p.modTint, RoundedCornerShape(10.dp)).padding(12.dp),
        style = MaterialTheme.typography.bodyMedium, color = p.ink,
    )
}
