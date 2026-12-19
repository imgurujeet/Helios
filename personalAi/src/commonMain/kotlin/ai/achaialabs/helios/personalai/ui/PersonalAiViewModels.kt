@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.data.ContextCloudSync
import ai.achaialabs.helios.personalai.data.PersonalContextRepository
import ai.achaialabs.helios.personalai.engine.ModelDownloadState
import ai.achaialabs.helios.personalai.engine.OnDeviceModel
import ai.achaialabs.helios.personalai.engine.OnDeviceModelStatus
import ai.achaialabs.helios.personalai.engine.PersonalAiEngineRouter
import ai.achaialabs.helios.personalai.model.AiEngineMode
import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.EngineKind
import ai.achaialabs.helios.personalai.model.PersonalAiSettings
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import ai.achaialabs.helios.personalai.model.PersonalizedPrompt
import ai.achaialabs.helios.personalai.model.SourceDocument
import ai.achaialabs.helios.personalai.sources.ContextImporter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlin.time.TimeSource
import ai.achaialabs.helios.personalai.engine.OnDeviceModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import ai.achaialabs.helios.personalai.engine.RequestAnalyzer
import ai.achaialabs.helios.personalai.engine.PromptComposer
import ai.achaialabs.helios.personalai.engine.KeyPoint
import ai.achaialabs.helios.personalai.engine.KeyPoints
import ai.achaialabs.helios.personalai.engine.SmallTalk
import ai.achaialabs.helios.personalai.engine.StopWords
import ai.achaialabs.helios.personalai.library.EmptyPromptLibrary
import ai.achaialabs.helios.personalai.library.LibraryPrompt
import ai.achaialabs.helios.personalai.library.PromptLibrary

