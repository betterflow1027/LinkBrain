package com.linkdeck.app.ui

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkdeck.app.data.Classifier
import com.linkdeck.app.data.ClassifyRule
import com.linkdeck.app.data.DomainState
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkFilter
import com.linkdeck.app.data.SearchQuery
import com.linkdeck.app.data.UpdateManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val IncludeColor = Color(0xFF0E9F6E)
private val ExcludeColor = Color(0xFFE53935)

private enum class ValuePicker { None, Site, NotSite, Category, NotCategory }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkDeckScreen(viewModel: LinkViewModel, onOpenUrl: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var noteTarget by remember { mutableStateOf<Link?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var domainSheetOpen by remember { mutableStateOf(false) }
    var rulesSheetOpen by remember { mutableStateOf(false) }
    var aiSheetOpen by remember { mutableStateOf(false) }
    var builderOpen by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(ValuePicker.None) }
    var updateNotesOpen by remember { mutableStateOf(false) }
    var queryField by remember { mutableStateOf(TextFieldValue(state.query)) }
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(state.query) {
        if (state.query != queryField.text) {
            queryField = TextFieldValue(state.query, TextRange(state.query.length))
        }
    }

    fun displayName(uri: android.net.Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFiles(listOf(uri), displayName(uri))
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = runCatching { viewModel.buildExportJson() }.getOrNull()
                val ok = json != null && runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
                viewModel.showMessage(if (ok) "JSON 파일로 내보냈어요" else "내보내기에 실패했어요")
            }
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        viewModel.showMessage("주소를 복사했어요")
    }

    fun share(link: Link) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, link.openUrl)
            if (link.hasTitle) putExtra(Intent.EXTRA_SUBJECT, link.title)
        }
        context.startActivity(Intent.createChooser(send, "링크 공유"))
    }

    fun openLink(link: Link) {
        viewModel.markRead(link)
        if (state.query.isNotBlank()) viewModel.recordSearch(state.query)
        onOpenUrl(link.openUrl)
    }

    /** 검색창에 토큰을 끼워 넣고 커서를 옮긴다. */
    fun insertToken(token: String, cursorBack: Int = 0) {
        val text = queryField.text
        val selection = queryField.selection
        val start = if (selection.start < 0) text.length else selection.start
        val end = if (selection.end < 0) text.length else selection.end
        val before = text.substring(0, minOf(start, end))
        val after = text.substring(maxOf(start, end))
        val needsSpace = before.isNotEmpty() && !before.last().isWhitespace()
        val insert = (if (needsSpace) " " else "") + token
        val newText = before + insert + after
        val cursor = (before.length + insert.length - cursorBack).coerceAtLeast(0)
        queryField = TextFieldValue(newText, TextRange(cursor))
        viewModel.onQueryChange(newText)
        runCatching { searchFocus.requestFocus() }
    }

    fun launchImportPicker() {
        runCatching { importLauncher.launch(arrayOf("text/plain", "text/*", "application/octet-stream")) }
            .onFailure { viewModel.showMessage("파일 선택기를 열지 못했어요") }
    }

    val searchVisible = searchFocused || state.query.isNotBlank()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Text(
                        text = "LinkDeck",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(onClick = ::launchImportPicker) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = ".txt 가져오기")
                    }
                    IconButton(onClick = { viewModel.startAutoFetch(30) }) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "제목 불러오기")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "더 보기")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(".txt 파일 가져오기") },
                                leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    launchImportPicker()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("자동 분류 규칙") },
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.loadRules()
                                    rulesSheetOpen = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("AI 자동 분류 설정") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.loadAiSettings()
                                    aiSheetOpen = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("도메인 필터 전체") },
                                leadingIcon = { Icon(Icons.Rounded.ExpandMore, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    domainSheetOpen = true
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("모두 읽음으로 표시") },
                                leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.markAllRead()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("제목 없는 링크 40개 정보 불러오기") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.startAutoFetch(40)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("JSON으로 내보내기") },
                                leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.KOREA).format(Date())
                                    exportLauncher.launch("linkdeck-$stamp.json")
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (state.updateChecking) "업데이트 확인 중…" else "업데이트 확인",
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                                enabled = !state.updateChecking,
                                onClick = {
                                    menuOpen = false
                                    viewModel.checkForUpdate()
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            state.updateInfo?.let { info ->
                UpdateBanner(
                    version = info.version,
                    progress = state.updateProgress,
                    onUpdate = viewModel::startUpdate,
                    onNotes = { updateNotesOpen = true },
                    onDismiss = viewModel::dismissUpdate,
                )
            }

            if (state.counts.total > 0 || state.query.isNotBlank() || state.includeDomains.isNotEmpty() ||
                state.excludeDomains.isNotEmpty()
            ) {
                SummaryRow(
                    total = state.counts.total,
                    unread = state.counts.unread,
                    favorites = state.counts.favorites,
                    filter = state.filter,
                    onSelect = viewModel::selectFilter,
                )

                SearchRow(
                    value = queryField,
                    onValueChange = {
                        queryField = it
                        viewModel.onQueryChange(it.text)
                    },
                    descending = state.descending,
                    onToggleSort = viewModel::toggleSort,
                    onOpenBuilder = { builderOpen = true },
                    modifier = Modifier.focusRequester(searchFocus),
                    onFocusChanged = { searchFocused = it },
                    onSearch = { viewModel.recordSearch(queryField.text) },
                )

                if (searchVisible) {
                    QuickSearchBar(
                        picker = picker,
                        domains = state.domains,
                        recentSearches = state.recentSearches,
                        onToken = { token, cursorBack -> insertToken(token, cursorBack) },
                        onPickValues = { kind -> picker = kind },
                        onValue = { value ->
                            val token = when (picker) {
                                ValuePicker.Site -> "site:$value "
                                ValuePicker.NotSite -> "-site:$value "
                                ValuePicker.Category -> "cat:$value "
                                ValuePicker.NotCategory -> "-cat:$value "
                                ValuePicker.None -> ""
                            }
                            if (token.isNotEmpty()) insertToken(token)
                            picker = ValuePicker.None
                        },
                        onRecent = { recent ->
                            queryField = TextFieldValue(recent, TextRange(recent.length))
                            viewModel.applyQuery(recent, remember = false)
                        },
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearRecents = viewModel::clearRecentSearches,
                    )
                }

                FilterChipsRow(
                    current = state.filter,
                    sourceCounts = state.sourceCounts,
                    categoryCounts = state.categoryCounts,
                    onSelect = viewModel::selectFilter,
                )

                DomainChipsRow(
                    domains = state.domains,
                    domainState = state::domainState,
                    onCycle = viewModel::cycleDomain,
                    onOpenAll = { domainSheetOpen = true },
                )

                val autoFetch = state.autoFetch
                if (autoFetch != null) {
                    FetchBanner(progress = autoFetch, onStop = viewModel::stopAutoFetch)
                }
                state.aiProgress?.let { progress ->
                    AiProgressBanner(progress = progress, onStop = viewModel::stopAiBatch)
                }
                if (state.importing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.loading -> LoadingState()
                    state.links.isEmpty() -> EmptyState(
                        emptyLibrary = state.counts.total == 0 && state.query.isBlank(),
                        onImport = ::launchImportPicker,
                        onClearFilters = {
                            viewModel.applyQuery("", remember = false)
                            viewModel.clearDomainFilters()
                            viewModel.selectFilter(LinkFilter.All)
                        },
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(items = state.links, key = { it.id }) { link ->
                            LinkCardItem(
                                link = link,
                                fetching = link.id in state.fetchingIds,
                                aiBusy = link.id in state.aiBusyIds,
                                onOpen = { openLink(link) },
                                onToggleFavorite = { viewModel.toggleFavorite(link) },
                                onToggleRead = { viewModel.toggleRead(link) },
                                onFetch = { viewModel.fetchOne(link) },
                                onAiClassify = { viewModel.classifyOne(link) },
                                onCopy = { copy(link.openUrl) },
                                onShare = { share(link) },
                                onNote = { noteTarget = link },
                            )
                        }
                    }
                }
            }
        }
    }

    if (domainSheetOpen) {
        DomainFilterSheet(
            domains = state.domains,
            domainState = state::domainState,
            onSet = viewModel::setDomainState,
            onClear = viewModel::clearDomainFilters,
            onDismiss = { domainSheetOpen = false },
        )
    }

    if (rulesSheetOpen) {
        RulesSheet(
            rules = state.rules,
            reclassifying = state.reclassifying,
            onAdd = viewModel::addRule,
            onDelete = viewModel::deleteRule,
            onReclassify = viewModel::reclassifyAll,
            onDismiss = { rulesSheetOpen = false },
        )
    }

    if (aiSheetOpen) {
        AiSettingsSheet(
            settings = state.aiSettings,
            progress = state.aiProgress,
            onSelectProvider = viewModel::selectAiProvider,
            onModelChange = viewModel::setAiModel,
            onSaveKey = viewModel::saveAiKey,
            onDeleteKey = viewModel::deleteAiKey,
            onTest = viewModel::testAiConnection,
            onToggleAuto = viewModel::setAiAutoClassify,
            onRun = { scope -> viewModel.classifyBatch(scope) },
            onStop = viewModel::stopAiBatch,
            onDismiss = { aiSheetOpen = false },
        )
    }

    if (builderOpen) {
        SearchBuilderSheet(
            initialQuery = state.query,
            domains = state.domains,
            onApply = { query ->
                builderOpen = false
                queryField = TextFieldValue(query, TextRange(query.length))
                viewModel.applyQuery(query)
            },
            onDismiss = { builderOpen = false },
        )
    }

    state.importSummary?.let { summary ->
        ImportResultSheet(summary = summary, onDismiss = viewModel::dismissImportSummary)
    }

    if (updateNotesOpen) {
        state.updateInfo?.let { info ->
            UpdateNotesDialog(
                info = info,
                onUpdate = {
                    updateNotesOpen = false
                    viewModel.startUpdate()
                },
                onReleasePage = {
                    updateNotesOpen = false
                    viewModel.openReleasePage()
                },
                onDismiss = { updateNotesOpen = false },
            )
        }
    }

    state.shareSheet?.let { sheet ->
        ShareResultSheet(
            sheet = sheet,
            fetching = sheet.link.id in state.fetchingIds,
            onDismiss = viewModel::dismissShareSheet,
            onOpen = { openLink(sheet.link) },
            onToggleFavorite = { viewModel.toggleFavorite(sheet.link) },
            onCopy = { copy(sheet.link.openUrl) },
        )
    }

    noteTarget?.let { link ->
        NoteDialog(
            link = link,
            onDismiss = { noteTarget = null },
            onSave = { note ->
                viewModel.saveNote(link, note)
                noteTarget = null
            },
        )
    }
}

