package site.hammerlimbo.zerobars.core.triage

import kotlinx.serialization.Serializable
import site.hammerlimbo.zerobars.core.design.Urgency

/**
 * The triage tree is data, transcribed from a named first-aid source (assets/triage/tree.json). Every line a person
 * reads as an instruction is quoted from the source; the model never writes first-aid text. Code decides urgency.
 */
@Serializable
data class TriageTree(val source: Source, val situations: List<Situation>, val nodes: List<Node>) {
    fun node(id: String): Node = nodes.first { it.id == id }
    fun situation(id: String): Situation? = situations.firstOrNull { it.id == id }
}

@Serializable
data class Source(val title: String, val publisher: String, val year: Int, val url: String, val short: String)

@Serializable
data class Situation(
    val id: String,
    val title: String,
    /** Plain words people use, for the keyword matcher (the fallback when there is no on-device model). */
    val keywords: List<String>,
    val start: String,
)

@Serializable
data class Option(val label: String, val next: String)

@Serializable
data class Node(
    val id: String,
    /** "question" or "outcome". */
    val kind: String,
    /** The least urgency this point in the tree can show. Urgency on a path is the highest floor seen so far. */
    val urgency: String,
    val question: String = "",
    val options: List<Option> = emptyList(),
    /** Always on screen at this point: when to call emergency services, quoted from the source. */
    val callIf: String = "",
    val verdict: String = "",
    val doNow: List<String> = emptyList(),
    val getHelpIf: List<String> = emptyList(),
    val doNot: List<String> = emptyList(),
    /** True when the outcome tells the person to call emergency services now. */
    val callNow: Boolean = false,
    /** Words for the SOS draft ("ankle, can't walk"); short and factual. */
    val sosCondition: String = "",
    /** SOS condition tags this outcome implies (Can't walk, Awake, Bleeding, Very cold). */
    val conditions: List<String> = emptyList(),
) {
    val level: Urgency get() = Urgency.valueOf(urgency)
}

/** A walk through the tree. Urgency only ever rises: the highest floor of any node visited. */
data class TriagePath(val situation: Situation, val visited: List<String>, val answers: List<String>, val urgency: Urgency) {
    fun current(tree: TriageTree): Node = tree.node(visited.last())

    fun choose(tree: TriageTree, option: Option): TriagePath {
        val next = tree.node(option.next)
        val u = maxOf(urgency, next.level, compareBy { it.steps })
        return copy(visited = visited + next.id, answers = answers + option.label, urgency = u)
    }

    fun back(tree: TriageTree): TriagePath? {
        if (visited.size <= 1) return null
        val v = visited.dropLast(1)
        return TriagePath(situation, v, answers.dropLast(1), v.map { tree.node(it).level }.maxBy { it.steps })
    }

    companion object {
        fun start(tree: TriageTree, s: Situation): TriagePath {
            val n = tree.node(s.start)
            return TriagePath(s, listOf(n.id), emptyList(), n.level)
        }
    }
}

/** Loads the tree once from assets. */
object TriageTreeLoader {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    @Volatile private var cached: TriageTree? = null
    fun load(context: android.content.Context): TriageTree = cached ?: context.assets.open("triage/tree.json").bufferedReader().use {
        json.decodeFromString(TriageTree.serializer(), it.readText())
    }.also { cached = it }
}