/** Settings actions shared by the Personal AI screen sheet and My Context. */
class PersonalAiSettingsController(
    private val repository: PersonalContextRepository,
    private val cloudSync: ContextCloudSync,
    private val importer: ContextImporter,
    private val onDeviceModel: OnDeviceModel
) {
    /** Outlives screens, so a large model download keeps going in the background. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _model = MutableStateFlow(ModelUiState())
    val model: StateFlow<ModelUiState> = _model.asStateFlow()
    private var downloadJob: Job? = null

    /** Read every reply aloud as it arrives (the user can still tap to listen to any reply). */
    private val _autoSpeak = MutableStateFlow(false)
    val autoSpeak: StateFlow<Boolean> = _autoSpeak.asStateFlow()
    fun setAutoSpeak(on: Boolean) { _autoSpeak.value = on }

    init { refreshModel() }
    suspend fun setEngineMode(mode: AiEngineMode) = repository.updateSettings { it.copy(engineMode = mode) }
    suspend fun giveOnlineConsent() =
        repository.updateSettings { it.copy(onlineConsentGiven = true, engineMode = AiEngineMode.ONLINE) }

    suspend fun setAutoUpdate(on: Boolean) = repository.updateSettings { it.copy(autoUpdate = on) }

    suspend fun setCloudBackup(on: Boolean): String? {
        repository.updateSettings { it.copy(cloudBackup = on, lastCloudPull = if (on) 0L else it.lastCloudPull) }
        return if (on) {
            when (val r = cloudSync.sync()) {
                is ContextCloudSync.Result.Synced -> "Backed up to your Helios account"
                ContextCloudSync.Result.SignedOut -> "Sign in to back up your context"
                is ContextCloudSync.Result.Failed -> "Backup failed: ${r.message}"
                ContextCloudSync.Result.Disabled -> null
            }
        } else {
            if (cloudSync.deleteCloudCopy()) "Cloud copy deleted. Your context stays on this phone." else null
        }
    }

    suspend fun setCategoryUsed(category: ContextCategory, used: Boolean) = repository.updateSettings {
        it.copy(disabledCategories = if (used) it.disabledCategories - category else it.disabledCategories + category)
    }

    suspend fun refreshNow(): String {
        val added = importer.refreshConnected()
        val sync = cloudSync.sync()
        val syncNote = if (sync is ContextCloudSync.Result.Failed) " (backup failed)" else ""
        return (if (added > 0) "$added new suggestions to review" else "Everything is up to date") + syncNote
    }

    suspend fun deleteEverything() {
        cloudSync.deleteCloudCopy()
        repository.deleteEverything()
    }

    suspend fun modelStatus(): OnDeviceModelStatus =
        runCatching { onDeviceModel.status() }.getOrDefault(OnDeviceModelStatus.UNAVAILABLE)

    fun refreshModel() {
        scope.launch {
            val status = modelStatus()
            val info = runCatching { onDeviceModel.info() }.getOrNull()
            val bytes = runCatching { onDeviceModel.storageBytes() }.getOrDefault(0L)
            _model.update {
                it.copy(
                    status = status,
                    info = info,
                    storageMb = (bytes / (1024 * 1024)).toInt(),
                    canImport = onDeviceModel.canImport
                )
            }
            // Re-attach to a download that is still running (e.g. after the screen was reopened).
            if (status == OnDeviceModelStatus.DOWNLOADING) downloadModel()
        }
    }

    fun downloadModel() = transfer { onDeviceModel.download() }

    /** Imports a model file the user picked on the phone. */
    fun importModel(source: String) = transfer(start = "Importing…") { onDeviceModel.importFrom(source) }

    private fun transfer(start: String = "Starting download…", flow: () -> Flow<ModelDownloadState>) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _model.update { it.copy(error = null, progress = start, fraction = null, checkResult = null) }
            var failure: String? = null
            try {
                flow().collect { state ->
                    when (state) {
                        is ModelDownloadState.Failed -> failure = state.message
                        else -> _model.update {
                            it.copy(
                                status = OnDeviceModelStatus.DOWNLOADING,
                                progress = state.describe(),
                                fraction = (state as? ModelDownloadState.Progress)?.fraction
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e.message ?: "Something went wrong"
            }
            _model.update { it.copy(progress = null, fraction = null, error = failure) }
            refreshModel()
        }
    }

    /** Runs a tiny prompt on the offline model to show whether it really works, and how fast. */
    fun checkModel() {
        if (_model.value.checking) return
        scope.launch {
            _model.update { it.copy(checking = true, checkResult = null) }
            val name = _model.value.info?.name ?: "Offline model"
            val result = if (modelStatus() != OnDeviceModelStatus.AVAILABLE) {
                ModelCheck(false, "$name isn't installed yet, so Helios uses its built-in offline mode.")
            } else {
                val mark = TimeSource.Monotonic.markNow()
                try {
                    val reply = onDeviceModel.generate("Reply with only one word: Ready")
                    val secs = mark.elapsedNow().inWholeMilliseconds / 100 / 10.0
                    if (reply.isBlank()) ModelCheck(false, "$name answered with nothing. Try again, or remove and re-download it.")
                    else ModelCheck(true, "$name is working · answered in $secs s")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ModelCheck(false, "$name couldn't run: ${e.message ?: "unknown error"}")
                }
            }
            _model.update { it.copy(checking = false, checkResult = result) }
        }
    }

    suspend fun deleteModel() {
        downloadJob?.cancel()
        runCatching { onDeviceModel.delete() }
        _model.update { it.copy(progress = null, fraction = null, error = null, checkResult = null) }
        refreshModel()
    }
}

data class ModelCheck(val ok: Boolean, val message: String)

/** Offline model state shared by every Personal AI screen. */
data class ModelUiState(
    val status: OnDeviceModelStatus = OnDeviceModelStatus.UNAVAILABLE,
    val info: OnDeviceModelInfo? = null,
    val progress: String? = null,
    val fraction: Float? = null,
    val error: String? = null,
    val checking: Boolean = false,
    val checkResult: ModelCheck? = null,
    /** Space used on the phone by the model (installed + partial), in MB. */
    val storageMb: Int = 0,
    /** A model file can be imported from the phone's storage. */
    val canImport: Boolean = false
) {
    val installed: Boolean get() = status == OnDeviceModelStatus.AVAILABLE
    val downloading: Boolean get() = progress != null || status == OnDeviceModelStatus.DOWNLOADING
}

internal fun ModelDownloadState.describe(): String? = when (this) {
    ModelDownloadState.Started -> "Starting download…"
    is ModelDownloadState.Progress -> {
        val mb = bytes / (1024 * 1024)
        if (total > 0) "Downloading… $mb of ${total / (1024 * 1024)} MB (${(bytes * 100 / total)}%)"
        else "Downloading… $mb MB"
    }
    ModelDownloadState.Completed -> null
    is ModelDownloadState.Failed -> "Download failed: $message"
}

data class SettingsUiState(
    val settings: PersonalAiSettings = PersonalAiSettings(),
    val model: ModelUiState = ModelUiState()
) {
    val modelStatus: OnDeviceModelStatus get() = model.status
    val modelDownloadProgress: String? get() = model.progress
}

// ---------------------------------------------------------------------------
// Personal AI screen
// ---------------------------------------------------------------------------

/** A library prompt the conversation starts from. */
data class BaseRef(val title: String, val prompt: String, val imageUrl: String? = null)

/** One entry in the Personal AI chat. */
sealed interface ChatItem {
    val id: Long
}

data class UserTurn(
    override val id: Long,
    val text: String,
    val base: BaseRef? = null
) : ChatItem

/** A short chat reply (greetings, thanks, help). */
data class AssistantText(override val id: Long, val text: String) : ChatItem

/**
 * Helios shows the prompt's key points (name, text, person, colours, style, …)
 * with their defaults; the user keeps or changes each one.
 */
data class CustomizeTurn(
    override val id: Long,
    val points: List<KeyPoint>,
    val canRemember: Boolean,
    val summary: String? = null
) : ChatItem {
    val answered: Boolean get() = summary != null
}

data class ReplyTurn(
    override val id: Long,
    val request: PersonalizationRequest,
    val result: PersonalizedPrompt? = null,
    val working: Boolean = true,
    val editing: Boolean = false,
    val edited: String = "",
    /** Being rewritten by the on-device model. */
    val polishing: Boolean = false
) : ChatItem

data class ErrorTurn(
    override val id: Long,
    val text: String,
    val request: PersonalizationRequest
) : ChatItem

data class PersonalAiUiState(
    val input: String = "",
    /** Library prompt attached in the composer, sent with the next message. */
    val pendingBase: BaseRef? = null,
    /** Library prompt this conversation is about. */
    val activeBase: BaseRef? = null,
    val messages: List<ChatItem> = emptyList(),
    val isWorking: Boolean = false,
    val showOnlineConsent: Boolean = false,
    val offlineEngine: EngineKind = EngineKind.LOCAL_RULES,
    val message: String? = null,
    /** Library prompts related to what the user is typing (or popular ones). */
    val librarySuggestions: List<LibraryPrompt> = emptyList(),
    /** Full library search (bottom sheet). */
    val libraryQuery: String = "",
    val libraryResults: List<LibraryPrompt> = emptyList(),
    val librarySearching: Boolean = false,
    /** Home screen ideas, each with a matching library prompt when one exists. */
    val ideas: List<IdeaCardModel> = emptyList(),
    /** True while the user is typing and the library has nothing relevant. */
    val noLibraryMatch: Boolean = false
)

class PersonalAiViewModel(
    private val router: PersonalAiEngineRouter,
    private val repository: PersonalContextRepository,
    private val controller: PersonalAiSettingsController,
    private val importer: ContextImporter,
    private val cloudSync: ContextCloudSync,
    private val library: PromptLibrary = EmptyPromptLibrary
) : ViewModel() {

    private val taskFlow = MutableStateFlow("")
    private val libraryQueryFlow = MutableStateFlow<String?>(null)

    private val _state = MutableStateFlow(PersonalAiUiState())
    val state: StateFlow<PersonalAiUiState> = _state.asStateFlow()

    private val _settings = MutableStateFlow(SettingsUiState())
    val settingsState: StateFlow<SettingsUiState> = _settings.asStateFlow()

    val contextItems: StateFlow<List<ContextItem>> =
        repository.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // --- Conversation memory (cleared by newChat) ---------------------------
    private var nextId = 0L
    private val requests = mutableListOf<String>()
    /** slot key (or "kind:NAME") -> text; "" means "keep the original text". */
    private val answers = mutableMapOf<String, String>()
    private var waitingFor: PersonalizationRequest? = null
    /** Library prompt whose key points the user already reviewed. */
    private var reviewedBase: String? = null
    private var lastSeeded: String? = null
    private var job: Job? = null

    init {
        // Home ideas: seasonal and context-aware, each backed by a real library prompt when possible.
        viewModelScope.launch {
            val ideas = Ideas.forNow(runCatching { repository.currentItems() }.getOrDefault(emptyList()))
            _state.update { it.copy(ideas = ideas.map { idea -> IdeaCardModel(idea, null) }) }
            val withPrompts = ideas.map { idea ->
                async {
                    val candidates = idea.queries.flatMap { q ->
                        runCatching { library.search(q, 8) }.getOrDefault(emptyList())
                    }
                    IdeaCardModel(idea, Ideas.pick(idea, candidates))
                }
            }.awaitAll()
            _state.update { it.copy(ideas = withPrompts) }
        }
        // Library suggestions follow what the user types.
        viewModelScope.launch {
            taskFlow
                .debounce(600)
                .map { libraryKeywords(it) }
                .distinctUntilChanged()
                .collectLatest { keywords ->
                    // While typing, show only prompts that really match; never pad with
                    // unrelated popular ones under a "Matching" title.
                    val list = runCatching {
                        if (keywords.isEmpty()) library.featured(10)
                        else keywords.flatMap { library.search(it, 8) }.distinctBy { it.id }
                            .filter { Ideas.relevant(it, keywords) }
                            .take(10)
                    }.getOrDefault(emptyList())
                    _state.update { it.copy(librarySuggestions = list, noLibraryMatch = keywords.isNotEmpty() && list.isEmpty()) }
                }
        }
        viewModelScope.launch {
            libraryQueryFlow
                .filterNotNull()
                .debounce(350)
                .collectLatest { q ->
                    _state.update { it.copy(librarySearching = true) }
                    val list = runCatching {
                        if (q.isBlank()) library.featured(30) else library.search(q, 30)
                    }.getOrDefault(emptyList())
                    _state.update { it.copy(libraryResults = list, librarySearching = false) }
                }
        }
        viewModelScope.launch {
            repository.settings.collect { s -> _settings.update { it.copy(settings = s) } }
        }
        viewModelScope.launch {
            controller.model.collect { m ->
                _settings.update { it.copy(model = m) }
                _state.update { it.copy(offlineEngine = router.offlineEngineKind()) }
            }
        }
        // Quiet background upkeep, only when the user enabled it.
        viewModelScope.launch {
            runCatching { importer.autoRefreshIfDue() }
            runCatching { cloudSync.sync() }
        }
    }

    // --- Starting points ----------------------------------------------------

    /**
     * Opened from a library prompt ("Personalise for me"). A different prompt
     * starts a fresh conversation, so nothing from the previous one is shown.
     */
    fun seed(title: String?, prompt: String?, imageUrl: String? = null) {
        if (prompt.isNullOrBlank() || prompt == lastSeeded) return
        lastSeeded = prompt
        startFrom(BaseRef(title?.takeIf { it.isNotBlank() } ?: "Library prompt", prompt, imageUrl), keepInput = false)
    }

    /** Picked in the library sheet or suggestions. */
    /**
     * One tap on an idea: with a library prompt behind it, start making that
     * prompt yours right away; otherwise put the request in the chat box.
     */
    fun startIdea(card: IdeaCardModel) {
        val p = card.prompt
        if (p == null) {
            onInputChange(card.idea.request)
            return
        }
        // startFrom sends right away.
        startFrom(BaseRef(p.title, p.prompt, p.imageUrl), keepInput = false)
    }

    fun useLibraryPrompt(prompt: LibraryPrompt) =
        startFrom(BaseRef(prompt.title, prompt.prompt, prompt.imageUrl), keepInput = true)

    private fun startFrom(base: BaseRef, keepInput: Boolean) {
        val input = if (keepInput) _state.value.input else ""
        newChat()
        _state.update { it.copy(pendingBase = base, input = input) }
        send()
    }

    fun newChat() {
        job?.cancel()
        requests.clear()
        answers.clear()
        waitingFor = null
        reviewedBase = null
        _state.update {
            it.copy(input = "", pendingBase = null, activeBase = null, messages = emptyList(), isWorking = false)
        }
        taskFlow.value = ""
    }

    fun clearPendingBase() = _state.update { it.copy(pendingBase = null) }

    fun onInputChange(text: String) {
        _state.update { it.copy(input = text) }
        if (_state.value.messages.isEmpty()) taskFlow.value = text
    }

    /** Opens / updates the library search sheet. */
    fun searchLibrary(query: String) {
        _state.update { it.copy(libraryQuery = query) }
        libraryQueryFlow.value = query
    }

    /** Up to two meaningful words from the request, used to find related library prompts. */
    private fun libraryKeywords(task: String): List<String> =
        RequestAnalyzer.tokenize(task)
            .filter { it.length >= 4 && it !in StopWords.all }
            .sortedByDescending { it.length }
            .take(2)

    // --- Conversation -------------------------------------------------------

    fun send() {
        val s = _state.value
        if (s.isWorking) return
        val text = s.input.trim()
        val base = s.pendingBase ?: s.activeBase
        if (text.isBlank() && base == null) {
            showMessage("Tell Helios what you'd like to do")
            return
        }
        // "hi", "thanks", "help": answer like a chat, don't build a prompt.
        if (base == null && s.pendingBase == null) {
            val reply0 = SmallTalk.reply(text) ?: if (requests.isEmpty() && SmallTalk.isUnclear(text, RequestAnalyzer.analyze(text, null).intent)) {
                "Tell me a bit more so I can write a great prompt: what do you want to create, and what's it for? " +
                    "For example \"Instagram post for my bakery's Diwali offer\"."
            } else null
            reply0?.let { reply ->
                _state.update {
                    it.copy(input = "", messages = it.messages + UserTurn(newId(), text) + AssistantText(newId(), reply))
                }
                return
            }
        }
        if (text.isNotBlank()) requests += text
        val shown = text.ifBlank { PromptComposer.DEFAULT_ADAPT_TASK }
        _state.update {
            it.copy(
                input = "",
                pendingBase = null,
                activeBase = base,
                messages = it.messages + UserTurn(newId(), shown, s.pendingBase)
            )
        }
        val request = PersonalizationRequest(
            // Follow-ups refine the same request, like a conversation.
            task = requests.joinToString(". ").ifBlank { PromptComposer.DEFAULT_ADAPT_TASK },
            basePrompt = base?.prompt,
            baseTitle = base?.title
        )
        prepare(request, replaceId = null)
    }

    /**
     * Finds the prompt's key points. The first time a library prompt is used the
     * user reviews them (keep or change); text that's required but unknown is
     * always asked for. Everything else is filled in and built instantly.
     */
    private fun prepare(request: PersonalizationRequest, replaceId: Long?) {
        job?.cancel()
        job = viewModelScope.launch {
            // Never let detection take the app down: fall back to no key points.
            val points = try {
                KeyPoints.detect(request.task, request.basePrompt, repository.currentItems(), answers)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            val base = request.basePrompt
            val review = when {
                base != null && base != reviewedBase -> points
                else -> points.filter { it.required && it.value.isBlank() && it.key !in answers }
            }
            if (review.isNotEmpty()) {
                waitingFor = request
                _state.update {
                    it.copy(
                        messages = it.messages + CustomizeTurn(
                            id = newId(),
                            points = review,
                            canRemember = review.any { p -> p.slot?.kind?.saveAs != null }
                        )
                    )
                }
                return@launch
            }
            generate(request, points, replaceId)
        }
    }

    /** The user's choices on a [CustomizeTurn]: key -> value (blank or unchanged keeps the default). */
    fun submitCustomize(turnId: Long, values: Map<String, String>, remember: Boolean) {
        val request = waitingFor ?: return
        val turn = _state.value.messages.firstOrNull { it.id == turnId } as? CustomizeTurn ?: return
        waitingFor = null
        reviewedBase = request.basePrompt
        val final = turn.points.map { p -> values[p.key]?.trim()?.takeIf { it.isNotBlank() }?.let { p.copy(value = it) } ?: p }
        final.forEach { p ->
            answers[p.key] = p.value
            val kind = p.slot?.kind
            if (kind?.saveAs != null && p.value.isNotBlank()) answers["kind:${kind.name}"] = p.value
        }
        val changes = final.filter { it.changed || (it.original == null && it.value.isNotBlank()) }
        val summary = if (changes.isEmpty()) "Kept everything as it is"
        else changes.joinToString(" · ") { "${it.label}: ${it.value}" }
        replaceTurn(turnId) { (it as CustomizeTurn).copy(points = final, summary = summary) }

        viewModelScope.launch {
            if (remember) {
                val existing = repository.currentItems()
                final.forEach { p ->
                    val kind = p.slot?.kind ?: return@forEach
                    val category = kind.saveAs ?: return@forEach
                    if (p.value.isNotBlank() && p.value != p.original &&
                        existing.none { it.isUsable && kind.matchesLabel(it.label) }
                    ) {
                        runCatching { repository.addManual(category, kind.saveLabel, p.value) }
                    }
                }
            }
            prepare(request, replaceId = null)
        }
    }

    private suspend fun generate(request: PersonalizationRequest, points: List<KeyPoint>, replaceId: Long?) {
        val finalRequest = request.copy(
            task = KeyPoints.apply(request.task, points.filter { it.slot != null }),
            basePrompt = request.basePrompt?.let { KeyPoints.apply(it, points) }
        )
        val id = replaceId ?: newId()
        _state.update { st ->
            st.copy(
                isWorking = true,
                messages = if (replaceId == null) st.messages + ReplyTurn(id, request)
                else st.messages.map { if (it.id == id && it is ReplyTurn) it.copy(request = request, working = true, editing = false) else it }
            )
        }
        try {
            val started = kotlin.time.TimeSource.Monotonic.markNow()
            val raw = router.personalize(finalRequest)
            // Instant engines still show their steps briefly, so the reply doesn't just pop in.
            val left = 1400 - started.elapsedNow().inWholeMilliseconds
            if (left > 0) kotlinx.coroutines.delay(left)
            val changed = points.filter { it.changed || (it.original == null && it.value.isNotBlank()) }
            val result = if (changed.isEmpty()) raw else raw.copy(
                explanation = raw.explanation.trimEnd('.') + ". Updated: " +
                    changed.map { it.label.lowercase().removePrefix("your ") }.distinct().joinToString(", ") + "."
            )
            replaceTurn(id) { (it as ReplyTurn).copy(result = result, working = false, edited = result.prompt) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            replaceTurn(id) { ErrorTurn(id, "Something went wrong. Please try again.", request) }
        } finally {
            _state.update { it.copy(isWorking = false) }
        }
    }

    /** Optional: let the on-device model (Gemma) rewrite a finished prompt. Slow, so the user asks for it. */
    fun polish(turnId: Long) {
        val turn = _state.value.messages.firstOrNull { it.id == turnId } as? ReplyTurn ?: return
        val current = turn.result ?: return
        if (_state.value.isWorking) return
        job = viewModelScope.launch {
            replaceTurn(turnId) { (it as ReplyTurn).copy(polishing = true) }
            _state.update { it.copy(isWorking = true) }
            try {
                val polished = router.polish(turn.request, current)
                if (polished == null) {
                    showMessage("Gemma couldn't improve this one, so I kept it as it is")
                } else {
                    replaceTurn(turnId) { (it as ReplyTurn).copy(result = polished, edited = polished.prompt) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showMessage("Gemma isn't ready right now. Your prompt is unchanged.")
            } finally {
                replaceTurn(turnId) { (it as ReplyTurn).copy(polishing = false) }
                _state.update { it.copy(isWorking = false) }
            }
        }
    }

    fun regenerate(turnId: Long) {
        val turn = _state.value.messages.firstOrNull { it.id == turnId } as? ReplyTurn ?: return
        if (_state.value.isWorking) return
        prepare(turn.request.copy(variation = turn.request.variation + 1), replaceId = turnId)
    }

    fun retry(turnId: Long) {
        val turn = _state.value.messages.firstOrNull { it.id == turnId } as? ErrorTurn ?: return
        _state.update { st -> st.copy(messages = st.messages.filterNot { it.id == turnId }) }
        prepare(turn.request, replaceId = null)
    }

    fun startEditing(turnId: Long) = replaceTurn(turnId) {
        (it as ReplyTurn).copy(editing = true, edited = it.result?.prompt.orEmpty())
    }

    fun onEditChange(turnId: Long, text: String) = replaceTurn(turnId) { (it as ReplyTurn).copy(edited = text) }

    fun saveEdit(turnId: Long) = replaceTurn(turnId) {
        val t = it as ReplyTurn
        t.copy(editing = false, result = t.result?.copy(prompt = t.edited.trim()))
    }

    fun cancelEdit(turnId: Long) = replaceTurn(turnId) { (it as ReplyTurn).copy(editing = false) }

    private fun replaceTurn(id: Long, transform: (ChatItem) -> ChatItem) = _state.update { st ->
        st.copy(messages = st.messages.map { if (it.id == id) transform(it) else it })
    }

    private fun newId() = ++nextId

    // --- Engine & settings --------------------------------------------------

    fun selectEngine(mode: AiEngineMode) = viewModelScope.launch {
        if (mode == AiEngineMode.ONLINE && !_settings.value.settings.onlineConsentGiven) {
            _state.update { it.copy(showOnlineConsent = true) }
        } else {
            controller.setEngineMode(mode)
        }
    }

    fun acceptOnlineConsent() = viewModelScope.launch {
        controller.giveOnlineConsent()
        _state.update { it.copy(showOnlineConsent = false) }
    }

    fun dismissOnlineConsent() = _state.update { it.copy(showOnlineConsent = false) }

    fun setAutoUpdate(on: Boolean) = viewModelScope.launch { controller.setAutoUpdate(on) }
    fun setCloudBackup(on: Boolean) = viewModelScope.launch { showMessage(controller.setCloudBackup(on)) }
    fun setCategoryUsed(c: ContextCategory, used: Boolean) = viewModelScope.launch { controller.setCategoryUsed(c, used) }

    fun downloadModel() = controller.downloadModel()
    fun deleteModel() = viewModelScope.launch { controller.deleteModel() }
    fun checkModel() = controller.checkModel()
    val autoSpeak: StateFlow<Boolean> get() = controller.autoSpeak
    fun setAutoSpeak(on: Boolean) = controller.setAutoSpeak(on)
    fun importModel(source: String) = controller.importModel(source)

    fun consumeMessage() = _state.update { it.copy(message = null) }
    fun showMessage(text: String?) { if (text != null) _state.update { it.copy(message = text) } }
}

// ---------------------------------------------------------------------------
// My Context screen
// ---------------------------------------------------------------------------

data class MyContextUiState(
    val items: List<ContextItem> = emptyList(),
    val busySource: ContextSource? = null,
    val refreshing: Boolean = false,
    val message: String? = null
) {
    val suggestions get() = items.filter { it.pendingReview }
    val approved get() = items.filter { !it.pendingReview }
}

class MyContextViewModel(
    private val repository: PersonalContextRepository,
    private val controller: PersonalAiSettingsController,
    private val importer: ContextImporter,
    private val cloudSync: ContextCloudSync
) : ViewModel() {

    private val _state = MutableStateFlow(MyContextUiState())
    val state: StateFlow<MyContextUiState> = _state.asStateFlow()

    private val _settings = MutableStateFlow(SettingsUiState())
    val settingsState: StateFlow<SettingsUiState> = _settings.asStateFlow()

    init {
        viewModelScope.launch { repository.items.collect { list -> _state.update { it.copy(items = list) } } }
        viewModelScope.launch { repository.settings.collect { s -> _settings.update { it.copy(settings = s) } } }
        viewModelScope.launch { controller.model.collect { m -> _settings.update { it.copy(model = m) } } }
    }

    fun add(category: ContextCategory, label: String, value: String) = change {
        repository.addManual(category, label, value)
    }

    fun edit(item: ContextItem, category: ContextCategory, label: String, value: String) = change {
        repository.edit(item, category, label, value)
    }

    fun setEnabled(item: ContextItem, enabled: Boolean) = change { repository.setEnabled(item, enabled) }
    fun delete(item: ContextItem) = change { repository.delete(listOf(item)) }
    fun approve(item: ContextItem) = change { repository.approve(listOf(item)) }
    fun approveAll() = change { repository.approve(_state.value.suggestions) }
    fun dismissAll() = change { repository.delete(_state.value.suggestions) }

    /** Results from the platform connectors (documents, photos, Google sources). */
    fun onImported(source: ContextSource, documents: List<SourceDocument>) = viewModelScope.launch {
        val added = importer.import(source, documents)
        cloudSync.sync()
        _state.update {
            it.copy(
                busySource = null,
                message = if (added > 0) "Found $added things to review from ${source.title}"
                else "Nothing new found in ${source.title}"
            )
        }
    }

    fun onImportStarted(source: ContextSource) = _state.update { it.copy(busySource = source) }
    fun onImportFailed(source: ContextSource, message: String) =
        _state.update { it.copy(busySource = null, message = "${source.title}: $message") }

    fun disconnect(source: ContextSource, removeItems: Boolean) = change { importer.disconnect(source, removeItems) }

    fun refreshNow() = viewModelScope.launch {
        _state.update { it.copy(refreshing = true) }
        val msg = controller.refreshNow()
        _state.update { it.copy(refreshing = false, message = msg) }
    }

    fun setAutoUpdate(on: Boolean) = viewModelScope.launch { controller.setAutoUpdate(on) }
    fun setCloudBackup(on: Boolean) = viewModelScope.launch {
        controller.setCloudBackup(on)?.let { m -> _state.update { it.copy(message = m) } }
    }
    fun setCategoryUsed(c: ContextCategory, used: Boolean) = viewModelScope.launch { controller.setCategoryUsed(c, used) }
    fun setEngineMode(mode: AiEngineMode) = viewModelScope.launch { controller.setEngineMode(mode) }

    fun downloadModel() = controller.downloadModel()
    fun deleteModel() = viewModelScope.launch { controller.deleteModel() }

    fun deleteEverything() = viewModelScope.launch {
        controller.deleteEverything()
        _state.update { it.copy(message = "All personal context deleted") }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun change(block: suspend () -> Unit) = viewModelScope.launch {
        block()
        cloudSync.sync() // no-op unless backup is on
    }
}