// ---------------------------------------------------------------- 요약 / 검색

@Composable
private fun SummaryRow(
    total: Int,
    unread: Int,
    favorites: Int,
    filter: LinkFilter,
    onSelect: (LinkFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            label = "전체",
            value = total,
            selected = filter is LinkFilter.All,
            accent = MaterialTheme.colorScheme.primary,
            onClick = { onSelect(LinkFilter.All) },
        )
        StatCard(
            modifier = Modifier.weight(1f),
            label = "안 읽음",
            value = unread,
            selected = filter is LinkFilter.Unread,
            accent = Color(0xFFE07B00),
            onClick = { onSelect(LinkFilter.Unread) },
        )
        StatCard(
            modifier = Modifier.weight(1f),
            label = "즐겨찾기",
            value = favorites,
            selected = filter is LinkFilter.Favorites,
            accent = Color(0xFFF5A623),
            onClick = { onSelect(LinkFilter.Favorites) },
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    value: Int,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accent.copy(alpha = 0.16f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = "%,d".format(value),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchRow(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    descending: Boolean,
    onToggleSort: () -> Unit,
    onOpenBuilder: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusChanged: (Boolean) -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .weight(1f)
                .onFocusChanged { onFocusChanged(it.isFocused) },
            placeholder = { Text("검색 · site: cat: is: \"\" OR -") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (value.text.isNotEmpty()) {
                    IconButton(onClick = { onValueChange(TextFieldValue("")) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "검색어 지우기")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            textStyle = MaterialTheme.typography.bodyMedium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        )
        Spacer(Modifier.width(6.dp))
        Card(
            onClick = onOpenBuilder,
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "검색 빌더",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "빌더",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Card(
            onClick = onToggleSort,
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "정렬 변경",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (descending) "최신순" else "오래된순",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun QuickSearchBar(
    picker: ValuePicker,
    domains: List<Pair<String, Int>>,
    recentSearches: List<String>,
    onToken: (String, Int) -> Unit,
    onPickValues: (ValuePicker) -> Unit,
    onValue: (String) -> Unit,
    onRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecents: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (recentSearches.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    Text(
                        text = "최근",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                items(items = recentSearches, key = { it }) { recent ->
                    InputChip(
                        selected = false,
                        onClick = { onRecent(recent) },
                        label = {
                            Text(
                                text = recent,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onRemoveRecent(recent) },
                                modifier = Modifier.size(20.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "최근 검색 삭제",
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                    )
                }
                item {
                    TextButton(onClick = onClearRecents) {
                        Text("지우기", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item { QuickChip("site:", picker == ValuePicker.Site) { onPickValues(ValuePicker.Site) } }
            item { QuickChip("-site:", picker == ValuePicker.NotSite) { onPickValues(ValuePicker.NotSite) } }
            item { QuickChip("cat:", picker == ValuePicker.Category) { onPickValues(ValuePicker.Category) } }
            item { QuickChip("-cat:", picker == ValuePicker.NotCategory) { onPickValues(ValuePicker.NotCategory) } }
            item { QuickChip("is:unread") { onToken("is:unread ", 0) } }
            item { QuickChip("is:read") { onToken("is:read ", 0) } }
            item { QuickChip("is:star") { onToken("is:star ", 0) } }
            item { QuickChip("-is:star") { onToken("-is:star ", 0) } }
            item { QuickChip("OR") { onToken("OR ", 0) } }
            item { QuickChip("-") { onToken("-", 0) } }
            item { QuickChip("\"\"") { onToken("\"\"", 1) } }
        }

        when (picker) {
            ValuePicker.Site, ValuePicker.NotSite -> {
                ValueRow(
                    title = if (picker == ValuePicker.Site) "포함할 도메인" else "제외할 도메인",
                    values = domains.take(40).map { it.first },
                    onValue = onValue,
                )
            }
            ValuePicker.Category, ValuePicker.NotCategory -> {
                ValueRow(
                    title = if (picker == ValuePicker.Category) "포함할 카테고리" else "제외할 카테고리",
                    values = Classifier.CATEGORIES,
                    onValue = onValue,
                )
            }
            ValuePicker.None -> Unit
        }
    }
}

@Composable
private fun QuickChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

@Composable
private fun ValueRow(title: String, values: List<String>, onValue: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(
            text = "$title · 탭하면 바로 들어가요",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 2.dp),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items = values, key = { it }) { value ->
                AssistChip(
                    onClick = { onValue(value) },
                    label = {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = AssistChipDefaults.assistChipColors(
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 필터 칩

@Composable
private fun FilterChipsRow(
    current: LinkFilter,
    sourceCounts: Map<String, Int>,
    categoryCounts: Map<String, Int>,
    onSelect: (LinkFilter) -> Unit,
) {
    val sources = remember(sourceCounts) {
        listOf("GeekNews", "YouTube", "GitHub", "X", "Threads", "Reddit", "WikiDocs",
            "파이토치 한국", "브런치", "네이버 블로그", "티스토리")
            .filter { (sourceCounts[it] ?: 0) > 0 }
    }
    val categories = remember(categoryCounts) {
        Classifier.CATEGORIES.filter { (categoryCounts[it] ?: 0) > 0 }
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val chips = buildList {
            add(LinkFilter.All)
            add(LinkFilter.Favorites)
            add(LinkFilter.Unread)
            sources.forEach { add(LinkFilter.BySource(it)) }
            categories.forEach { add(LinkFilter.ByCategory(it)) }
        }
        items(items = chips, key = { it.key }) { filter ->
            FilterChip(
                selected = filter.key == current.key,
                onClick = { onSelect(filter) },
                label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@Composable
private fun DomainChipsRow(
    domains: List<Pair<String, Int>>,
    domainState: (String) -> DomainState,
    onCycle: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    val top = remember(domains) { domains.take(10) }
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            AssistChip(
                onClick = onOpenAll,
                label = { Text("도메인 전체", style = MaterialTheme.typography.labelMedium) },
                trailingIcon = {
                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                shape = RoundedCornerShape(50),
            )
        }
        items(items = top, key = { it.first }) { (domain, count) ->
            DomainChip(
                domain = domain,
                count = count,
                state = domainState(domain),
                onClick = { onCycle(domain) },
            )
        }
    }
}

@Composable
private fun DomainChip(domain: String, count: Int, state: DomainState, onClick: () -> Unit) {
    val accent = when (state) {
        DomainState.Include -> IncludeColor
        DomainState.Exclude -> ExcludeColor
        DomainState.None -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    FilterChip(
        selected = state != DomainState.None,
        onClick = onClick,
        leadingIcon = {
            when (state) {
                DomainState.Include -> Icon(
                    Icons.Rounded.Add, contentDescription = "포함", modifier = Modifier.size(14.dp), tint = accent,
                )
                DomainState.Exclude -> Icon(
                    Icons.Rounded.Remove, contentDescription = "제외", modifier = Modifier.size(14.dp), tint = accent,
                )
                DomainState.None -> Unit
            }
        },
        label = {
            Text(
                text = if (count > 0) "$domain $count" else domain,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                color = if (state == DomainState.None) MaterialTheme.colorScheme.onSurfaceVariant else accent,
            )
        },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.14f),
        ),
    )
}

// ---------------------------------------------------------------- 시트들

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DomainFilterSheet(
    domains: List<Pair<String, Int>>,
    domainState: (String) -> DomainState,
    onSet: (String, DomainState) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("도메인 필터", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "+ 포함만 보기 / - 제외하고 보기. 탭으로 바로 바꿀 수 있어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onClear) { Text("모두 해제") }
            }
            Spacer(Modifier.height(6.dp))
            if (domains.isEmpty()) {
                Text(
                    "아직 도메인이 없어요. .txt 를 가져오면 여기에 쌓여요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    items(items = domains, key = { it.first }) { (domain, count) ->
                        val state = domainState(domain)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            StateChip("+", state == DomainState.Include, IncludeColor) {
                                onSet(domain, if (state == DomainState.Include) DomainState.None else DomainState.Include)
                            }
                            Spacer(Modifier.width(4.dp))
                            StateChip("-", state == DomainState.Exclude, ExcludeColor) {
                                onSet(domain, if (state == DomainState.Exclude) DomainState.None else DomainState.Exclude)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StateChip(label: String, active: Boolean, accent: Color, onClick: () -> Unit) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RulesSheet(
    rules: List<ClassifyRule>,
    reclassifying: Boolean,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onReclassify: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyword by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Classifier.CATEGORIES.first()) }
    var categoryMenu by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Text("자동 분류 규칙", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "도메인·경로와 제목/설명 키워드로 먼저 분류하고, 아래 규칙이 걸리면 그 카테고리로 덮어써요. " +
                    "규칙은 링크의 제목·설명·도메인·주소에 그 단어가 들어 있을 때 적용됩니다.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it.take(40) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("키워드 (예: 부동산)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box {
                    OutlinedButton(onClick = { categoryMenu = true }) {
                        Text(category, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        Classifier.CATEGORIES.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item) },
                                onClick = {
                                    category = item
                                    categoryMenu = false
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Button(
                    onClick = {
                        if (keyword.isNotBlank()) {
                            onAdd(keyword.trim(), category)
                            keyword = ""
                        }
                    },
                    enabled = keyword.isNotBlank(),
                ) { Text("규칙 추가") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onReclassify, enabled = !reclassifying) {
                    if (reclassifying) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("기존 링크 일괄 재분류")
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text(
                text = "내 규칙 ${rules.size}개",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (rules.isEmpty()) {
                Text(
                    "아직 규칙이 없어요. 예: '부동산' → 금융·주식",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                rules.forEach { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rule.keyword,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = rule.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        IconButton(onClick = { onDelete(rule.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "규칙 삭제", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBuilderSheet(
    initialQuery: String,
    domains: List<Pair<String, Int>>,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val seed = remember(initialQuery) { BuilderSeed.from(initialQuery) }
    var includeSites by remember { mutableStateOf(seed.sites.toSet()) }
    var excludeSites by remember { mutableStateOf(seed.notSites.toSet()) }
    var includeCats by remember { mutableStateOf(seed.categories.toSet()) }
    var excludeCats by remember { mutableStateOf(seed.notCategories.toSet()) }
    var unread by remember { mutableStateOf(seed.unread) }
    var starred by remember { mutableStateOf(seed.starred) }
    var words by remember { mutableStateOf(seed.terms.joinToString(" ")) }
    var excludedWords by remember { mutableStateOf(seed.negations.joinToString(" ")) }
    var orMode by remember { mutableStateOf(false) }

    fun buildQuery(): String {
        val parts = ArrayList<String>()
        includeSites.forEach { parts.add("site:$it") }
        excludeSites.forEach { parts.add("-site:$it") }
        includeCats.forEach { parts.add("cat:$it") }
        excludeCats.forEach { parts.add("-cat:$it") }
        unread?.let { parts.add(if (it) "is:unread" else "is:read") }
        starred?.let { parts.add(if (it) "is:star" else "-is:star") }
        val wordList = words.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (wordList.isNotEmpty()) {
            parts.add(if (orMode && wordList.size > 1) wordList.joinToString(" OR ") else wordList.joinToString(" "))
        }
        excludedWords.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.forEach {
            parts.add("-" + it.removePrefix("-"))
        }
        return parts.joinToString(" ")
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Text("검색 빌더", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "키보드 없이 탭으로 조건을 고르고 [적용]을 누르면 검색창에 연산자가 채워져요. " +
                    "도메인·카테고리는 한 번 누르면 포함, 두 번 누르면 제외예요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(10.dp))
            Text("도메인", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items = domains.take(20), key = { it.first }) { (domain, _) ->
                    val state = when {
                        domain in includeSites -> DomainState.Include
                        domain in excludeSites -> DomainState.Exclude
                        else -> DomainState.None
                    }
                    DomainChip(
                        domain = domain,
                        count = 0,
                        state = state,
                        onClick = {
                            when (state) {
                                DomainState.None -> {
                                    excludeSites = excludeSites - domain
                                    includeSites = includeSites + domain
                                }
                                DomainState.Include -> {
                                    includeSites = includeSites - domain
                                    excludeSites = excludeSites + domain
                                }
                                DomainState.Exclude -> excludeSites = excludeSites - domain
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("카테고리", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items = Classifier.CATEGORIES, key = { it }) { item ->
                    val state = when {
                        item in includeCats -> DomainState.Include
                        item in excludeCats -> DomainState.Exclude
                        else -> DomainState.None
                    }
                    val accent = when (state) {
                        DomainState.Include -> IncludeColor
                        DomainState.Exclude -> ExcludeColor
                        DomainState.None -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FilterChip(
                        selected = state != DomainState.None,
                        onClick = {
                            when (state) {
                                DomainState.None -> {
                                    excludeCats = excludeCats - item
                                    includeCats = includeCats + item
                                }
                                DomainState.Include -> {
                                    includeCats = includeCats - item
                                    excludeCats = excludeCats + item
                                }
                                DomainState.Exclude -> excludeCats = excludeCats - item
                            }
                        },
                        label = { Text(item, style = MaterialTheme.typography.labelSmall, color = accent) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.14f),
                        ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("상태", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickChip("안 읽음", unread == true) { unread = if (unread == true) null else true }
                QuickChip("읽음", unread == false) { unread = if (unread == false) null else false }
                QuickChip("즐겨찾기", starred == true) { starred = if (starred == true) null else true }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = words,
                onValueChange = { words = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("포함할 단어") },
                placeholder = { Text("예: 에이전트  (여러 개는 AND)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(6.dp))
            QuickChip("여러 단어를 OR로 묶기", orMode) { orMode = !orMode }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = excludedWords,
                onValueChange = { excludedWords = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("제외할 단어") },
                placeholder = { Text("예: 광고  (여러 개는 모두 제외)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        includeSites = emptySet()
                        excludeSites = emptySet()
                        includeCats = emptySet()
                        excludeCats = emptySet()
                        unread = null
                        starred = null
                        words = ""
                        excludedWords = ""
                        orMode = false
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("초기화") }
                Button(onClick = { onApply(buildQuery()) }, modifier = Modifier.weight(1f)) { Text("적용") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 검색 빌더가 처음 상태를 만들 때 쓰는 값. */
private data class BuilderSeed(
    val sites: List<String>,
    val notSites: List<String>,
    val categories: List<String>,
    val notCategories: List<String>,
    val unread: Boolean?,
    val starred: Boolean?,
    val terms: List<String>,
    val negations: List<String>,
) {
    companion object {
        fun from(query: String): BuilderSeed {
            val parsed = SearchQuery.parse(query)
            val sites = ArrayList<String>()
            val notSites = ArrayList<String>()
            val categories = ArrayList<String>()
            val notCategories = ArrayList<String>()
            val terms = ArrayList<String>()
            val negations = ArrayList<String>()
            var unread: Boolean? = null
            var starred: Boolean? = null
            parsed.groups.forEach { group ->
                sites.addAll(group.sites)
                notSites.addAll(group.notSites)
                categories.addAll(group.categories)
                notCategories.addAll(group.notCategories)
                terms.addAll(group.terms)
                negations.addAll(group.negations)
                group.unread?.let { unread = it }
                group.starred?.let { starred = it }
            }
            return BuilderSeed(
                sites = sites.distinct(),
                notSites = notSites.distinct(),
                categories = categories.distinct(),
                notCategories = notCategories.distinct(),
                unread = unread,
                starred = starred,
                terms = terms.distinct(),
                negations = negations.distinct(),
            )
        }
    }
}

// ---------------------------------------------------------------- 업데이트

@Composable
private fun UpdateBanner(
    version: String,
    progress: Int?,
    onUpdate: () -> Unit,
    onNotes: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f).clickable { onNotes() },
                ) {
                    Text(
                        text = "새 버전 v$version 이 있어요",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (progress == null) "눌러서 릴리스 노트 보기" else "내려받는 중 ${progress}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (progress == null) {
                    TextButton(onClick = onUpdate) { Text("업데이트") }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "업데이트 안내 닫기", modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(3.dp).padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun UpdateNotesDialog(
    info: UpdateManager.UpdateInfo,
    onUpdate: () -> Unit,
    onReleasePage: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("새 버전 v${info.version}") },
        text = {
            Column(modifier = Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text = "지금 버전에서 바로 업데이트할 수 있어요. 설치 화면이 뜨면 '업데이트'를 누르면 돼요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = info.notes.ifBlank { "릴리스 노트가 없어요." },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = onUpdate) { Text("업데이트") } },
        dismissButton = {
            Row {
                TextButton(onClick = onReleasePage) { Text("릴리스 페이지") }
                TextButton(onClick = onDismiss) { Text("나중에") }
            }
        },
    )
}

// ---------------------------------------------------------------- 상태 화면

@Composable
private fun FetchBanner(progress: AutoFetchProgress, onStop: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "제목 불러오는 중 ${progress.done}/${progress.total}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onStop) { Text("멈추기") }
        }
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text(
                text = "링크 보관함을 준비하고 있어요",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyState(
    emptyLibrary: Boolean,
    onImport: () -> Unit,
    onClearFilters: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (emptyLibrary) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "보관함이 비어 있어요",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "링크가 담긴 .txt 파일을 가져오면 한 번에 쌓여요.\n카카오톡 대화 내보내기 파일이나 링크 목록 모두 괜찮아요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onImport) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(".txt 파일 가져오기")
                }
                Spacer(Modifier.height(18.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "다른 앱에서 공유하기",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "브라우저·유튜브에서 링크를 '공유하기 → LinkDeck' 으로 보내면 바로 담겨요. " +
                                ".txt 파일을 공유해도 같은 방식으로 통째로 가져옵니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "조건에 맞는 링크가 없어요",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "검색어를 줄이거나 도메인·필터를 풀어 보세요",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onClearFilters) { Text("필터 초기화") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportResultSheet(summary: ImportSummary, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (summary.added > 0) {
                        "${summary.added}개 새 링크를 가져왔어요"
                    } else {
                        "새로 추가된 링크가 없어요"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (summary.duplicates > 0) {
                Text(
                    text = "중복 ${summary.duplicates}개는 이미 보관 중이라 건너뛰었어요",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "파일에서 링크 ${summary.found}개를 찾았어요" +
                    (if (summary.label != null) " · ${summary.label}" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.added > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "제목이 없는 링크는 위쪽 진행 바에서 정보를 채우는 중이에요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(onClick = onDismiss) { Text("확인") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareResultSheet(
    sheet: ShareSheet,
    fetching: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCopy: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val link = sheet.link
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (sheet.alreadySaved) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (sheet.alreadySaved) "이미 보관 중인 링크예요" else "LinkDeck에 저장했어요",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (link.hasTitle) link.title else (if (fetching) "제목을 불러오는 중이에요…" else "제목 정보가 없는 링크예요"),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = link.openUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${link.badgeLabel} · ${link.category} · ${link.timestamp}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(onClick = onToggleFavorite) {
                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (link.isFavorite) "즐겨찾기 해제" else "즐겨찾기")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onCopy) { Text("복사") }
                Spacer(Modifier.weight(1f))
                Button(onClick = { onOpen(); onDismiss() }) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("열기")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NoteDialog(link: Link, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember(link.id) { mutableStateOf(link.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("메모") },
        text = {
            Column {
                Text(
                    text = link.title.ifBlank { link.domain },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("이 링크에 대한 짧은 메모") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }) { Text("저장") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
    )
}
