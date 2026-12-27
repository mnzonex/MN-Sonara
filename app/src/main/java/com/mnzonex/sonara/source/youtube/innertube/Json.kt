package com.mnzonex.sonara.source.youtube.innertube
/*
 * Adapted from Hidara for Android by NiMAA (FlinnZee):
 * Upstream project by NiMAA (FlinnZee): https://github.com/FlinnZee/hidara-android
 * Source snapshot: https://github.com/Shan-droid770/hidara-android/tree/fe91906652371a09a988582a0d86f496f0b85e19
 * Modified for MN Sonara by MN ZONEX Dev, 2026-12-14.
 * Sonara modifications copyright (C) 2026 MN ZONEX Dev.
 * Licensed under GPL-3.0-only; see the repository LICENSE and THIRD_PARTY_NOTICES.md.
 */


import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * Small helpers for walking YouTube Music's deeply nested responses without a
 * schema. Every step is optional: a missing key gives null, never a crash,
 * because the shapes change without notice.
 */

/** Follow keys (String) and indexes (Int); null as soon as one is missing. */
fun JsonElement?.at(vararg path: Any): JsonElement? {
    var node: JsonElement? = this
    for (step in path) {
        node = when {
            node is JsonObject && step is String -> node[step]
            node is JsonArray && step is Int -> node.getOrNull(step)
            else -> null
        } ?: return null
    }
    return node
}

val JsonElement?.obj: JsonObject? get() = this as? JsonObject
val JsonElement?.arr: JsonArray? get() = this as? JsonArray
val JsonElement?.str: String? get() = (this as? JsonPrimitive)?.contentOrNull

/** Text from either `{runs: [{text}]}` or `{simpleText}`. */
val JsonElement?.text: String?
    get() {
        val runs = at("runs").arr
        if (runs != null) return runs.joinToString("") { it.at("text").str.orEmpty() }.ifBlank { null }
        return at("simpleText").str
    }

/** The first object anywhere below this node that has [key], depth first. */
fun JsonElement?.find(key: String): JsonElement? {
    when (this) {
        is JsonObject -> {
            this[key]?.let { return it }
            for (value in values) value.find(key)?.let { return it }
        }
        is JsonArray -> for (value in this) value.find(key)?.let { return it }
        else -> Unit
    }
    return null
}

/** Every value stored under [key] anywhere below this node, in document order. */
fun JsonElement?.findAll(key: String, into: MutableList<JsonElement> = mutableListOf()): List<JsonElement> {
    when (this) {
        is JsonObject -> for ((k, value) in this) {
            if (k == key) into += value else value.findAll(key, into)
        }
        is JsonArray -> for (value in this) value.findAll(key, into)
        else -> Unit
    }
    return into
}


