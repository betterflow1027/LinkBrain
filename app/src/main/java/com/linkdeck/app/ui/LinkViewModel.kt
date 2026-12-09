package com.linkdeck.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.linkdeck.app.LinkDeckApp
import com.linkdeck.app.data.AiBatch
import com.linkdeck.app.data.AiClassifier
import com.linkdeck.app.data.AiItem
import com.linkdeck.app.data.AiProvider
import com.linkdeck.app.data.AiScope
import com.linkdeck.app.data.AiSecrets
import com.linkdeck.app.data.AiUpdate
import com.linkdeck.app.data.ClassifyRule
import com.linkdeck.app.data.DomainState
import com.linkdeck.app.data.ExportFormat
import com.linkdeck.app.data.FullReview
import com.linkdeck.app.data.ImportResult
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkCounts
import com.linkdeck.app.data.LinkFilter
import com.linkdeck.app.data.LinkFlag
import com.linkdeck.app.data.LinkMarks
import com.linkdeck.app.data.LinkQuery
import com.linkdeck.app.data.LinkSort
import com.linkdeck.app.data.PasteLinks
import com.linkdeck.app.data.PlaylistSettings
import com.linkdeck.app.data.PlaylistSource
import com.linkdeck.app.data.PlaylistScheduler
import com.linkdeck.app.data.PlaylistSyncReport
import com.linkdeck.app.data.SecureKeyStore
import com.linkdeck.app.data.TxtParser
import com.linkdeck.app.data.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

data class AutoFetchProgress(val done: Int, val total: Int)

/** 목록 보기 방식. SharedPreferences 에 저장해 앱을 다시 열어도 유지한다. */
enum class ViewMode(val key: String) {
    /** 초슬림 2줄 목록 */
    LIST("list"),

    /** 2열 Discover 격자 */
    GRID("grid");

    companion object {
        fun fromKey(key: String?): ViewMode = entries.firstOrNull { it.key == key } ?: LIST
    }
}

/** AI 자동 분류 설정 화면 상태. API 키 원문은 여기 담지 않는다(마스킹 요약만). */
data class AiSettingsState(
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val hasKey: Boolean = false,
    val mask: String = "",
    val autoClassify: Boolean = false,
    val testing: Boolean = false,
    val testMessage: String? = null,
    val testOk: Boolean = false,
)

/** AI 일괄 분류 진행 상황. */
data class AiProgress(
    val done: Int,
    val total: Int,
    val note: String?,
    val scope: AiScope,
)

data class ShareSheet(val link: Link, val alreadySaved: Boolean)

/** 유튜브 재생목록 연동 시트 상태. */
data class PlaylistUiState(
    val loaded: Boolean = false,
    val items: List<PlaylistSource> = emptyList(),
    val settings: PlaylistSettings = PlaylistSettings(),
    /** 전체(또는 한 개) 동기화 진행 중 */
    val syncing: Boolean = false,
    /** 재생목록 확인·추가 중 */
    val adding: Boolean = false,
    /** 개별 '지금' 누른 재생목록 */
    val busyIds: Set<String> = emptySet(),
    /** 시트 안 안내문 */
    val notice: String? = null,
    val noticeIsError: Boolean = false,
)

/** .txt·JSON 가져오기 결과 요약 */
data class ImportSummary(
    val added: Int,
    val duplicates: Int,
    val found: Int,
    val conversationFormat: Boolean,
    val label: String? = null,
    val backupFormat: Boolean = false,
)

data class UiState(
    val loading: Boolean = true,
    val links: List<Link> = emptyList(),
    val counts: LinkCounts = LinkCounts(),
    val filter: LinkFilter = LinkFilter.All,
    /** 유튜브 탭에서 고른 재생목록. null 이면 그 탭의 유튜브 링크 전부. */
    val selectedPlaylistId: String? = null,
    /** 빠른 필터 카드를 펼쳐 두었는지(SharedPreferences 에 기억). */
    val quickFilterExpanded: Boolean = true,
    val query: String = "",
    val sort: LinkSort = LinkSort.NEWEST,
    val includeDomains: Set<String> = emptySet(),
    val excludeDomains: Set<String> = emptySet(),
    val includeCategories: Set<String> = emptySet(),
    val excludeCategories: Set<String> = emptySet(),
    /** `별점 N+` 필터. null 이면 별점 조건 없음. */
    val minRating: Int? = null,
    val minRatingExcluded: Boolean = false,
    val includeFlags: Set<LinkFlag> = emptySet(),
    val excludeFlags: Set<LinkFlag> = emptySet(),
    val domains: List<Pair<String, Int>> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val sourceCounts: Map<String, Int> = emptyMap(),
    val rules: List<ClassifyRule> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val fetchingIds: Set<String> = emptySet(),
    val autoFetch: AutoFetchProgress? = null,
    val importing: Boolean = false,
    val reclassifying: Boolean = false,
    val aiSettings: AiSettingsState = AiSettingsState(),
    val aiProgress: AiProgress? = null,
    val aiBusyIds: Set<String> = emptySet(),
    val ytBusyIds: Set<String> = emptySet(),
    val playlists: PlaylistUiState = PlaylistUiState(),
    val importSummary: ImportSummary? = null,
    val viewMode: ViewMode = ViewMode.LIST,
    val updateInfo: UpdateManager.UpdateInfo? = null,
    val updateChecking: Boolean = false,
    val updateProgress: Int? = null,
    val message: String? = null,
    val shareSheet: ShareSheet? = null,
) {
    fun domainState(domain: String): DomainState = when {
        domain in includeDomains -> DomainState.Include
        domain in excludeDomains -> DomainState.Exclude
        else -> DomainState.None
    }

    fun categoryState(category: String): DomainState = when {
        category in includeCategories -> DomainState.Include
        category in excludeCategories -> DomainState.Exclude
        else -> DomainState.None
    }

    fun flagState(flag: LinkFlag): DomainState = when {
        flag in includeFlags -> DomainState.Include
        flag in excludeFlags -> DomainState.Exclude
        else -> DomainState.None
    }

    /** `별점 N+` 알약의 3단계 상태. */
    fun ratingState(threshold: Int): DomainState = when {
        minRating != threshold -> DomainState.None
        minRatingExcluded -> DomainState.Exclude
        else -> DomainState.Include
    }

    /** '필터 N' 배지에 쓸 개수. 도메인·카테고리·별점·깃발 조건 + 출처·카테고리 단일 선택. */
    val activeFilterCount: Int
        get() = includeDomains.size + excludeDomains.size + includeCategories.size +
            excludeCategories.size + includeFlags.size + excludeFlags.size +
            (if (minRating != null) 1 else 0) +
            (if (filter is LinkFilter.BySource || filter is LinkFilter.ByCategory) 1 else 0)
}

class LinkViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as LinkDeckApp).repository
    private val updates = UpdateManager(application)
    private val keys = SecureKeyStore(application)
    private val uiPrefs = application.getSharedPreferences("linkdeck-ui", android.content.Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var autoFetchJob: Job? = null
    private var aiJob: Job? = null

    init {
        _state.update {
            it.copy(
                viewMode = ViewMode.fromKey(uiPrefs.getString(KEY_VIEW_MODE, null)),
                sort = LinkSort.fromKey(uiPrefs.getString(KEY_SORT, null)),
                quickFilterExpanded = uiPrefs.getBoolean(KEY_QUICK_FILTER, true),
            )
        }
        viewModelScope.launch {
            val ai = withContext(Dispatchers.IO) { readAiSettings() }
            _state.update { it.copy(aiSettings = ai) }
        }
        viewModelScope.launch { bootstrap() }
    }

    private suspend fun bootstrap() {
        _state.update { it.copy(loading = true, recentSearches = repository.recentSearches(), rules = repository.rules()) }
        // 보관함은 빈 상태로 시작한다. 첫 실행 시 채우는 시드 데이터는 없다.
        refresh()
        _state.update { it.copy(loading = false) }
        // 유튜브 탭의 재생목록 알약을 바로 보여줄 수 있게 저장된 목록을 읽어 둔다(1.8.0).
        loadPlaylists()
        // 유튜브 썸네일은 주소만으로 정해지므로 네트워크 없이 먼저 채운다(1.7.0).
        if (runCatching { repository.backfillOfflineThumbnails() }.getOrDefault(0) > 0) refresh()
        // 남은 링크를 40건에서 멈추지 않고 끝까지 검토한다(1.8.1).
        startAutoFetch()
        syncPlaylistsOnOpen()
        if (updates.isCheckDue()) checkForUpdate(silent = true)
    }

    suspend fun refresh() {
        val snapshot = _state.value
        val links = repository.query(
            LinkQuery(
                filter = snapshot.filter,
                search = snapshot.query,
                sort = snapshot.sort,
                includeDomains = snapshot.includeDomains,
                excludeDomains = snapshot.excludeDomains,
                includeCategories = snapshot.includeCategories,
                excludeCategories = snapshot.excludeCategories,
                minRating = snapshot.minRating,
                minRatingExcluded = snapshot.minRatingExcluded,
                includeFlags = snapshot.includeFlags,
                excludeFlags = snapshot.excludeFlags,
                playlistId = if (snapshot.filter is LinkFilter.YouTube) snapshot.selectedPlaylistId else null,
            )
        )
        val counts = repository.counts()
        val sources = repository.sourceCounts()
        val domains = repository.domainCounts().toList()
        val categories = repository.categoryCounts()
        _state.update {
            it.copy(
                links = links,
                counts = counts,
                sourceCounts = sources,
                domains = domains,
                categoryCounts = categories,
            )
        }
    }

    fun selectFilter(filter: LinkFilter) {
        val snapshot = _state.value
        if (snapshot.filter.key == filter.key) return
        // 유튜브 탭을 벗어나면 고른 재생목록도 풀어, 다른 탭에 재생목록 조건이 남지 않게 한다.
        val leavingYouTube = snapshot.filter is LinkFilter.YouTube && filter !is LinkFilter.YouTube
        _state.update {
            it.copy(
                filter = filter,
                selectedPlaylistId = if (leavingYouTube) null else it.selectedPlaylistId,
            )
        }
        if (filter is LinkFilter.YouTube) loadPlaylists()
        viewModelScope.launch { refresh() }
    }

    /** 유튜브 탭의 재생목록 알약. null 이면 `전체`. */
    fun selectPlaylist(playlistId: String?) {
        if (_state.value.selectedPlaylistId == playlistId) return
        _state.update { it.copy(selectedPlaylistId = playlistId) }
        viewModelScope.launch { refresh() }
    }

    /** 빠른 필터 카드를 접거나 펼진다. 다음에 앱을 열어도 같은 상태로 보인다. */
    fun setQuickFilterExpanded(expanded: Boolean) {
        if (_state.value.quickFilterExpanded == expanded) return
        _state.update { it.copy(quickFilterExpanded = expanded) }
        uiPrefs.edit().putBoolean(KEY_QUICK_FILTER, expanded).apply()
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(220)
            refresh()
        }
    }

    /** 검색어를 바로 적용한다 (빌더·최근 검색·연산자 칩). */
    fun applyQuery(query: String, remember: Boolean = true) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        viewModelScope.launch {
            if (remember) {
                val recent = repository.rememberSearch(query)
                _state.update { it.copy(recentSearches = recent) }
            }
            refresh()
        }
    }

    fun recordSearch(query: String) {
        val value = query.trim()
        if (value.isEmpty()) return
        viewModelScope.launch {
            val recent = repository.rememberSearch(value)
            _state.update { it.copy(recentSearches = recent) }
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            val recent = repository.removeSearch(query)
            _state.update { it.copy(recentSearches = recent) }
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            val recent = repository.clearSearches()
            _state.update { it.copy(recentSearches = recent) }
        }
    }

    fun setSort(sort: LinkSort) {
        if (_state.value.sort == sort) return
        _state.update { it.copy(sort = sort) }
        uiPrefs.edit().putString(KEY_SORT, sort.key).apply()
        viewModelScope.launch { refresh() }
    }

    /** 목록 ↔ 격자. 다음에 앱을 열어도 같은 방식으로 보여준다. */
    fun setViewMode(mode: ViewMode) {
        if (_state.value.viewMode == mode) return
        _state.update { it.copy(viewMode = mode) }
        uiPrefs.edit().putString(KEY_VIEW_MODE, mode.key).apply()
    }

    // ------------------------------------------------------------ 도메인 필터

    fun cycleDomain(domain: String) {
        val snapshot = _state.value
        when (snapshot.domainState(domain)) {
            DomainState.None -> setDomainState(domain, DomainState.Include)
            DomainState.Include -> setDomainState(domain, DomainState.Exclude)
            DomainState.Exclude -> setDomainState(domain, DomainState.None)
        }
    }

    fun setDomainState(domain: String, target: DomainState) {
        _state.update { current ->
            val include = current.includeDomains.toMutableSet()
            val exclude = current.excludeDomains.toMutableSet()
            include.remove(domain)
            exclude.remove(domain)
            when (target) {
                DomainState.Include -> include.add(domain)
                DomainState.Exclude -> exclude.add(domain)
                DomainState.None -> Unit
            }
            current.copy(includeDomains = include, excludeDomains = exclude)
        }
        viewModelScope.launch { refresh() }
    }

    fun clearDomainFilters() {
        if (_state.value.includeDomains.isEmpty() && _state.value.excludeDomains.isEmpty()) return
        _state.update { it.copy(includeDomains = emptySet(), excludeDomains = emptySet()) }
        viewModelScope.launch { refresh() }
    }

    fun cycleCategory(category: String) {
        when (_state.value.categoryState(category)) {
            DomainState.None -> setCategoryState(category, DomainState.Include)
            DomainState.Include -> setCategoryState(category, DomainState.Exclude)
            DomainState.Exclude -> setCategoryState(category, DomainState.None)
        }
    }

    fun setCategoryState(category: String, target: DomainState) {
        _state.update { current ->
            val include = current.includeCategories.toMutableSet()
            val exclude = current.excludeCategories.toMutableSet()
            include.remove(category)
            exclude.remove(category)
            when (target) {
                DomainState.Include -> include.add(category)
                DomainState.Exclude -> exclude.add(category)
                DomainState.None -> Unit
            }
            current.copy(includeCategories = include, excludeCategories = exclude)
        }
        viewModelScope.launch { refresh() }
    }

    /** 도메인·카테고리·별점·깃발 필터를 모두 푼다(시트의 초기화). */
    fun clearAllFilters() {
        val snapshot = _state.value
        if (
            snapshot.includeDomains.isEmpty() && snapshot.excludeDomains.isEmpty() &&
            snapshot.includeCategories.isEmpty() && snapshot.excludeCategories.isEmpty() &&
            snapshot.includeFlags.isEmpty() && snapshot.excludeFlags.isEmpty() &&
            snapshot.minRating == null
        ) {
            return
        }
        _state.update {
            it.copy(
                includeDomains = emptySet(),
                excludeDomains = emptySet(),
                includeCategories = emptySet(),
                excludeCategories = emptySet(),
                includeFlags = emptySet(),
                excludeFlags = emptySet(),
                minRating = null,
                minRatingExcluded = false,
            )
        }
        viewModelScope.launch { refresh() }
    }

    // ------------------------------------------------------------ 별점 · 깃발

    /** `★3+` 알약: 한 번 누르면 포함(3점 이상), 두 번 누르면 제외(3점 미만), 세 번이면 해제. */
    fun cycleRatingFilter(threshold: Int) {
        val snapshot = _state.value
        val next = when {
            snapshot.minRating != threshold -> threshold
            !snapshot.minRatingExcluded -> threshold
            else -> null
        }
        val excluded = when {
            snapshot.minRating != threshold -> false
            !snapshot.minRatingExcluded -> true
            else -> false
        }
        _state.update { it.copy(minRating = next, minRatingExcluded = excluded) }
        viewModelScope.launch { refresh() }
    }

    fun clearRatingFilter() {
        if (_state.value.minRating == null) return
        _state.update { it.copy(minRating = null, minRatingExcluded = false) }
        viewModelScope.launch { refresh() }
    }

    /** 깃발 알약: 포함(+) → 제외(−) → 해제. */
    fun cycleFlagFilter(flag: LinkFlag) {
        when (_state.value.flagState(flag)) {
            DomainState.None -> setFlagFilter(flag, DomainState.Include)
            DomainState.Include -> setFlagFilter(flag, DomainState.Exclude)
            DomainState.Exclude -> setFlagFilter(flag, DomainState.None)
        }
    }

    fun setFlagFilter(flag: LinkFlag, target: DomainState) {
        _state.update { current ->
            val include = current.includeFlags.toMutableSet()
            val exclude = current.excludeFlags.toMutableSet()
            include.remove(flag)
            exclude.remove(flag)
            when (target) {
                DomainState.Include -> include.add(flag)
                DomainState.Exclude -> exclude.add(flag)
                DomainState.None -> Unit
            }
            current.copy(includeFlags = include, excludeFlags = exclude)
        }
        viewModelScope.launch { refresh() }
    }

    // ------------------------------------------------------------ 분류 규칙

    fun loadRules() {
        viewModelScope.launch {
            _state.update { it.copy(rules = repository.rules()) }
        }
    }

    fun addRule(keyword: String, category: String) {
        if (keyword.isBlank()) return
        viewModelScope.launch {
            val rules = repository.addRule(keyword, category)
            _state.update { it.copy(rules = rules, message = "규칙을 추가했어요. 아래 '일괄 재분류'를 누르면 기존 링크에도 적용돼요") }
        }
    }

    fun deleteRule(id: String) {
        viewModelScope.launch {
            val rules = repository.deleteRule(id)
            _state.update { it.copy(rules = rules) }
        }
    }

    fun reclassifyAll() {
        if (_state.value.reclassifying) return
        viewModelScope.launch {
            _state.update { it.copy(reclassifying = true) }
            val count = repository.reclassifyAll()
            _state.update { it.copy(reclassifying = false) }
            refresh()
            _state.update { it.copy(message = "링크 ${count}개를 다시 분류했어요") }
        }
    }

    // ------------------------------------------------------------ AI 자동 분류

    private fun readAiSettings(): AiSettingsState {
        val provider = keys.provider
        return AiSettingsState(
            provider = provider,
            model = keys.model(provider),
            hasKey = keys.hasKey(provider),
            mask = keys.mask(provider),
            autoClassify = keys.autoClassify,
        )
    }

    /** 설정 시트를 열 때 저장된 설정을 다시 읽는다. */
    fun loadAiSettings() {
        viewModelScope.launch {
            val ai = withContext(Dispatchers.IO) { readAiSettings() }
            _state.update { it.copy(aiSettings = ai) }
        }
    }

    fun selectAiProvider(provider: AiProvider) {
        viewModelScope.launch {
            keys.provider = provider
            val ai = withContext(Dispatchers.IO) { readAiSettings() }
            _state.update { it.copy(aiSettings = ai.copy(testMessage = null, testOk = false)) }
        }
    }

    fun setAiModel(model: String) {
        val provider = _state.value.aiSettings.provider
        val value = model.trim().take(64)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { keys.setModel(provider, value) }
            _state.update {
                it.copy(
                    aiSettings = it.aiSettings.copy(
                        model = value.ifBlank { provider.defaultModel },
                        testMessage = null,
                    ),
                )
            }
        }
    }

    /** 입력받은 키를 Keystore 로 암호화해 저장한다. 원문은 상태에 담지 않는다. */
    fun saveAiKey(rawKey: String) {
        val provider = _state.value.aiSettings.provider
        val key = rawKey.trim()
        if (key.isEmpty()) return
        viewModelScope.launch {
            val mask = withContext(Dispatchers.IO) { keys.saveKey(provider, key) }
            if (mask == null) {
                _state.update { it.copy(message = "API 키를 저장하지 못했어요. 다시 시도해 주세요") }
            } else {
                _state.update {
                    it.copy(
                        aiSettings = it.aiSettings.copy(hasKey = true, mask = mask, testMessage = null, testOk = false),
                        message = "${provider.label} API 키를 암호화해 저장했어요",
                    )
                }
            }
        }
    }

    fun deleteAiKey() {
        val provider = _state.value.aiSettings.provider
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                keys.deleteKey(provider)
                keys.autoClassify = false
            }
            _state.update {
                it.copy(
                    aiSettings = it.aiSettings.copy(
                        hasKey = false,
                        mask = "",
                        autoClassify = false,
                        testMessage = null,
                        testOk = false,
                    ),
                    message = "${provider.label} API 키를 삭제했어요",
                )
            }
        }
    }

    fun setAiAutoClassify(enabled: Boolean) {
        if (enabled && !_state.value.aiSettings.hasKey) {
            _state.update { it.copy(message = "먼저 API 키를 저장해 주세요") }
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { keys.autoClassify = enabled }
            _state.update {
                it.copy(
                    aiSettings = it.aiSettings.copy(autoClassify = enabled),
                    message = if (enabled) "새 링크를 가져오면 AI 가 자동으로 분류해요" else "자동 AI 분류를 껐어요",
                )
            }
        }
    }

    /** 저장하지 않은 입력 키(draft)로도 확인할 수 있는 연결 테스트. */
    fun testAiConnection(draftKey: String?) {
        val settings = _state.value.aiSettings
        if (settings.testing) return
        viewModelScope.launch {
            val key = draftKey?.trim()?.takeIf { it.isNotEmpty() }
                ?: withContext(Dispatchers.IO) { keys.readKey(settings.provider) }
            if (key == null) {
                _state.update {
                    it.copy(aiSettings = it.aiSettings.copy(testMessage = "먼저 API 키를 입력하거나 저장해 주세요", testOk = false))
                }
                return@launch
            }
            _state.update { it.copy(aiSettings = it.aiSettings.copy(testing = true, testMessage = null)) }
            val result = try {
                repository.testAiConnection(settings.provider, settings.model, key)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                AiSecrets.sanitize(t.message ?: "연결에 실패했어요", key)
            }
            _state.update {
                it.copy(
                    aiSettings = it.aiSettings.copy(
                        testing = false,
                        testMessage = result,
                        testOk = result.startsWith("연결 성공"),
                    ),
                )
            }
        }
    }

    /** 카드 하나만 AI 로 분류한다. */
    fun classifyOne(link: Link) {
        val settings = _state.value.aiSettings
        if (!settings.hasKey) {
            _state.update { it.copy(message = "메뉴 → AI 자동 분류 설정에서 API 키를 먼저 등록해 주세요") }
            return
        }
        if (link.id in _state.value.aiBusyIds) return
        if (_state.value.aiProgress != null) {
            _state.update { it.copy(message = "AI 일괄 분류가 진행 중이에요") }
            return
        }
        viewModelScope.launch {
            val key = withContext(Dispatchers.IO) { keys.readKey(settings.provider) }
            if (key == null) {
                _state.update { it.copy(message = "저장된 API 키를 읽지 못했어요. 다시 등록해 주세요") }
                return@launch
            }
            _state.update { it.copy(aiBusyIds = it.aiBusyIds + link.id) }
            try {
                val item = AiItem(1, link.title, link.openUrl, link.domainLabel, link.category)
                val results = repository.classifyChunk(settings.provider, settings.model, key, listOf(item))
                val first = results.firstOrNull { it.index == 1 }
                if (first == null) {
                    _state.update { it.copy(message = "AI 가 분류 결과를 주지 않았어요") }
                } else {
                    repository.applyAiResults(
                        listOf(AiUpdate(link.id, first.category, first.tags, first.summary)),
                    )
                    refresh()
                    _state.update { it.copy(message = "AI 분류: ${first.category}") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(message = AiSecrets.sanitize(t.message ?: "AI 분류에 실패했어요", key)) }
            } finally {
                _state.update { it.copy(aiBusyIds = it.aiBusyIds - link.id) }
            }
        }
    }

    /**
     * 유튜브 링크 하나의 핵심 요약을 만든다.
     * 자막을 받아 AI 로 요약하고, 자막이 없으면 Gemini 키일 때만 영상 자체를 분석한다.
     */
    fun summarizeYoutube(link: Link) {
        val settings = _state.value.aiSettings
        if (!settings.hasKey) {
            _state.update { it.copy(message = "유튜브 요약에는 AI 키가 필요해요. 메뉴 → AI 자동 분류 설정에서 등록해 주세요") }
            return
        }
        if (link.id in _state.value.ytBusyIds) return
        viewModelScope.launch {
            val key = withContext(Dispatchers.IO) { keys.readKey(settings.provider) }
            if (key == null) {
                _state.update { it.copy(message = "저장된 API 키를 읽지 못했어요. 다시 등록해 주세요") }
                return@launch
            }
            _state.update { it.copy(ytBusyIds = it.ytBusyIds + link.id) }
            try {
                val result = repository.summarizeYoutube(link, settings.provider, settings.model, key)
                refresh()
                val via = when {
                    result.via == "gemini-video" -> "자막 없이 Gemini 가 영상을 직접 분석했어요"
                    result.language.isNotBlank() -> "자막(${result.language}) ${result.transcriptChars}자로 요약했어요"
                    else -> "자막으로 요약했어요"
                }
                _state.update { it.copy(message = "유튜브 핵심 요약을 저장했어요 · $via") }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(message = AiSecrets.sanitize(t.message ?: "유튜브 요약에 실패했어요", key)) }
            } finally {
                _state.update { it.copy(ytBusyIds = it.ytBusyIds - link.id) }
            }
        }
    }

    /** 미분류(기타) 링크 또는 전체를 20건씩 묶어 AI 로 분류한다. 도중에 중단할 수 있다. */
    fun classifyBatch(scope: AiScope, silent: Boolean = false) {
        if (aiJob?.isActive == true) return
        val settings = _state.value.aiSettings
        if (!settings.hasKey) {
            _state.update { it.copy(message = "메뉴 → AI 자동 분류 설정에서 API 키를 먼저 등록해 주세요") }
            return
        }
        aiJob = viewModelScope.launch {
            try {
                runAiBatch(scope, settings, silent)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update {
                    it.copy(aiProgress = null, message = "AI 분류를 마치지 못했어요: " + (t.message ?: "알 수 없는 오류"))
                }
            }
        }
    }

    fun stopAiBatch() {
        val job = aiJob
        aiJob = null
        job?.cancel()
        _state.update { it.copy(aiProgress = null) }
        viewModelScope.launch {
            refresh()
            _state.update { it.copy(message = "AI 분류를 중단했어요") }
        }
    }

    private suspend fun runAiBatch(scope: AiScope, settings: AiSettingsState, silent: Boolean) {
        val key = withContext(Dispatchers.IO) { keys.readKey(settings.provider) }
        if (key == null) {
            _state.update { it.copy(message = "저장된 API 키를 읽지 못했어요. 다시 등록해 주세요") }
            return
        }
        val targets = repository.aiCandidates(scope)
        if (targets.isEmpty()) {
            if (!silent) {
                _state.update {
                    it.copy(
                        message = if (scope == AiScope.UNCLASSIFIED) "AI 로 분류할 미분류 링크가 없어요" else "보관함이 비어 있어요",
                    )
                }
            }
            return
        }

        _state.update { it.copy(aiProgress = AiProgress(0, targets.size, null, scope)) }
        var done = 0
        var failed = 0
        var lastError: String? = null
        try {
            for (chunk in targets.chunked(AiBatch.BATCH_SIZE)) {
                currentCoroutineContext().ensureActive()
                val items = chunk.mapIndexed { index, link ->
                    AiItem(
                        index = index + 1,
                        title = link.title,
                        url = link.openUrl,
                        domain = link.domainLabel,
                        category = link.category,
                    )
                }
                try {
                    val results = repository.classifyChunk(
                        provider = settings.provider,
                        model = settings.model,
                        apiKey = key,
                        items = items,
                        onRetry = { note ->
                            _state.update { it.copy(aiProgress = it.aiProgress?.copy(note = note)) }
                        },
                    )
                    val updates = results.mapNotNull { result ->
                        chunk.getOrNull(result.index - 1)?.let { link ->
                            AiUpdate(link.id, result.category, result.tags, result.summary)
                        }
                    }
                    if (updates.isNotEmpty()) repository.applyAiResults(updates)
                    done += chunk.size
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    failed += chunk.size
                    lastError = AiSecrets.sanitize(t.message ?: "AI 분류에 실패했어요", key)
                    // 키·모델 문제는 다음 묶음도 똑같이 실패하므로 바로 멈춘다.
                    if (t is AiClassifier.AiException && t.status in AUTH_FAILURE_CODES) break
                }
                _state.update {
                    it.copy(aiProgress = it.aiProgress?.copy(done = done, note = null))
                }
                refresh()
            }
        } finally {
            _state.update { it.copy(aiProgress = null) }
        }

        refresh()
        val message = aiResultMessage(done, failed, lastError)
        _state.update {
            it.copy(
                message = if (silent && done == 0 && failed == 0) it.message else message,
            )
        }
    }

    private fun aiResultMessage(done: Int, failed: Int, lastError: String?): String = when {
        done == 0 && failed > 0 -> "AI 분류에 실패했어요: " + (lastError ?: "알 수 없는 오류")
        failed > 0 -> "링크 ${done}개를 AI 로 분류했어요 (${failed}개 실패: ${lastError.orEmpty()})"
        done > 0 -> "링크 ${done}개를 AI 로 분류했어요"
        else -> "AI 로 분류할 링크가 없어요"
    }

    /** 자동 AI 분류가 켜져 있으면 새로 들어온 링크를 조용히 분류한다. */
    private fun maybeAutoClassify() {
        val settings = _state.value.aiSettings
        if (!settings.autoClassify || !settings.hasKey) return
        if (aiJob?.isActive == true || _state.value.aiProgress != null) return
        classifyBatch(AiScope.UNCLASSIFIED, silent = true)
    }

    // ------------------------------------------------------------ 유튜브 재생목록

    /** 재생목록 시트를 열 때 저장된 목록·설정을 읽는다. */
    fun loadPlaylists() {
        viewModelScope.launch {
            val data = repository.playlistData()
            _state.update {
                it.copy(
                    playlists = it.playlists.copy(
                        loaded = true,
                        items = data.items,
                        settings = data.settings,
                    ),
                )
            }
        }
    }

    /** 주소/ID 를 확인하고 재생목록을 등록한 뒤 바로 한 번 동기화한다. */
    fun addPlaylist(input: String, label: String, tag: String, category: String) {
        if (_state.value.playlists.adding) return
        viewModelScope.launch {
            _state.update { it.copy(playlists = it.playlists.copy(adding = true, notice = null)) }
            val result = repository.addPlaylist(input, label, tag, category)
            _state.update {
                it.copy(
                    playlists = it.playlists.copy(
                        loaded = true,
                        adding = false,
                        items = if (result.items.isEmpty()) it.playlists.items else result.items,
                        notice = result.message,
                        noticeIsError = !result.ok,
                    ),
                )
            }
            if (result.added > 0) refresh()
        }
    }

    /** 재생목록 하나 또는 전체를 지금 읽는다. */
    fun syncPlaylists(onlyId: String? = null) {
        val current = _state.value.playlists
        if (current.syncing || (onlyId != null && onlyId in current.busyIds)) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    playlists = it.playlists.copy(
                        syncing = onlyId == null,
                        busyIds = if (onlyId == null) it.playlists.busyIds else it.playlists.busyIds + onlyId,
                        notice = null,
                    ),
                )
            }
            val report = repository.syncPlaylists(onlyId = onlyId, manual = true)
            _state.update {
                it.copy(
                    playlists = it.playlists.copy(
                        loaded = true,
                        syncing = false,
                        busyIds = if (onlyId == null) emptySet() else it.playlists.busyIds - onlyId,
                        items = if (report.items.isEmpty()) it.playlists.items else report.items,
                        notice = syncNotice(report),
                        noticeIsError = report.synced == 0 && report.failed > 0,
                    ),
                )
            }
            if (report.added > 0) refresh()
        }
    }

    private fun syncNotice(report: PlaylistSyncReport): String = when {
        report.failed > 0 && report.synced == 0 -> report.firstError
        report.failed > 0 ->
            "영상 ${report.added}개를 넣었어요. 재생목록 ${report.failed}개는 실패: ${report.firstError}"
        report.skipped && report.items.isEmpty() -> "등록된 재생목록이 없어요."
        report.skipped -> "동기화할 재생목록이 없어요(모두 꺼져 있어요)."
        report.added > 0 -> "영상 ${report.added}개를 보관함에 넣었어요"
        else -> "새 영상이 없어요(이미 보관함에 있거나 새 영상이 없어요)"
    }

    fun setPlaylistEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            val data = repository.setPlaylistEnabled(id, enabled)
            _state.update { it.copy(playlists = it.playlists.copy(items = data.items)) }
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            val removedPlaylistId = _state.value.playlists.items.firstOrNull { it.id == id }?.playlistId
            val data = repository.deletePlaylist(id)
            val clearSelection = removedPlaylistId != null && _state.value.selectedPlaylistId == removedPlaylistId
            _state.update {
                it.copy(
                    playlists = it.playlists.copy(
                        items = data.items,
                        notice = "재생목록 연결을 뺐어요. 이미 보관함에 들어온 영상은 그대로 남아요.",
                        noticeIsError = false,
                    ),
                    selectedPlaylistId = if (clearSelection) null else it.selectedPlaylistId,
                )
            }
            if (clearSelection) refresh()
        }
    }

    fun setPlaylistSettings(settings: PlaylistSettings) {
        viewModelScope.launch {
            val data = repository.savePlaylistSettings(settings)
            _state.update { it.copy(playlists = it.playlists.copy(settings = data.settings)) }
        }
    }

    fun dismissPlaylistNotice() {
        _state.update { it.copy(playlists = it.playlists.copy(notice = null)) }
    }

    /**
     * 앱을 열 때 조용히 한 번 읽는다(설정이 켜져 있고 10분이 지났을 때만).
     * 새 영상이 있을 때만 안내를 띄운다. 알람 예약도 여기서 다시 확인한다.
     */
    private fun syncPlaylistsOnOpen() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { PlaylistScheduler.reschedule(getApplication(), force = false) }
            }
            val report = runCatching { repository.syncPlaylistsOnOpen() }.getOrNull() ?: return@launch
            if (report.added > 0) {
                refresh()
                _state.update {
                    it.copy(
                        message = "유튜브 재생목록에서 영상 ${report.added}개를 새로 넣었어요",
                        playlists = it.playlists.copy(items = report.items),
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------ 업데이트

    fun checkForUpdate(silent: Boolean = false) {
        if (_state.value.updateChecking) return
        viewModelScope.launch {
            _state.update { it.copy(updateChecking = true) }
            val info = updates.check()
            if (info != null) updates.markChecked()
            _state.update {
                it.copy(
                    updateChecking = false,
                    updateInfo = info,
                    message = if (!silent) {
                        if (info == null) "지금이 최신 버전(${updates.currentVersion})이에요" else null
                    } else {
                        it.message
                    },
                )
            }
        }
    }

    fun dismissUpdate() {
        _state.update { it.copy(updateInfo = null) }
    }

    /** 새 버전을 내려받아 설치 화면을 띄운다. */
    fun startUpdate() {
        val info = _state.value.updateInfo ?: return
        if (_state.value.updateProgress != null) return
        if (!updates.canInstall()) {
            updates.openInstallPermissionSettings()
            _state.update {
                it.copy(message = "설정에서 '알 수 없는 앱 설치'를 허용한 뒤 다시 업데이트를 눌러 주세요")
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(updateProgress = 0) }
            val file = updates.download(info) { percent ->
                _state.update { it.copy(updateProgress = percent) }
            }
            _state.update { it.copy(updateProgress = null) }
            if (file == null) {
                _state.update { it.copy(message = "업데이트 파일을 내려받지 못했어요") }
                return@launch
            }
            val opened = updates.install(file)
            if (!opened) {
                _state.update { it.copy(message = "설치 화면을 열지 못했어요. 브라우저로 받아 설치해 주세요") }
            }
        }
    }

    fun openReleasePage() {
        _state.value.updateInfo?.let { updates.openReleasePage(it) }
    }

    // ------------------------------------------------------------ 링크 조작

    fun setRating(link: Link, rating: Int) {
        applyRating(link, LinkMarks.nextRating(link.rating, rating))
    }

    /** 별점을 그대로 저장한다(같은 별을 다시 누르는 되돌리기는 화면에서 판단). */
    fun applyRating(link: Link, rating: Int) {
        val target = LinkMarks.normalizeRating(rating)
        viewModelScope.launch {
            repository.setRating(link.id, target)
            _state.update { current ->
                current.copy(
                    shareSheet = current.shareSheet?.let { sheet ->
                        if (sheet.link.id == link.id) sheet.copy(link = sheet.link.copy(rating = target)) else sheet
                    },
                    message = if (target == 0) "별점을 지웠어요" else "별점 ${target}점으로 표시했어요",
                )
            }
            refresh()
        }
    }

    fun setFlag(link: Link, flag: LinkFlag) {
        viewModelScope.launch {
            repository.setFlag(link.id, flag)
            _state.update { current ->
                current.copy(
                    shareSheet = current.shareSheet?.let { sheet ->
                        if (sheet.link.id == link.id) sheet.copy(link = sheet.link.copy(flag = flag)) else sheet
                    },
                    message = if (flag.isSet) "깃발을 꽂았어요 · ${flag.label}" else "깃발을 뺐어요",
                )
            }
            refresh()
        }
    }

    fun toggleRead(link: Link) {
        val target = !link.isRead
        viewModelScope.launch {
            repository.setRead(link.id, target)
            refresh()
        }
    }

    fun markRead(link: Link) {
        if (link.isRead) return
        viewModelScope.launch {
            repository.setRead(link.id, true)
            refresh()
        }
    }

    fun fetchOne(link: Link) {
        if (link.id in _state.value.fetchingIds) return
        viewModelScope.launch {
            _state.update { it.copy(fetchingIds = it.fetchingIds + link.id) }
            val result = repository.fetchMetadata(link)
            _state.update { it.copy(fetchingIds = it.fetchingIds - link.id) }
            refresh()
            _state.update {
                it.copy(message = if (result.success) "링크 정보를 불러왔어요" else "정보를 가져오지 못했어요")
            }
        }
    }

    /**
     * 보관함 **전체**를 한 번 검토한다 (1.8.1).
     *
     * 1.8.0 까지는 앱을 열 때 40건만 받아 제목·썸네일이 남았다. 이제는
     *  - 검토할 후보를 한 번에 모두 뽑아 두고([FullReview.pendingIds]),
     *  - 40건 묶음으로 나눠 끝까지 한 번씩 확인한다(10건마다 화면을 새로 고침).
     * 후보 목록을 다시 묻지 않으므로, 404·로그인 벽처럼 풀리지 않는 링크가 있어도
     * 같은 링크를 반복해서 잡는 일이 없다. 실패한 링크에는 이번 회차 표시를 남겨
     * 다음 자동 검토에서는 빠지고, ⋮ → `미수집 제목·썸네일 채우기` 로만 다시 잡힌다.
     *
     * @param manual true 면 실패 표시를 먼저 되돌린 뒤 다시 잡는다(수동 채우기).
     */
    private fun startFullReview(manual: Boolean) {
        if (autoFetchJob?.isActive == true) {
            if (manual) _state.update { it.copy(message = "이미 전체 검토가 진행 중이에요") }
            return
        }
        autoFetchJob = viewModelScope.launch {
            if (manual) {
                runCatching { repository.resetUncollected() }
                // 유튜브 썸네일은 주소만으로 정해지므로 네트워크를 쓰기 전에 먼저 채운다.
                runCatching { repository.backfillOfflineThumbnails() }
            }
            val ids = runCatching { repository.pendingIds(includeFailed = manual) }.getOrDefault(emptyList())
            if (ids.isEmpty()) {
                if (manual) {
                    refresh()
                    _state.update { it.copy(message = "다시 채울 링크가 없어요") }
                }
                _state.update { it.copy(autoFetch = null) }
                return@launch
            }

            val total = ids.size
            _state.update { it.copy(autoFetch = AutoFetchProgress(0, total)) }
            val finished = AtomicInteger(0)
            val improved = AtomicInteger(0)
            try {
                for (batch in FullReview.batches(ids, AUTO_FETCH_BATCH)) {
                    if (!isActive) break
                    val rows = withContext(Dispatchers.IO) { repository.linksByIds(batch) }
                    // 10건마다 화면을 새로 고쳐, 제목·최종 도메인·썸네일이 실시간으로 나타나게 한다.
                    for (chunk in rows.chunked(REFRESH_EVERY)) {
                        if (!isActive) break
                        val gate = Semaphore(AUTO_FETCH_CONCURRENCY)
                        coroutineScope {
                            chunk.map { link ->
                                async {
                                    gate.withPermit {
                                        if (!isActive) return@withPermit
                                        _state.update { s ->
                                            s.copy(fetchingIds = s.fetchingIds + link.id)
                                        }
                                        val ok = try {
                                            repository.fetchMetadata(link).success
                                        } finally {
                                            _state.update { s ->
                                                s.copy(fetchingIds = s.fetchingIds - link.id)
                                            }
                                        }
                                        if (ok) improved.incrementAndGet()
                                    }
                                }
                            }.awaitAll()
                        }
                        finished.addAndGet(chunk.size)
                        _state.update { it.copy(autoFetch = AutoFetchProgress(finished.get(), total)) }
                        refresh()
                    }
                    // 확인하는 사이 다른 링크로 합쳐져 사라진 건은 건너뛴 것으로 세어
                    // 진행률이 100% 에서 멈춰 보이지 않게 한다.
                    val vanished = batch.size - rows.size
                    if (vanished > 0) {
                        finished.addAndGet(vanished)
                        _state.update { it.copy(autoFetch = AutoFetchProgress(finished.get(), total)) }
                    }
                }
            } finally {
                // 중단되었을 때도 카드의 로딩 표시는 반드시 뗀다.
                _state.update { it.copy(fetchingIds = emptySet()) }
            }
            if (!isActive) return@launch

            refresh()
            val improvedCount = improved.get()
            val remaining = runCatching { repository.incompleteCount() }.getOrDefault(0)
            _state.update {
                it.copy(
                    autoFetch = null,
                    message = if (improvedCount > 0 || manual) {
                        FullReview.doneMessage(improvedCount, remaining)
                    } else {
                        it.message
                    },
                )
            }
            maybeAutoClassify()
        }
    }

    /** 앱을 열 때·가져오기 직후: 남은 미수집 링크를 40건에서 멈추지 않고 끝까지 검토한다. */
    fun startAutoFetch() {
        startFullReview(manual = false)
    }

    /**
     * ⋮ 메뉴의 `미수집 제목·썸네일 채우기` (1.8.0, 1.8.1 에서 전체 검토로).
     *
     * 누르면 제목·썸네일이 비었거나 짧은 주소로 남은 링크의 실패 표시(`fetched_at`·`image_tried_at`)를
     * 되돌리고, 보관함 **전체**를 처음부터 끝까지 다시 확인한다.
     */
    fun fillMissing() {
        startFullReview(manual = true)
    }

    /** 제목·썸네일이 비어 있는 링크의 실패 표시를 되돌리고 전체를 다시 채운다. */
    fun retryUncollected() {
        startFullReview(manual = true)
    }

    fun stopAutoFetch() {
        autoFetchJob?.cancel()
        autoFetchJob = null
        _state.update { it.copy(autoFetch = null, fetchingIds = emptySet()) }
    }

    // ------------------------------------------------------------ .txt 가져오기

    /** 파일 선택기에서 고른 .txt 를 가져온다. */
    fun importFiles(uris: List<Uri>, label: String? = null) {
        if (uris.isEmpty()) return
        if (_state.value.importing) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true) }
            val result = repository.importFiles(uris)
            _state.update { it.copy(importing = false) }
            afterImport(result, label ?: uris.firstOrNull()?.lastPathSegment)
        }
    }

    /**
     * `+` 로 붙여넣은 글을 보관함에 넣는다(1.8.4).
     *
     * 다른 앱의 '공유하기'를 거치지 않고, 클립보드에 복사해 둔 링크를 그대로 넣는 경로다.
     * 여러 줄·여러 링크가 섞여 있으면 그 안의 링크를 모두 넣고, 넣은 뒤에는 기존 수집 큐로
     * 이어 제목·썸네일을 바로 받아 온다([startAutoFetch]).
     */
    fun addPasted(text: String) {
        val value = text.trim()
        if (value.isBlank()) {
            _state.update { it.copy(message = "링크를 붙여넣어 주세요") }
            return
        }
        if (PasteLinks.urls(value).isEmpty()) {
            _state.update { it.copy(message = "붙여넣은 글에서 링크를 찾지 못했어요") }
            return
        }
        if (_state.value.importing) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true) }
            val result = repository.importText(value)
            _state.update { it.copy(importing = false) }
            afterImport(result, null)
        }
    }

    /** 공유하기로 들어온 텍스트·파일. 여러 링크/대화 형식이면 통째로 가져오고, 한 링크면 기존처럼 저장한다. */
    fun handleShared(
        text: String,
        subject: String?,
        uris: List<Uri> = emptyList(),
        label: String? = null,
    ) {
        viewModelScope.launch {
            if (uris.isNotEmpty()) {
                _state.update { it.copy(importing = true) }
                val result = repository.importFiles(uris)
                _state.update { it.copy(importing = false) }
                if (result.urlCount > 0) {
                    afterImport(result, label ?: uris.firstOrNull()?.lastPathSegment)
                    return@launch
                }
                // 파일에서 링크를 못 찾았고 공유된 텍스트가 있으면 그쪽으로 넘어간다.
                if (text.isNotBlank() && UrlHint.hasBulk(text)) {
                    afterImport(repository.importText(text), null)
                    return@launch
                }
                if (text.isNotBlank()) {
                    saveSingleShared(text, subject)
                } else {
                    _state.update { it.copy(message = result.error ?: "공유한 파일에서 링크를 찾지 못했어요") }
                }
                return@launch
            }
            if (text.isBlank()) return@launch
            if (UrlHint.hasBulk(text)) {
                _state.update { it.copy(importing = true) }
                val result = repository.importText(text)
                _state.update { it.copy(importing = false) }
                afterImport(result, null)
            } else {
                saveSingleShared(text, subject)
            }
        }
    }

    private suspend fun saveSingleShared(text: String, subject: String?) {
        val (link, existed) = repository.saveShared(text, subject)
        if (link == null) {
            _state.update { it.copy(message = "공유된 내용에서 링크를 찾지 못했어요") }
            return
        }
        refresh()
        _state.update { it.copy(shareSheet = ShareSheet(link, existed)) }
        if (!link.hasTitle) {
            _state.update { it.copy(fetchingIds = it.fetchingIds + link.id) }
            val result = repository.fetchMetadata(link)
            _state.update { it.copy(fetchingIds = it.fetchingIds - link.id) }
            refresh()
            result.link?.let { updated ->
                _state.update { s ->
                    if (s.shareSheet?.link?.id == updated.id) {
                        s.copy(shareSheet = s.shareSheet?.copy(link = updated))
                    } else {
                        s
                    }
                }
            }
            maybeAutoClassify()
        }
    }

    /** 가져오기 결과를 화면에 알리고, 제목 없는 링크는 기존 수집 큐로 이어 준다. */
    private suspend fun afterImport(result: ImportResult, label: String?) {
        if (!result.hasLinks) {
            _state.update { it.copy(message = result.error ?: "텍스트에서 링크를 찾지 못했어요") }
            return
        }
        refresh()
        _state.update {
            it.copy(
                importSummary = ImportSummary(
                    added = result.added,
                    duplicates = result.duplicates,
                    found = result.urlCount,
                    conversationFormat = result.conversationFormat,
                    label = label,
                    backupFormat = result.backupFormat,
                ),
            )
        }
        if (result.added > 0) startAutoFetch()
    }

    fun dismissImportSummary() {
        _state.update { it.copy(importSummary = null) }
    }

    fun dismissShareSheet() {
        _state.update { it.copy(shareSheet = null) }
    }

    fun saveNote(link: Link, note: String) {
        viewModelScope.launch {
            repository.setNote(link.id, note)
            refresh()
            _state.update { it.copy(message = "메모를 저장했어요") }
        }
    }

    fun deleteLink(link: Link) {
        viewModelScope.launch {
            repository.delete(link.id)
            refresh()
            _state.update { it.copy(message = "링크를 삭제했어요") }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            val changed = repository.markAllReadCount()
            refresh()
            _state.update { it.copy(message = "링크 ${changed}개를 읽음으로 표시했어요") }
        }
    }

    /** 내보낼 링크: 현재 필터/검색 결과 또는 보관함 전체. */
    suspend fun exportLinks(currentOnly: Boolean): List<Link> =
        if (currentOnly) _state.value.links else repository.query(LinkQuery())

    /** 형식별 내보내기 본문. JSON 은 백업(복원용), TXT·Markdown 은 사람이 읽는 목록. */
    suspend fun buildExport(format: ExportFormat, currentOnly: Boolean): String {
        val links = exportLinks(currentOnly)
        return when (format) {
            ExportFormat.JSON -> repository.exportBackupJson(links)
            ExportFormat.TXT -> repository.exportText(links)
            ExportFormat.MARKDOWN -> repository.exportMarkdown(links)
        }
    }

    /** 파일 이름에 쓸 시각 (예: 20261209-1402). */
    fun fileStamp(): String = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.KOREA).format(java.util.Date())

    suspend fun buildExportJson(): String = repository.exportBackupJson(repository.query(LinkQuery()))

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun showMessage(text: String) {
        _state.update { it.copy(message = text) }
    }

    /** 공유된 텍스트를 한 건으로 저장할지, 통째로 가져올지 판단한다. */
    private object UrlHint {
        private val URL_RE = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

        fun hasBulk(text: String): Boolean {
            if (TxtParser.looksLikeConversation(text)) return true
            return URL_RE.findAll(text).map { it.value.lowercase() }.distinct().count() >= 2
        }
    }

    companion object {
        /** 다시 시도해도 같은 결과인 응답 코드(키·모델 문제) */
        private val AUTH_FAILURE_CODES = setOf(400, 401, 403, 404)

        /** 제목을 동시에 받아 오는 개수. 사이트에 부담을 주지 않을 만큼만. */
        private const val AUTO_FETCH_CONCURRENCY = 6

        /** 앱을 열 때 제목을 채우는 묶음 크기(1.7.0 에서 30 → 40). */
        private const val AUTO_FETCH_BATCH = 40

        /** 화면을 새로 고치는 간격(건수). 1.8.1 에서 5 → 10 으로, 묶음(40) 안에서도 한 번 더 갱신한다. */
        private const val REFRESH_EVERY = 10

        private const val KEY_VIEW_MODE = "view_mode"
        private const val KEY_SORT = "sort"
        private const val KEY_QUICK_FILTER = "quick_filter_expanded"
    }
}
