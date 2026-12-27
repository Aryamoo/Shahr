package com.example.domain

import com.example.data.model.EventLogRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DatasetExportFilter(
    val roleFilter: String = "all",
    val eventTypePrefix: String = "",
    val sinceMs: Long = 0L,
    val untilMs: Long = Long.MAX_VALUE
)

object DatasetExporter {

    private const val DEFAULT_SALT = "shahryar_ml_privacy_salt_v1"

    fun anonymizeToken(rawId: String, salt: String = DEFAULT_SALT): String {
        if (rawId.isBlank() || rawId == "system") return rawId.ifBlank { "anon_none" }
        val hash = EconomyValidator.sha256Hex("$salt::$rawId")
        return "anon_${hash.take(16)}"
    }

    fun filterEvents(
        events: List<EventLogRecord>,
        filter: DatasetExportFilter
    ): List<EventLogRecord> = events.filter { ev ->
        val roleOk = filter.roleFilter == "all" || ev.actorRole == filter.roleFilter
        val typeOk = filter.eventTypePrefix.isBlank() || ev.eventType.startsWith(filter.eventTypePrefix.trim())
        val tsMs = ev.occurredAt?.toDate()?.time ?: 0L
        val timeOk = (filter.sinceMs <= 0L || tsMs >= filter.sinceMs) &&
            (filter.untilMs == Long.MAX_VALUE || tsMs <= filter.untilMs)
        roleOk && typeOk && timeOk
    }

    private fun isoUtc(ms: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(ms))
    }

    private fun jsonEscape(value: String): String = buildString {
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    private fun mapToJson(map: Map<String, Any>, salt: String): String {
        val piiKeys = setOf("email", "fullName", "displayName", "ownerName", "targetName", "senderName", "requesterName", "winnerName", "ip", "deviceId")
        val sanitized = map.entries
            .filter { it.key !in piiKeys }
            .sortedBy { it.key }
            .joinToString(",") { (k, v) ->
                val safeKey = jsonEscape(k)
                val safeVal = when {
                    k.endsWith("UserId") || k == "userId" || k == "ownerId" || k == "actorId" ->
                        "\"${jsonEscape(anonymizeToken(v.toString(), salt))}\""
                    v is Number || v is Boolean -> v.toString()
                    else -> "\"${jsonEscape(v.toString())}\""
                }
                "\"$safeKey\":$safeVal"
            }
        return "{$sanitized}"
    }

    private fun sanitizeDeviceInfo(raw: String): String {
        // Retain only coarse OS/API class, strip build fingerprint/model serial details
        val apiMatch = Regex("API\\s?\\d+").find(raw)?.value ?: "API_UNKNOWN"
        return "Android/$apiMatch"
    }

    fun toAnonymizedRowMap(
        ev: EventLogRecord,
        salt: String = DEFAULT_SALT
    ): LinkedHashMap<String, String> {
        val occurredMs = ev.occurredAt?.toDate()?.time ?: System.currentTimeMillis()
        val coinsGain = ((ev.rewards["coins"] as? Number)?.toLong() ?: 0L) -
            ((ev.cost["coins"] as? Number)?.toLong() ?: 0L)
        val scoreGain = ((ev.rewards["score"] as? Number)?.toLong() ?: 0L) -
            ((ev.cost["score"] as? Number)?.toLong() ?: 0L)
        val xpGain = (ev.rewards["xp"] as? Number)?.toLong() ?: 0L
        val safeEntityId = if (ev.entityType == "user" || ev.entityType == "punishment") {
            anonymizeToken(ev.entityId, salt)
        } else {
            ev.entityId
        }
        return linkedMapOf(
            "event_id" to ev.eventId,
            "event_type" to ev.eventType,
            "occurred_at_utc" to isoUtc(occurredMs),
            "occurred_at_ms" to occurredMs.toString(),
            "actor_token" to anonymizeToken(ev.actorId, salt),
            "actor_role" to ev.actorRole,
            "village_token" to anonymizeToken(ev.villageId, salt),
            "entity_type" to ev.entityType,
            "entity_id" to safeEntityId,
            "action" to ev.action,
            "outcome" to ev.outcome,
            "outcome_reason" to ev.outcomeReason,
            "semantic_label" to ev.semanticLabel,
            "reward_signal" to "%.4f".format(Locale.US, ev.rewardSignal),
            "net_coins_delta" to coinsGain.toString(),
            "net_score_delta" to scoreGain.toString(),
            "xp_delta" to xpGain.toString(),
            "session_token" to anonymizeToken(ev.sessionId, salt),
            "device_class" to sanitizeDeviceInfo(ev.deviceInfo),
            "correlation_id" to ev.correlationId,
            "causation_id" to ev.causationId,
            "schema_version" to ev.schemaVersion,
            "source" to ev.source,
            "action_params_json" to mapToJson(ev.actionParams, salt),
            "state_before_json" to mapToJson(ev.stateBefore, salt),
            "state_after_json" to mapToJson(ev.stateAfter, salt),
            "context_json" to mapToJson(ev.context, salt),
            "rewards_json" to mapToJson(ev.rewards, salt),
            "cost_json" to mapToJson(ev.cost, salt)
        )
    }

    fun exportJsonl(
        events: List<EventLogRecord>,
        filter: DatasetExportFilter = DatasetExportFilter(),
        salt: String = DEFAULT_SALT
    ): Pair<String, Int> {
        val filtered = filterEvents(events, filter)
        val lines = filtered.map { ev ->
            val row = toAnonymizedRowMap(ev, salt)
            val jsonObj = row.entries.joinToString(",") { (k, v) ->
                when (k) {
                    "action_params_json", "state_before_json", "state_after_json",
                    "context_json", "rewards_json", "cost_json" ->
                        "\"${k.removeSuffix("_json")}\":$v"
                    "occurred_at_ms", "net_coins_delta", "net_score_delta", "xp_delta", "reward_signal" ->
                        "\"$k\":$v"
                    else -> "\"$k\":\"${jsonEscape(v)}\""
                }
            }
            "{$jsonObj}"
        }
        return lines.joinToString("\n") to filtered.size
    }

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    fun exportCsv(
        events: List<EventLogRecord>,
        filter: DatasetExportFilter = DatasetExportFilter(),
        salt: String = DEFAULT_SALT
    ): Pair<String, Int> {
        val filtered = filterEvents(events, filter)
        val headers = listOf(
            "event_id", "event_type", "occurred_at_utc", "occurred_at_ms",
            "actor_token", "actor_role", "village_token", "entity_type", "entity_id",
            "action", "outcome", "outcome_reason", "semantic_label", "reward_signal",
            "net_coins_delta", "net_score_delta", "xp_delta", "session_token",
            "device_class", "correlation_id", "causation_id", "schema_version", "source",
            "action_params_json", "state_before_json", "state_after_json",
            "context_json", "rewards_json", "cost_json"
        )
        val sb = StringBuilder()
        // UTF-8 BOM for Persian readability in Excel
        sb.append('\uFEFF')
        sb.append(headers.joinToString(",")).append('\n')
        for (ev in filtered) {
            val row = toAnonymizedRowMap(ev, salt)
            sb.append(headers.joinToString(",") { h -> csvEscape(row[h].orEmpty()) }).append('\n')
        }
        return sb.toString() to filtered.size
    }
}
