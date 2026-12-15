package uk.co.kilfeder.damask.podcasts.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
