package ir.freemovie.tv.ui.player.interactive

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

enum class ChoiceLanguage(val code: String) {
    PERSIAN("fa"),
    ENGLISH("en"),
}

data class BandersnatchSegment(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val defaultNext: String? = null,
)

data class BandersnatchChoice(
    val id: String?,
    val segmentId: String?,
    val segmentGroup: String?,
    val textEn: String,
    val textFa: String,
    val stateUpdates: Map<String, JsonElement> = emptyMap(),
) {
    fun label(lang: ChoiceLanguage): String =
        if (lang == ChoiceLanguage.PERSIAN && textFa.isNotBlank()) textFa else textEn
}

data class BandersnatchMoment(
    val segmentId: String,
    val index: Int,
    val type: String,
    val startMs: Long,
    val endMs: Long,
    val defaultChoiceIndex: Int,
    val disableImmediateTransition: Boolean,
    val caption: String?,
    val precondition: JsonElement?,
    val choices: List<BandersnatchChoice>,
    val stateUpdates: Map<String, JsonElement> = emptyMap(),
) {
    val isPhoneKeypad: Boolean get() = type == PHONE_SCENE_TYPE
    val momentKey: String get() = "$segmentId/$index"

    companion object {
        const val PHONE_SCENE_TYPE = "scene:cs_bs_phone"
        const val CORRECT_PHONE_CODE = "20541"
    }
}

/**
 * Pure Kotlin interactive branching engine for Black Mirror: Bandersnatch (TMDB ID 569547).
 * Uses a safe recursive AST evaluator for preconditions (no dynamic eval).
 */
