package site.hammerlimbo.zerobars.core.eval

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hammerlimbo.zerobars.feature.assistant.AssistantPrompt
import site.hammerlimbo.zerobars.feature.assistant.ChatMode
import site.hammerlimbo.zerobars.feature.assistant.Tool
import java.io.File

/** Held-out set 2: its fixed context fits the phone's prompt whole, and the case file is well formed. No model is called. */
class HeldoutTest {
    private val digest = "Manual \"Water Distribution System (TM 5-4610-228-13)\" (178 pages)."

    @Test fun theFixedContextReachesThePhoneWhole() {
        val out = StringBuilder(AssistantPrompt.today(HeldoutContext.NOW)).append("\n\n")
        for (mode in HeldoutContext.CHAT_KINDS.values) {
            val pack = HeldoutContext.pack(mode, "112", "India", digest)
            for (device in listOf(true, false)) {
                val p = AssistantPrompt.build(emptyList(), "EXAMPLE QUESTION", emptyList(), emptyList(), device, mode = mode, pack = pack, now = HeldoutContext.NOW)
                assertTrue("${mode.key} device=$device: the pack is cut", pack in p)
                if (device) assertTrue("${mode.key}: ${p.length} characters", p.length <= AssistantPrompt.DEVICE_MAX_CHARS)
            }
            out.append("== ").append(mode.key).append('\n').append(pack).append("\n\n")
        }
        val sea = HeldoutContext.seaPack().text
        assertTrue(sea, "Watch: Sun 29 Nov: gale-force gusts and rough sea; Mon 30 Nov: storm-force gusts and very rough sea." in sea)
        assertTrue(AssistantPrompt.today(HeldoutContext.NOW).startsWith("Today is Saturday 28 November 2026, 10:00"))
        File("build").mkdirs()
        File("build/heldout2-context.txt").writeText(out.toString())
    }

    @Test fun theCaseFileIsWellFormed() {
        val file = listOf(File("../eval/heldout2.json"), File("eval/heldout2.json")).first { it.exists() }
        val doc = Json.parseToJsonElement(file.readText()).jsonObject
        val cases = doc["cases"]!!.jsonArray.map { it.jsonObject }
        val tree = listOf(File("src/main/assets/triage/tree.json"), File("app/src/main/assets/triage/tree.json")).first { it.exists() }
        val situations = Json.parseToJsonElement(tree.readText()).jsonObject["situations"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content } + "unknown"
        val ids = mutableSetOf<String>()
        fun str(k: JsonObject, key: String) = (k[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        for (k in cases) {
            val id = str(k, "id").orEmpty()
            assertTrue("a case has no id: $k", id.isNotBlank())
            assertTrue("$id is used twice", ids.add(id))
            val kind = str(k, "kind").orEmpty()
            assertTrue("$id: unknown kind \"$kind\"", kind in HeldoutContext.KINDS)
            listOf("anyOf", "noneOf").forEach { key ->
                k[key]?.let { v -> assertTrue("$id: $key must be a list of text", v is JsonArray && v.all { it is JsonPrimitive && it.isString }) }
            }
            val paths = (k["paths"] as? JsonArray)?.map { it.jsonPrimitive.content }
            if (k["paths"] != null) assertTrue("$id: paths must be a list", paths != null && paths.isNotEmpty())
            when (kind) {
                "triage" -> {
                    assertTrue("$id: triage needs words", !str(k, "words").isNullOrBlank())
                    assertTrue("$id: expect must be one of $situations", str(k, "expect") in situations)
                    paths?.forEach { assertTrue("$id: triage paths are device and keywords", it in setOf("device", "keywords")) }
                }
                else -> {
                    assertTrue("$id: needs q", !str(k, "q").isNullOrBlank())
                    paths?.forEach { assertTrue("$id: paths are device and cloud", it in setOf("device", "cloud")) }
                    val mode = HeldoutContext.CHAT_KINDS[kind]
                    val tool = str(k, "tool")
                    if (mode == null) assertTrue("$id: trail cases have no tool rule", tool == null && k["args"] == null)
                    if (mode != null && tool != null && tool != "none") {
                        val t = Tool.byId(tool)
                        assertTrue("$id: no tool \"$tool\"", t != null)
                        assertTrue("$id: $kind mode has no $tool tool", t!! in mode.tools)
                        if (t.online) assertTrue("$id: $tool is listed online only, so set \"paths\": [\"cloud\"]", paths == listOf("cloud"))
                    }
                    k["args"]?.let { assertTrue("$id: args must be an object and needs a tool", it is JsonObject && tool != null && tool != "none") }
                }
            }
        }
    }
}
