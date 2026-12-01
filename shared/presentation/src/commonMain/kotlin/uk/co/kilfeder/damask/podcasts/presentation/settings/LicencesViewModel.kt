package uk.co.kilfeder.damask.podcasts.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/** One library the app ships: "Coil", "3.3.0", "Apache License 2.0", where to read the licence. */
data class LicenceUi(val name: String, val version: String, val licence: String, val url: String?)

/** [libraries] is empty where the build carries no list (iOS, for now). */
data class LicencesUiState(val loading: Boolean = true, val libraries: List<LicenceUi> = emptyList())

/** The open-source licences screen: the list Licensee checked when this build was made. */
class LicencesViewModel internal constructor(private val graph: AppGraph) : ViewModel() {
    private val _uiState = MutableStateFlow(LicencesUiState())
    val uiState: StateFlow<LicencesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val libraries = withContext(Dispatchers.Default) {
                runCatching { graph.licencesJson()?.let(::parseLicences) }.getOrNull().orEmpty()
            }
            _uiState.value = LicencesUiState(loading = false, libraries = libraries)
        }
    }
}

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
