package uk.co.kilfeder.damask.podcasts.presentation.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Licensee's `artifacts.json`: each artifact's name, version, and its licences, SPDX ones by name
 * and the rest (the Cast SDK's terms) as the POM gives them. Sorted by name, one row per artifact.
 */
internal fun parseLicences(json: String): List<LicenceUi> =
    Json.parseToJsonElement(json).jsonArray
        .map { it.jsonObject }
        .distinctBy { "${it.text("groupId")}:${it.text("artifactId")}" }
        .map { artifact ->
            val licences = artifact.list("spdxLicenses") + artifact.list("unknownLicenses")
            LicenceUi(
                name = artifact.text("name") ?: artifact.text("artifactId").orEmpty(),
                version = artifact.text("version").orEmpty(),
                licence = licences.mapNotNull { it.text("name") }.distinct().joinToString(),
                url = licences.firstNotNullOfOrNull { it.text("url") }
                    ?: (artifact["scm"] as? JsonObject)?.text("url"),
            )
        }
        .sortedBy { it.name.lowercase() }

private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.content

private fun JsonObject.list(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.map { it.jsonObject }.orEmpty()
