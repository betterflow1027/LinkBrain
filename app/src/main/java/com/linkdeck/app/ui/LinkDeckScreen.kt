package com.linkdeck.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkdeck.app.data.ErrorReport
import com.linkdeck.app.data.Classifier
import com.linkdeck.app.data.DomainState
import com.linkdeck.app.data.ExportFormat
import com.linkdeck.app.data.FullReview
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkFilter
import com.linkdeck.app.data.LinkFlag
import com.linkdeck.app.data.LinkSort
import com.linkdeck.app.data.PasteLinks
import com.linkdeck.app.data.PlaylistSource
import com.linkdeck.app.data.UpdateManager
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ValuePicker { None, Site, NotSite, Category, NotCategory }

/** 오류 신고 문구를 클립보드에 넣었을 때 보여 주는 안내(1.8.4). */
private const val CLIPBOARD_FEEDBACK = "신고 내용을 복사했어요"

/**
 * LinkDeck 메인 화면.
 *
 * - `< 600.dp` (일반 폰·폴드 커버): 초슬림 상단 바 + 접히는 검색 + 1줄 필터 + 컴팩트 카드 목록
 * - `>= 600.dp` (폴드 펼침·태블릿): 좌측 목록(44%) + 우측 상세(56%) 2분할
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkDeckScreen(viewModel: LinkViewModel, onOpenUrl: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var noteTarget by remember { mutableStateOf<Link?>(null) }
    var deleteTarget by remember { mutableStateOf<Link?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var domainSheetOpen by remember { mutableStateOf(false) }
    var rulesSheetOpen by remember { mutableStateOf(false) }
    var aiSheetOpen by remember { mutableStateOf(false) }
    var playlistSheetOpen by remember { mutableStateOf(false) }
    var builderOpen by remember { mutableStateOf(false) }
    var exportSheetOpen by remember { mutableStateOf(false) }
    var updateNotesOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var addDialogOpen by remember { mutableStateOf(false) }
    var addSeed by remember { mutableStateOf("") }
    var browserLink by remember { mutableStateOf<Link?>(null) }
    var picker by remember { mutableStateOf(ValuePicker.None) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var queryField by remember { mutableStateOf(TextFieldValue(state.query)) }
    var pendingExport by remember { mutableStateOf<Pair<ExportFormat, Boolean>?>(null) }
    val searchFocus = remember { FocusRequester() }

    // 검색창이 화면에 붙은 뒤에 포커스를 준다(열자마자 입력 가능).
    LaunchedEffect(searchOpen) {
        if (searchOpen) runCatching { searchFocus.requestFocus() }
    }

    LaunchedEffect(state.query) {
        if (state.query != queryField.text) {
            queryField = TextFieldValue(state.query, TextRange(state.query.length))
        }
    }

    fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFiles(listOf(uri), displayName(uri))
    }

    /** 파일로 저장: 시트에서 고른 형식을 SAF 로 쓴다. JSON·TXT·Markdown 모두 UTF-8. */
    fun writeExport(uri: Uri?) {
        val job = pendingExport ?: return
        pendingExport = null
        if (uri == null) return
        scope.launch {
            val body = runCatching { viewModel.buildExport(job.first, job.second) }.getOrNull()
            val ok = body != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(body.toByteArray(Charsets.UTF_8))
                } != null
            }.getOrDefault(false)
            viewModel.showMessage(
                if (ok) "${job.first.label} 파일을 저장했어요" else "내보내기에 실패했어요",
            )
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> writeExport(uri) }
    val saveTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> writeExport(uri) }
    val saveMdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri -> writeExport(uri) }

    fun startSave(format: ExportFormat, currentOnly: Boolean) {
        exportSheetOpen = false
        pendingExport = format to currentOnly
        val name = "linkdeck-${viewModel.fileStamp()}.${format.ext}"
        val launched = runCatching {
            when (format) {
                ExportFormat.JSON -> saveJsonLauncher.launch(name)
                ExportFormat.TXT -> saveTxtLauncher.launch(name)
                ExportFormat.MARKDOWN -> saveMdLauncher.launch(name)
            }
        }
        if (launched.isFailure) {
            pendingExport = null
            viewModel.showMessage("파일 저장 화면을 열지 못했어요")
        }
    }

    /** 내보낸 파일을 캐시에 쓰고 FileProvider 로 다른 앱에 넘긴다. 긴 목록도 Binder 한도에 걸리지 않는다. */
    fun shareExport(format: ExportFormat, currentOnly: Boolean) {
        exportSheetOpen = false
        scope.launch {
            val body = runCatching { viewModel.buildExport(format, currentOnly) }.getOrNull()
            if (body == null) {
                viewModel.showMessage("내보내기에 실패했어요")
                return@launch
            }
            val written = runCatching {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(dir, "linkdeck-${viewModel.fileStamp()}.${format.ext}")
                file.writeText(body, Charsets.UTF_8)
                file
            }.getOrNull()
            if (written == null) {
                viewModel.showMessage("공유할 파일을 만들지 못했어요")
                return@launch
            }
            val uri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", written)
            }.getOrNull()
            if (uri == null) {
                viewModel.showMessage("공유할 파일을 준비하지 못했어요")
                return@launch
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = format.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "LinkDeck ${format.label}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(Intent.createChooser(send, "${format.label} 공유")) }
                .onFailure { viewModel.showMessage("공유할 앱을 열지 못했어요") }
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

    /**
     * 수집 오류 신고(1.8.3). 이 링크의 주소·제목·썸네일 상태를 한 통의 글로 묶어
     * 공유창을 띄운다. 앱이 어디론가 직접 보내지 않고, 사용자가 고른 앱(피클 등)으로 넘긴다.
     * API 키·메모·설정은 문구에 넣지 않는다([ErrorReport]).
     *
     * 1.8.4 부터는 문구를 클립보드에도 넣는다. 공유를 받은 앱이 글을 대화창에 넣지 못할 때
     * (피클에서 그랬다) 바로 붙여넣기만 하면 되게. 제목(`EXTRA_SUBJECT`)은 보내지 않고
     * 본문(`EXTRA_TEXT`)만 넘긴다 — 제목이 붙은 공유를 받지 못하는 앱이 있다.
     */
    fun reportError(link: Link) {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
        val body = ErrorReport.build(link, version)
        val copied = runCatching { clipboard.setText(AnnotatedString(body)) }.isSuccess
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        if (copied) viewModel.showMessage(CLIPBOARD_FEEDBACK)
        runCatching { context.startActivity(Intent.createChooser(send, ErrorReport.CHOOSER_TITLE)) }
            .onFailure { viewModel.showMessage("신고할 앱을 열지 못했어요") }
    }

    /** 손에 든 클립보드 글. 안드로이드 10+ 에서는 앱이 화면 앞에 있을 때만 읽힌다(창을 열 때라 괜찮다). */
    fun readClipboard(): String = runCatching {
        clipboard.getText()?.text.orEmpty()
    }.getOrDefault("")

    /** `+` 링크 추가 창(1.8.4). 클립보드에 링크가 있으면 입력창을 미리 채워 둔다. */
    fun openAddDialog() {
        addSeed = readClipboard()
        addDialogOpen = true
    }

    fun openLink(link: Link) {
        viewModel.markRead(link)
        if (state.query.isNotBlank()) viewModel.recordSearch(state.query)
        // 다른 앱으로 나가지 않고 앱 안 브라우저로 연다(1.8.0).
        browserLink = link
    }

    /** 브라우저 탭·카드 메뉴·상세의 '외부 앱으로 열기'. Chrome·YouTube·X 앱으로 넘긴다. */
    fun openExternal(link: Link) {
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
        runCatching {
            importLauncher.launch(
                arrayOf(
                    "text/plain",
                    "text/*",
                    "application/json",
                    "application/octet-stream",
                ),
            )
        }.onFailure { viewModel.showMessage("파일 선택기를 열지 못했어요") }
    }

    fun clearSearch() {
        queryField = TextFieldValue("")
        viewModel.applyQuery("", remember = false)
        searchOpen = false
        picker = ValuePicker.None
    }

    val showSearch = searchOpen || state.query.isNotBlank()
    val hasLibrary = state.counts.total > 0

    // 앱 안 브라우저를 덮어쓸 수 있게 전체를 Box 로 감싼다.
    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (!wide) PillFab(onClick = ::launchImportPicker)
            },
            topBar = {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "LinkDeck",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                            )
                            Spacer(Modifier.width(8.dp))
                            CountPill(unread = state.counts.unread, total = state.counts.total)
                            if (wide) {
                                Spacer(Modifier.width(12.dp))
                                SlimSearchField(
                                    value = queryField,
                                    onValueChange = {
                                        queryField = it
                                        viewModel.onQueryChange(it.text)
                                        if (it.text.isNotBlank()) searchOpen = true
                                    },
                                    onSearch = { viewModel.recordSearch(queryField.text) },
                                    onClear = ::clearSearch,
                                    focusRequester = searchFocus,
                                    onFocusChanged = { focused -> if (focused) searchOpen = true },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { builderOpen = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "검색 빌더",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        if (showSearch) {
                                            clearSearch()
                                        } else {
                                            searchOpen = true
                                            runCatching { searchFocus.requestFocus() }
                                        }
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = if (showSearch) "검색 닫기" else "검색",
                                        modifier = Modifier.size(19.dp),
                                        tint = if (showSearch) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.width(2.dp))
                            ViewModeToggle(mode = state.viewMode, onSelect = viewModel::setViewMode)
                            // 1.8.4: 공유하지 않고 클립보드에서 바로 넣는 `+` (상단 바는 그대로 얇게).
                            IconButton(onClick = ::openAddDialog, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "링크 추가",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(38.dp)) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = "메뉴",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("링크 붙여넣기로 추가") },
                                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            openAddDialog()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(".txt / .json 가져오기") },
                                        leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            launchImportPicker()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("내보내기 / 백업") },
                                        leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            exportSheetOpen = true
                                        },
                                    )
                                    HorizontalDivider()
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
                                        text = { Text("유튜브 재생목록 연동") },
                                        leadingIcon = { Icon(Icons.Rounded.PlaylistPlay, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            viewModel.loadPlaylists()
                                            playlistSheetOpen = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("도메인 · 고급 필터") },
                                        leadingIcon = { Icon(Icons.Rounded.ExpandMore, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            domainSheetOpen = true
                                        },
                                    )
                                    LinkSort.entries.forEach { sort ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "정렬: ${sort.label}",
                                                    fontWeight = if (state.sort == sort) FontWeight.SemiBold else null,
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (state.sort == sort) Icons.Rounded.CheckCircle
                                                    else Icons.Rounded.SwapVert,
                                                    contentDescription = null,
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                viewModel.setSort(sort)
                                            },
                                        )
                                    }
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
                                        text = { Text("미수집 제목·썸네일 채우기") },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            viewModel.fillMissing()
                                        },
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (state.updateChecking) "업데이트 확인 중…" else "업데이트 확인")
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
                        }

                        // 컴팩트: 접혀 있던 검색이 펼쳐졌을 때만 검색창 + 연산자/후보 2줄
                        if (!wide && showSearch) {
                            SlimSearchField(
                                value = queryField,
                                onValueChange = {
                                    queryField = it
                                    viewModel.onQueryChange(it.text)
                                },
                                onSearch = { viewModel.recordSearch(queryField.text) },
                                onClear = ::clearSearch,
                                focusRequester = searchFocus,
                                onFocusChanged = { },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }

                        if (showSearch) {
                            SearchAssistRows(
                                picker = picker,
                                domains = state.domains,
                                recentSearches = state.recentSearches,
                                onPick = { picker = it },
                                onToken = { token: String, back: Int -> insertToken(token, back) },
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
                    }
                }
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

                if (hasLibrary || state.query.isNotBlank() || state.activeFilterCount > 0 ||
                    state.filter !is LinkFilter.All
                ) {
                    FilterTabsRow(
                        filter = state.filter,
                        onSelectFilter = viewModel::selectFilter,
                    )
                    if (state.filter is LinkFilter.YouTube) {
                        PlaylistFilterBar(
                            playlists = state.playlists.items,
                            selectedPlaylistId = state.selectedPlaylistId,
                            syncing = state.playlists.syncing,
                            onSelect = viewModel::selectPlaylist,
                            onSync = { viewModel.syncPlaylists() },
                            onManage = {
                                viewModel.loadPlaylists()
                                playlistSheetOpen = true
                            },
                        )
                    } else {
                        QuickFilterCard(
                            state = state,
                            viewModel = viewModel,
                            onOpenFilters = { domainSheetOpen = true },
                        )
                    }
                }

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

                if (wide) {
                    val selected = state.links.firstOrNull { it.id == selectedId } ?: state.links.firstOrNull()
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Box(modifier = Modifier.weight(0.44f).fillMaxHeight()) {
                            LinkListPane(
                                state = state,
                                viewMode = state.viewMode,
                                selectedId = selected?.id,
                                bottomPadding = 12.dp,
                                onImport = ::launchImportPicker,
                                onClick = { link -> selectedId = link.id },
                                viewModel = viewModel,
                                onCopy = ::copy,
                                onShare = ::share,
                                onReport = ::reportError,
                                onNote = { noteTarget = it },
                                onDelete = { deleteTarget = it },
                                onSummarize = viewModel::summarizeYoutube,
                                onOpenExternal = ::openExternal,
                            )
                        }
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        LinkDetailPanel(
                            link = selected,
                            fetching = selected != null && selected.id in state.fetchingIds,
                            aiBusy = selected != null && selected.id in state.aiBusyIds,
                            ytBusy = selected != null && selected.id in state.ytBusyIds,
                            onOpenBrowser = { selected?.let(::openLink) },
                            onOpenExternal = { selected?.let(::openExternal) },
                            onRating = { rating -> selected?.let { viewModel.setRating(it, rating) } },
                            onFlag = { flag -> selected?.let { viewModel.setFlag(it, flag) } },
                            onToggleRead = { selected?.let(viewModel::toggleRead) },
                            onFetch = { selected?.let(viewModel::fetchOne) },
                            onAiClassify = { selected?.let(viewModel::classifyOne) },
                            onYoutubeSummary = { selected?.let(viewModel::summarizeYoutube) },
                            onNote = { selected?.let { noteTarget = it } },
                            onCopy = { selected?.let { copy(it.openUrl) } },
                            onShare = { selected?.let(::share) },
                            onReport = { selected?.let(::reportError) },
                            onDelete = { selected?.let { deleteTarget = it } },
                            modifier = Modifier.weight(0.56f),
                        )
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            state.loading -> LoadingState()
                            state.links.isEmpty() -> EmptyState(
                                emptyLibrary = state.counts.total == 0 && state.query.isBlank(),
                                onImport = ::launchImportPicker,
                                onClearFilters = {
                                    clearSearch()
                                    viewModel.clearDomainFilters()
                                    viewModel.selectFilter(LinkFilter.All)
                                },
                            )
                            else -> LinkListPane(
                                state = state,
                                viewMode = state.viewMode,
                                selectedId = null,
                                bottomPadding = 92.dp,
                                onImport = ::launchImportPicker,
                                onClick = ::openLink,
                                viewModel = viewModel,
                                onCopy = ::copy,
                                onShare = ::share,
                                onReport = ::reportError,
                                onNote = { noteTarget = it },
                                onDelete = { deleteTarget = it },
                                onSummarize = viewModel::summarizeYoutube,
                                onOpenExternal = ::openExternal,
                            )
                        }
                    }
                }
            }
        }
    }

        // 앱 안 브라우저(1.8.0). 카드를 누르면 앱을 벗어나지 않고 이 화면에서 연다.
        browserLink?.let { link ->
            InAppBrowserScreen(
                initialUrl = link.openUrl,
                title = link.title,
                onClose = { browserLink = null },
                onOpenExternal = { url ->
                    browserLink = null
                    onOpenUrl(url)
                },
            )
        }
    }

    if (domainSheetOpen) {
        DomainFilterSheet(
            domains = state.domains,
            domainState = state::domainState,
            categoryState = state::categoryState,
            onCycleDomain = viewModel::cycleDomain,
            onCycleCategory = viewModel::cycleCategory,
            onSetDomain = viewModel::setDomainState,
            onSetCategory = viewModel::setCategoryState,
            includeDomains = state.includeDomains,
            excludeDomains = state.excludeDomains,
            includeCategories = state.includeCategories,
            excludeCategories = state.excludeCategories,
            minRating = state.minRating,
            minRatingExcluded = state.minRatingExcluded,
            onCycleRating = viewModel::cycleRatingFilter,
            onClearRating = viewModel::clearRatingFilter,
            flagState = state::flagState,
            onCycleFlag = viewModel::cycleFlagFilter,
            onSetFlag = viewModel::setFlagFilter,
            includeFlags = state.includeFlags,
            excludeFlags = state.excludeFlags,
            filter = state.filter,
            sourceCounts = state.sourceCounts,
            categoryCounts = state.categoryCounts,
            onSelectFilter = { filter ->
                domainSheetOpen = false
                viewModel.selectFilter(filter)
            },
            onClear = viewModel::clearAllFilters,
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

    if (playlistSheetOpen) {
        PlaylistSyncSheet(
            state = state.playlists,
            onAdd = viewModel::addPlaylist,
            onSync = viewModel::syncPlaylists,
            onToggle = viewModel::setPlaylistEnabled,
            onDelete = viewModel::deletePlaylist,
            onSettings = viewModel::setPlaylistSettings,
            onDismiss = {
                viewModel.dismissPlaylistNotice()
                playlistSheetOpen = false
            },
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
                if (query.isNotBlank()) searchOpen = true
            },
            onDismiss = { builderOpen = false },
        )
    }

    if (exportSheetOpen) {
        ExportSheet(
            totalCount = state.counts.total,
            currentCount = state.links.size,
            onSave = ::startSave,
            onShare = ::shareExport,
            onDismiss = { exportSheetOpen = false },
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
            onRating = { rating -> viewModel.setRating(sheet.link, rating) },
            onFlag = { flag -> viewModel.setFlag(sheet.link, flag) },
            onCopy = { copy(sheet.link.openUrl) },
        )
    }

    if (addDialogOpen) {
        AddLinkDialog(
            initialText = addSeed,
            readClipboard = ::readClipboard,
            onAdd = { text ->
                addDialogOpen = false
                viewModel.addPasted(text)
            },
            onDismiss = { addDialogOpen = false },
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

    deleteTarget?.let { link ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("링크를 삭제할까요?") },
            text = {
                Text(
                    text = (link.title.ifBlank { link.openUrl }) + "\n\n삭제한 링크는 되돌릴 수 없어요. 필요하면 먼저 내보내기로 백업해 두세요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteLink(link)
                        deleteTarget = null
                    },
                ) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("취소") }
            },
        )
    }
}

