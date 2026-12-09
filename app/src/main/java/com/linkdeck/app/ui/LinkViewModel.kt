package com.linkdeck.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.linkdeck.app.LinkDeckApp
import com.linkdeck.app.data.ClassifyRule
import com.linkdeck.app.data.DomainState
import com.linkdeck.app.data.ImportResult
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkCounts
import com.linkdeck.app.data.LinkFilter
import com.linkdeck.app.data.LinkQuery
import com.linkdeck.app.data.TxtParser
import com.linkdeck.app.data.UpdateManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AutoFetchProgress(val done: Int, val total: Int)

data class ShareSheet(val link: Link, val alreadySaved: Boolean)

/** .txt 가져오기 결과 요약 */
data class ImportSummary(
    val added: Int,
    val duplicates: Int,
    val found: Int,
    val conversationFormat: Boolean,
    val label: String? = null,
)

data class UiState(
    val loading: Boolean = true,
    val links: List<Link> = emptyList(),
    val counts: LinkCounts = LinkCounts(),
    val filter: LinkFilter = LinkFilter.All,
    val query: String = "",
    val descending: Boolean = true,
    val includeDomains: Set<String> = emptySet(),
    val excludeDomains: Set<String> = emptySet(),
    val domains: List<Pair<String, Int>> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val sourceCounts: Map<String, Int> = emptyMap(),
    val rules: List<ClassifyRule> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val fetchingIds: Set<String> = emptySet(),
    val autoFetch: AutoFetchProgress? = null,
    val importing: Boolean = false,
    val reclassifying: Boolean = false,
    val importSummary: ImportSummary? = null,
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
}

class LinkViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as LinkDeckApp).repository
    private val updates = UpdateManager(application)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var autoFetchJob: Job? = null

    init {
        viewModelScope.launch { bootstrap() }
    }

    private suspend fun bootstrap() {
        _state.update { it.copy(loading = true, recentSearches = repository.recentSearches(), rules = repository.rules()) }
        // 보관함은 빈 상태로 시작한다. 첫 실행 시 채우는 시드 데이터는 없다.
        refresh()
        _state.update { it.copy(loading = false) }
        startAutoFetch(limit = 30)
        if (updates.isCheckDue()) checkForUpdate(silent = true)
    }

    suspend fun refresh() {
        val snapshot = _state.value
        val links = repository.query(
            LinkQuery(
                filter = snapshot.filter,
                search = snapshot.query,
                descending = snapshot.descending,
                includeDomains = snapshot.includeDomains,
                excludeDomains = snapshot.excludeDomains,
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
        if (_state.value.filter.key == filter.key) return
        _state.update { it.copy(filter = filter) }
        viewModelScope.launch { refresh() }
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

    fun toggleSort() {
        _state.update { it.copy(descending = !it.descending) }
        viewModelScope.launch { refresh() }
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

    fun toggleFavorite(link: Link) {
        val target = !link.isFavorite
        viewModelScope.launch {
            repository.setFavorite(link.id, target)
            _state.update { current ->
                current.copy(
                    shareSheet = current.shareSheet?.let { sheet ->
                        if (sheet.link.id == link.id) {
                            sheet.copy(link = sheet.link.copy(isFavorite = target))
                        } else {
                            sheet
                        }
                    },
                    message = if (target) "즐겨찾기에 추가했어요" else "즐겨찾기에서 뺄어요",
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

    /** 제목이 비어 있는 링크를 조금씩 자동으로 채운다 (앱이 열려 있는 동안만). */
    fun startAutoFetch(limit: Int = 30) {
        if (autoFetchJob?.isActive == true) return
        autoFetchJob = viewModelScope.launch {
            val pending = repository.pending(limit)
            if (pending.isEmpty()) return@launch
            _state.update { it.copy(autoFetch = AutoFetchProgress(0, pending.size)) }
            var done = 0
            var success = 0
            for (link in pending) {
                if (!isActive) break
                _state.update { it.copy(fetchingIds = it.fetchingIds + link.id) }
                val result = repository.fetchMetadata(link)
                if (result.success) success++
                _state.update { it.copy(fetchingIds = it.fetchingIds - link.id) }
                done++
                _state.update { it.copy(autoFetch = AutoFetchProgress(done, pending.size)) }
                if (done % 5 == 0) refresh()
                delay(350)
            }
            refresh()
            _state.update {
                it.copy(
                    autoFetch = null,
                    message = if (success > 0) "제목 ${success}개를 새로 불러왔어요" else null,
                )
            }
        }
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
                ),
            )
        }
        if (result.added > 0) startAutoFetch(limit = 30)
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

    suspend fun buildExportJson(): String = repository.exportJson()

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
}