class BandersnatchEngine private constructor(
    val initialSegment: String,
    val expectedDurationMs: Long,
    private val initialState: Map<String, JsonElement>,
    private val preconditions: Map<String, JsonElement>,
    private val segmentGroups: Map<String, List<JsonElement>>,
    val segments: Map<String, BandersnatchSegment>,
    private val momentsBySegment: Map<String, List<BandersnatchMoment>>,
) {
    private val state: MutableMap<String, JsonElement> = initialState.toMutableMap()
    private val historyStack: MutableList<String> = mutableListOf()

    val visitedHistory: List<String> get() = historyStack.toList()

    fun reset() {
        state.clear()
        state.putAll(initialState)
        historyStack.clear()
    }

    fun getSegmentId(positionMs: Long): String? {
        for ((id, seg) in segments) {
            if (positionMs >= seg.startMs && (seg.endMs <= 0L || positionMs < seg.endMs)) {
                return id
            }
        }
        return null
    }

    fun getSegmentStartMs(segmentId: String): Long =
        segments[segmentId]?.startMs ?: 0L

    fun getActiveMoment(segmentId: String?, positionMs: Long): BandersnatchMoment? {
        if (segmentId == null) return null
        val list = momentsBySegment[segmentId] ?: return null
        return list.firstOrNull { m ->
            positionMs >= m.startMs &&
                positionMs < m.endMs &&
                evalPrecondition(m.precondition).asTruthy()
        }
    }

    fun recordVisit(segmentId: String?) {
        if (segmentId.isNullOrBlank()) return
        if (historyStack.lastOrNull() != segmentId) {
            historyStack.add(segmentId)
            if (historyStack.size > MAX_HISTORY_SIZE) {
                historyStack.removeAt(0)
            }
        }
    }

    fun applyMomentImpression(moment: BandersnatchMoment) {
        if (moment.stateUpdates.isNotEmpty()) {
            state.putAll(moment.stateUpdates)
        }
    }

    fun applyChoice(choice: BandersnatchChoice): String? {
        if (choice.stateUpdates.isNotEmpty()) {
            state.putAll(choice.stateUpdates)
        }
        return choice.segmentId ?: choice.segmentGroup?.let(::resolveSegmentGroup)
    }

    fun resolveNextSegment(fromSegmentId: String?, pendingChoice: BandersnatchChoice? = null): String? {
        if (pendingChoice != null) {
            val fromChoice = applyChoice(pendingChoice)
            if (fromChoice != null) return fromChoice
        }
        if (fromSegmentId != null && segmentGroups.containsKey(fromSegmentId)) {
            val fromGroup = resolveSegmentGroup(fromSegmentId)
            if (fromGroup != null) return fromGroup
        }
        return fromSegmentId?.let { segments[it]?.defaultNext }
    }

    fun resolvePhoneChoice(moment: BandersnatchMoment, digits: String): BandersnatchChoice? {
        val index = if (digits == BandersnatchMoment.CORRECT_PHONE_CODE) 0 else 1
        return moment.choices.getOrNull(index) ?: moment.choices.firstOrNull()
    }

    fun findNextChoiceTimestampMs(segmentId: String?, positionMs: Long): Long? {
        if (segmentId == null) return null
        return momentsBySegment[segmentId]
            ?.filter { it.startMs > positionMs && evalPrecondition(it.precondition).asTruthy() }
            ?.minOfOrNull { it.startMs }
    }

    fun findPreviousChoiceTimestampMs(segmentId: String?, positionMs: Long): Long? {
        if (segmentId == null) return null
        return momentsBySegment[segmentId]
            ?.filter { it.endMs < positionMs && evalPrecondition(it.precondition).asTruthy() }
            ?.maxOfOrNull { it.startMs }
    }

    fun resolveSegmentGroup(groupId: String): String? {
        val entries = segmentGroups[groupId] ?: return null
        for (entry in entries) {
            when (entry) {
                is JsonObject -> {
                    val pre = entry["precondition"]?.jsonPrimitiveOrNull()?.content
                    if (pre != null && !checkPrecondition(pre)) continue
                    val nestedGroup = entry["segmentGroup"]?.jsonPrimitiveOrNull()?.content
                    if (nestedGroup != null) {
                        val resolved = resolveSegmentGroup(nestedGroup)
                        if (resolved != null) return resolved
                    }
                    val seg = entry["segment"]?.jsonPrimitiveOrNull()?.content
                    if (seg != null) return seg
                }
                is JsonPrimitive -> {
                    val id = entry.content
                    if (checkPrecondition(id)) return id
                }
                else -> Unit
            }
        }
        return null
    }

    fun checkPrecondition(preconditionId: String): Boolean {
        val expr = preconditions[preconditionId] ?: return true
        return evalPrecondition(expr).asTruthy()
    }

    fun evalPrecondition(expr: JsonElement?): Any? {
        if (expr == null || expr is JsonNull) return true
        if (expr is JsonPrimitive) {
            return expr.booleanOrNull ?: expr.content
        }
        if (expr !is JsonArray || expr.isEmpty()) return true
        val op = expr[0].jsonPrimitiveOrNull()?.content ?: return true
        return when (op) {
            "persistentState" -> {
                val key = expr.getOrNull(1)?.jsonPrimitiveOrNull()?.content ?: return null
                unwrapJsonPrimitive(state[key])
            }
            "not" -> !evalPrecondition(expr.getOrNull(1)).asTruthy()
            "and" -> expr.drop(1).all { evalPrecondition(it).asTruthy() }
            "or" -> expr.drop(1).any { evalPrecondition(it).asTruthy() }
            "eql" -> {
                if (expr.size != 3) false
                else {
                    val lhs = evalPrecondition(expr[1])
                    val rhs = evalPrecondition(expr[2])
                    lhs == rhs || lhs?.toString() == rhs?.toString()
                }
            }
            else -> true
        }
    }

    private fun unwrapJsonPrimitive(el: JsonElement?): Any? {
        if (el == null || el is JsonNull) return null
        if (el is JsonPrimitive) {
            return el.booleanOrNull ?: el.longOrNull ?: el.content
        }
        return el.toString()
    }

    private fun Any?.asTruthy(): Boolean = when (this) {
        null -> false
        is Boolean -> this
        is Number -> this.toDouble() != 0.0
        is String -> this.isNotEmpty() && this != "false"
        else -> true
    }

    companion object {
        const val BANDERSNATCH_TMDB_ID = 569547
        const val ASSET_FILE_NAME = "bandersnatch_graph.json"
        const val EXPECTED_DURATION_TOLERANCE_MS = 180_000L
        private const val MAX_HISTORY_SIZE = 60

        fun isBandersnatch(tmdbId: Int): Boolean = tmdbId == BANDERSNATCH_TMDB_ID

        fun fromJson(rawJson: String): BandersnatchEngine {
            val root = Json.parseToJsonElement(rawJson).jsonObject
            val initialSegment = root["initialSegment"]?.jsonPrimitive?.content ?: "1A"
            val expectedDurationMs = root["expectedDurationMs"]?.jsonPrimitive?.longOrNull ?: 18_734_000L

            val stateHistory = root["stateHistory"]?.jsonObject?.toMap() ?: emptyMap()
            val preconditions = root["preconditions"]?.jsonObject?.toMap() ?: emptyMap()
            val segmentGroups = root["segmentGroups"]?.jsonObject?.mapValues { (_, v) ->
                (v as? JsonArray)?.toList() ?: emptyList()
            } ?: emptyMap()

            val segments = root["segments"]?.jsonObject?.mapValues { (id, v) ->
                val obj = v.jsonObject
                BandersnatchSegment(
                    id = id,
                    startMs = obj["startMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    endMs = obj["endMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    defaultNext = obj["defaultNext"]?.jsonPrimitiveOrNull()?.content,
                )
            } ?: emptyMap()

            val momentsBySegment = root["moments"]?.jsonObject?.mapValues { (segId, v) ->
                v.jsonArray.mapIndexed { idx, el ->
                    val m = el.jsonObject
                    val choices = m["choices"]?.jsonArray?.map { chEl ->
                        val ch = chEl.jsonObject
                        BandersnatchChoice(
                            id = ch["id"]?.jsonPrimitiveOrNull()?.content,
                            segmentId = ch["segmentId"]?.jsonPrimitiveOrNull()?.content,
                            segmentGroup = ch["sg"]?.jsonPrimitiveOrNull()?.content,
                            textEn = ch["en"]?.jsonPrimitiveOrNull()?.content.orEmpty(),
                            textFa = ch["fa"]?.jsonPrimitiveOrNull()?.content.orEmpty(),
                            stateUpdates = ch["set"]?.jsonObject?.toMap() ?: emptyMap(),
                        )
                    } ?: emptyList()
                    BandersnatchMoment(
                        segmentId = segId,
                        index = idx,
                        type = m["type"]?.jsonPrimitiveOrNull()?.content.orEmpty(),
                        startMs = m["startMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                        endMs = m["endMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                        defaultChoiceIndex = m["defaultChoiceIndex"]?.jsonPrimitive?.intOrNull ?: 0,
                        disableImmediateTransition = m["disableImmediateTransition"]?.jsonPrimitive?.booleanOrNull ?: false,
                        caption = m["caption"]?.jsonPrimitiveOrNull()?.content,
                        precondition = m["precondition"],
                        choices = choices,
                        stateUpdates = m["set"]?.jsonObject?.toMap() ?: emptyMap(),
                    )
                }
            } ?: emptyMap()

            return BandersnatchEngine(
                initialSegment = initialSegment,
                expectedDurationMs = expectedDurationMs,
                initialState = stateHistory,
                preconditions = preconditions,
                segmentGroups = segmentGroups,
                segments = segments,
                momentsBySegment = momentsBySegment,
            )
        }

        private fun JsonElement.jsonPrimitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive
    }
}