// ---------------------------------------------------------------- 상단 바 / 검색

/** `안 읽음 / 전체` 작은 알약. */
@Composable
private fun CountPill(unread: Int, total: Int) {
    val label = listOf(unread, total).joinToString(" / ") { "%,d".format(it) }
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun ViewModeToggle(mode: ViewMode, onSelect: (ViewMode) -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.height(32.dp),
    ) {
        Row(modifier = Modifier.padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
            ModeButton(Icons.Rounded.ViewAgenda, "목록", mode == ViewMode.LIST) { onSelect(ViewMode.LIST) }
            ModeButton(Icons.Rounded.GridView, "격자", mode == ViewMode.GRID) { onSelect(ViewMode.GRID) }
        }
    }
}

@Composable
private fun ModeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(16.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 높이 40dp 의 슬림 검색창. */
@Composable
private fun SlimSearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
    ) {
        Row(
            modifier = Modifier.height(40.dp).padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChanged(it.isFocused) },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.text.isEmpty()) {
                            Text(
                                text = "검색 · site: cat: star: flag: \"\" OR -",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            if (value.text.isNotEmpty()) {
                IconButton(onClick = onClear, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "검색어 지우기",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** 연산자 칩 1줄 + 값 후보/최근 검색 1줄. */
@Composable
private fun SearchAssistRows(
    picker: ValuePicker,
    domains: List<Pair<String, Int>>,
    recentSearches: List<String>,
    onPick: (ValuePicker) -> Unit,
    onToken: (String, Int) -> Unit,
    onValue: (String) -> Unit,
    onRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecents: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            item { QuickChip("site:", picker == ValuePicker.Site) { onPick(ValuePicker.Site) } }
            item { QuickChip("-site:", picker == ValuePicker.NotSite) { onPick(ValuePicker.NotSite) } }
            item { QuickChip("cat:", picker == ValuePicker.Category) { onPick(ValuePicker.Category) } }
            item { QuickChip("-cat:", picker == ValuePicker.NotCategory) { onPick(ValuePicker.NotCategory) } }
            item { QuickChip("is:unread") { onToken("is:unread ", 0) } }
            item { QuickChip("is:read") { onToken("is:read ", 0) } }
            item { QuickChip("star:3+") { onToken("star:3+ ", 0) } }
            item { QuickChip("star:5") { onToken("star:5 ", 0) } }
            item { QuickChip("flag:red") { onToken("flag:red ", 0) } }
            item { QuickChip("flag:blue") { onToken("flag:blue ", 0) } }
            item { QuickChip("flag:white") { onToken("flag:white ", 0) } }
            item { QuickChip("flag:none") { onToken("flag:none ", 0) } }
            item { QuickChip("OR") { onToken("OR ", 0) } }
            item { QuickChip("-") { onToken("-", 0) } }
            item { QuickChip("\"\"") { onToken("\"\"", 1) } }
        }

        when (picker) {
            ValuePicker.Site, ValuePicker.NotSite -> ValueRow(
                title = if (picker == ValuePicker.Site) "포함할 도메인 · 탭하면 바로 들어가요" else "제외할 도메인 · 탭하면 바로 들어가요",
                values = domains.take(40).map { it.first },
                onValue = onValue,
            )
            ValuePicker.Category, ValuePicker.NotCategory -> ValueRow(
                title = if (picker == ValuePicker.Category) "포함할 카테고리 · 탭하면 바로 들어가요" else "제외할 카테고리 · 탭하면 바로 들어가요",
                values = Classifier.CATEGORIES,
                onValue = onValue,
            )
            ValuePicker.None -> if (recentSearches.isNotEmpty()) {
                RecentSearchRow(recentSearches, onRecent, onRemoveRecent, onClearRecents)
            }
        }
    }
}

// ---------------------------------------------------------------- 필터 탭

/**
 * 밑줄 탭: 전체 · 안 읽음 · 별점 · 깃발 · 유튜브.
 * 선택된 탭 아래에만 2.5dp 파란 선이 생긴다. `AI 요약` 은 아래 빠른 필터 카드의 칩으로 옮겼다.
 */
@Composable
private fun FilterTabsRow(
    filter: LinkFilter,
    onSelectFilter: (LinkFilter) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.Bottom,
            ) {
                UnderlineTab("전체", filter is LinkFilter.All) { onSelectFilter(LinkFilter.All) }
                UnderlineTab("안 읽음", filter is LinkFilter.Unread) { onSelectFilter(LinkFilter.Unread) }
                UnderlineTab("별점", filter is LinkFilter.Stars) { onSelectFilter(LinkFilter.Stars) }
                UnderlineTab("깃발", filter is LinkFilter.Flagged) { onSelectFilter(LinkFilter.Flagged) }
                UnderlineTab("유튜브", filter is LinkFilter.YouTube) { onSelectFilter(LinkFilter.YouTube) }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun UnderlineTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    // 가로 스크롤 안이라 fillMaxWidth() 는 폭을 못 잡는다. 대신 탭이 실제로 잰 폭만큼
    // 아래쪽에 2.5dp 선을 직접 그린다(탭 글자 폭 + 좌우 여백).
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .drawBehind {
                if (selected) {
                    val thickness = 2.5.dp.toPx()
                    drawRect(
                        color = accent,
                        topLeft = Offset(0f, size.height - thickness),
                        size = Size(size.width, thickness),
                    )
                }
            }
            .padding(horizontal = 11.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------- 빠른 필터 카드

/**
 * 밑줄 탭 바로 아래의 접히는 필터 카드(1.8.0).
 *
 * - 펼치면 별점·깃발 → 카테고리 → 도메인 세 줄을 가로 스크롤로 보여준다.
 * - 접으면 헤더 한 줄(빠른 필터 · 적용 중 N개 · 펼치기 ▼)만 남아 목록 자리를 거의 쓰지 않는다.
 * - 접힘/펼침은 SharedPreferences(`linkdeck-ui/quick_filter_expanded`)에 기억한다.
 */
@Composable
private fun QuickFilterCard(
    state: UiState,
    viewModel: LinkViewModel,
    onOpenFilters: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val expanded = state.quickFilterExpanded
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "빠른 필터",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.activeFilterCount > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "·  적용 중 ${state.activeFilterCount}개",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        maxLines = 1,
                    )
                    TextButton(
                        onClick = viewModel::clearAllFilters,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.height(26.dp),
                    ) {
                        Text("초기화", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenFilters, modifier = Modifier.size(26.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "필터 전체 보기",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (expanded) "접기 ▲" else "펼치기 ▼",
                    modifier = Modifier
                        .clickable { viewModel.setQuickFilterExpanded(!expanded) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    maxLines = 1,
                )
            }

            if (!expanded) return@Column

            // 1줄: 별점 · 깃발 · AI 요약
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 3.dp),
            ) {
                item {
                    QuickFilterChip(
                        label = "★4+",
                        state = state.ratingState(4),
                        showSign = false,
                    ) { viewModel.cycleRatingFilter(4) }
                }
                item {
                    QuickFilterChip(
                        label = "★5",
                        state = state.ratingState(5),
                        showSign = false,
                    ) { viewModel.cycleRatingFilter(5) }
                }
                item {
                    QuickFilterChip(
                        label = "${LinkFlag.RED.emoji} ${LinkFlag.RED.label}",
                        state = state.flagState(LinkFlag.RED),
                        showSign = false,
                    ) { viewModel.cycleFlagFilter(LinkFlag.RED) }
                }
                item {
                    QuickFilterChip(
                        label = "${LinkFlag.BLUE.emoji} ${LinkFlag.BLUE.label}",
                        state = state.flagState(LinkFlag.BLUE),
                        showSign = false,
                    ) { viewModel.cycleFlagFilter(LinkFlag.BLUE) }
                }
                item {
                    QuickFilterChip(
                        label = "${LinkFlag.WHITE.emoji} ${LinkFlag.WHITE.label}",
                        state = state.flagState(LinkFlag.WHITE),
                        showSign = false,
                    ) { viewModel.cycleFlagFilter(LinkFlag.WHITE) }
                }
                item {
                    QuickFilterChip(
                        label = "깃발 없음",
                        state = state.flagState(LinkFlag.NONE),
                        showSign = false,
                    ) { viewModel.cycleFlagFilter(LinkFlag.NONE) }
                }
                item {
                    val on = state.filter is LinkFilter.AiSummary
                    QuickFilterChip(
                        label = "AI 요약",
                        state = if (on) DomainState.Include else DomainState.None,
                        showSign = false,
                    ) {
                        viewModel.selectFilter(if (on) LinkFilter.All else LinkFilter.AiSummary)
                    }
                }
            }

            // 2줄: 카테고리 3단계(+포함 → -제외 → 해제)
            if (state.categoryCounts.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 3.dp),
                ) {
                    items(state.categoryCounts.keys.toList()) { category ->
                        QuickFilterChip(
                            label = category,
                            state = state.categoryState(category),
                        ) { viewModel.cycleCategory(category) }
                    }
                }
            }

            // 3줄: 자주 쓰는 도메인 + 전체 보기
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 3.dp),
            ) {
                items(state.domains.take(6)) { (domain, _) ->
                    QuickFilterChip(
                        label = domain,
                        state = state.domainState(domain),
                    ) { viewModel.cycleDomain(domain) }
                }
                item {
                    Surface(
                        onClick = onOpenFilters,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "전체 보기",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 카드 안의 작은 3단계 칩. `+`·`−` 기호를 빼고 별점·깃발에 쓴다. */
@Composable
private fun QuickFilterChip(
    label: String,
    state: DomainState,
    showSign: Boolean = true,
    onClick: () -> Unit,
) {
    val accent = when (state) {
        DomainState.Include -> MaterialTheme.colorScheme.primary
        DomainState.Exclude -> MaterialTheme.colorScheme.error
        DomainState.None -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (state == DomainState.None) {
            MaterialTheme.colorScheme.surface
        } else {
            accent.copy(alpha = 0.10f)
        },
        border = BorderStroke(
            1.dp,
            if (state == DomainState.None) MaterialTheme.colorScheme.outlineVariant
            else accent.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showSign && state != DomainState.None) {
                Text(
                    text = if (state == DomainState.Include) "+" else "−",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = if (state == DomainState.None) FontWeight.Medium else FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

// ---------------------------------------------------------------- 유튜브 탭 재생목록 바

/**
 * 유튜브 탭의 재생목록 선택 바(1.8.0).
 * `전체` + 등록한 재생목록 알약, 오른쪽에 `동기화`·`관리`.
 * 연결한 재생목록이 없으면 바로 열어 볼 수 있는 안내를 보여준다.
 */
@Composable
private fun PlaylistFilterBar(
    playlists: List<PlaylistSource>,
    selectedPlaylistId: String?,
    syncing: Boolean,
    onSelect: (String?) -> Unit,
    onSync: () -> Unit,
    onManage: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { TagPill("전체", selected = selectedPlaylistId == null) { onSelect(null) } }
                items(playlists, key = { it.id }) { source ->
                    val label = source.displayName
                    TagPill(
                        label = if (label.length > 12) label.take(11) + "…" else label,
                        selected = source.playlistId == selectedPlaylistId,
                    ) { onSelect(source.playlistId) }
                }
            }
            Spacer(Modifier.width(2.dp))
            TextButton(
                onClick = onSync,
                enabled = playlists.any { it.enabled } && !syncing,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                if (syncing) {
                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text("동기화", fontSize = 11.5.sp)
            }
            TextButton(
                onClick = onManage,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text("관리", fontSize = 11.5.sp)
            }
        }

        if (playlists.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "재생목록을 연결하면 영상이 재생목록별로 쌓여요",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "공개·일부공개 재생목록 주소만 붙여넣으면 로그인 없이 받아 와요.",
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onManage,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("연결하기", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 목록

@Composable
private fun LinkListPane(
    state: UiState,
    viewMode: ViewMode,
    selectedId: String?,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onImport: () -> Unit,
    onClick: (Link) -> Unit,
    viewModel: LinkViewModel,
    onCopy: (String) -> Unit,
    onShare: (Link) -> Unit,
    onReport: (Link) -> Unit,
    onNote: (Link) -> Unit,
    onDelete: (Link) -> Unit,
    onSummarize: (Link) -> Unit,
    onOpenExternal: (Link) -> Unit,
) {
    if (state.loading) {
        LoadingState()
        return
    }
    if (state.links.isEmpty()) {
        EmptyState(
            emptyLibrary = state.counts.total == 0 && state.query.isBlank(),
            onImport = onImport,
            onClearFilters = {
                viewModel.applyQuery("", remember = false)
                viewModel.clearAllFilters()
                viewModel.selectFilter(LinkFilter.All)
            },
        )
        return
    }

    if (viewMode == ViewMode.GRID) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            gridItems(items = state.links, key = { it.id }) { link ->
                GridLinkCard(
                    link = link,
                    selected = selectedId != null && link.id == selectedId,
                    fetching = link.id in state.fetchingIds,
                    aiBusy = link.id in state.aiBusyIds,
                    ytBusy = link.id in state.ytBusyIds,
                    onClick = { onClick(link) },
                    onRating = { viewModel.setRating(link, it) },
                    onFlag = { viewModel.setFlag(link, it) },
                    onToggleRead = { viewModel.toggleRead(link) },
                    onFetch = { viewModel.fetchOne(link) },
                    onAiClassify = { viewModel.classifyOne(link) },
                    onYoutubeSummary = { onSummarize(link) },
                    onNote = { onNote(link) },
                    onCopy = { onCopy(link.openUrl) },
                    onShare = { onShare(link) },
                    onReport = { onReport(link) },
                    onDelete = { onDelete(link) },
                    onOpenExternal = { onOpenExternal(link) },
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        itemsIndexed(items = state.links, key = { _, link -> link.id }) { index, link ->
            SlimLinkRow(
                link = link,
                selected = selectedId != null && link.id == selectedId,
                fetching = link.id in state.fetchingIds,
                aiBusy = link.id in state.aiBusyIds,
                ytBusy = link.id in state.ytBusyIds,
                onClick = { onClick(link) },
                onRating = { viewModel.setRating(link, it) },
                onFlag = { viewModel.setFlag(link, it) },
                onToggleRead = { viewModel.toggleRead(link) },
                onFetch = { viewModel.fetchOne(link) },
                onAiClassify = { viewModel.classifyOne(link) },
                onYoutubeSummary = { onSummarize(link) },
                onNote = { onNote(link) },
                onCopy = { onCopy(link.openUrl) },
                onShare = { onShare(link) },
                onReport = { onReport(link) },
                onDelete = { onDelete(link) },
                onOpenExternal = { onOpenExternal(link) },
            )
            if (index < state.links.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp, end = 12.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

/** 우측 하단 컴팩트 pill FAB. */
@Composable
private fun PillFab(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 5.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "TXT 가져오기",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

// ---------------------------------------------------------------- 배너 / 상태

@Composable
private fun UpdateBanner(
    version: String,
    progress: Int?,
    onUpdate: () -> Unit,
    onNotes: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f).clickable { onNotes() }) {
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
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "업데이트 안내 닫기", modifier = Modifier.size(15.dp))
                    }
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(3.dp).padding(top = 4.dp),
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

@Composable
private fun FetchBanner(progress: AutoFetchProgress, onStop: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = FullReview.progressText(progress.done, progress.total),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onStop) { Text("중단", style = MaterialTheme.typography.labelSmall) }
        }
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(3.dp),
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
                    modifier = Modifier.size(44.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "보관함이 비어 있어요",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "링크가 담긴 .txt 파일이나 LinkDeck .json 백업을 가져오면 한 번에 쌓여요.\n" +
                        "브라우저·유튜브에서 '공유하기 → LinkDeck' 으로 보내도 바로 담겨요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Button(onClick = onImport) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(".txt / .json 가져오기")
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
                Spacer(Modifier.height(10.dp))
                Text("조건에 맞는 링크가 없어요", style = MaterialTheme.typography.titleSmall)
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

// ---------------------------------------------------------------- 결과 시트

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
                    text = when {
                        summary.backupFormat && summary.added > 0 -> "백업에서 ${summary.added}개를 복원했어요"
                        summary.added > 0 -> "${summary.added}개 새 링크를 가져왔어요"
                        else -> "새로 추가된 링크가 없어요"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (summary.backupFormat) {
                Text(
                    text = "태그·AI/유튜브 요약·메모·즐겨찾기·읽음 상태까지 함께 복원했어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summary.duplicates > 0) {
                Text(
                    text = "중복 ${summary.duplicates}개는 이미 보관 중이라 건너었어요",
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
            if (summary.added > 0 && !summary.backupFormat) {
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
    onRating: (Int) -> Unit,
    onFlag: (LinkFlag) -> Unit,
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
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            LinkMarkControls(
                rating = link.rating,
                flag = link.flag,
                onRating = onRating,
                onFlag = onFlag,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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

/**
 * `+` 로 링크를 직접 넣는 창(1.8.4).
 *
 * 다른 앱에서 '공유하기'를 거치지 않고, 클립보드에 복사해 둔 링크를 그대로 붙여넣어 넣는다.
 * 창을 열 때 클립보드에 http(s) 주소가 있으면 입력창을 미리 채워 두므로, 확인하고 [추가]만 누르면 된다.
 * 여러 줄을 붙여넣으면 그 안의 링크를 모두 넣는다([PasteLinks]).
 */
@Composable
private fun AddLinkDialog(
    initialText: String,
    readClipboard: () -> String,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // 클립보드에 링크가 있을 때만 미리 채운다(그 밖의 글은 주소가 아니므로 버린다).
    var text by remember {
        mutableStateOf(if (PasteLinks.hasUrl(initialText)) initialText.trim() else "")
    }
    val count = PasteLinks.urls(text).size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("링크 추가") },
        text = {
            Column {
                Text(
                    text = "클립보드에 복사해 둔 링크를 그대로 붙여넣으세요. 여러 줄이면 그 안의 링크를 모두 추가해요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(20000) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("http:// 또는 https:// 링크") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { readClipboard().let { if (it.isNotBlank()) text = it.take(20000) } },
                    ) {
                        Text("클립보드 붙여넣기", fontSize = 13.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = PasteLinks.countLabel(text).ifBlank { if (text.isBlank()) "" else "링크 없음" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (count > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(text) }, enabled = count > 0) {
                Text(PasteLinks.addLabel(text))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
    )
}
