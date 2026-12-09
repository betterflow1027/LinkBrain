package com.linkdeck.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linkdeck.app.data.Classifier
import com.linkdeck.app.data.ClassifyRule
import com.linkdeck.app.data.DomainState
import com.linkdeck.app.data.LinkFilter
import com.linkdeck.app.data.SearchQuery

internal val IncludeColor = Color(0xFF0E9F6E)
internal val ExcludeColor = Color(0xFFE53935)

/** 검색 연산자 칩. */
@Composable
internal fun QuickChip(label: String, active: Boolean = false, onClick: () -> Unit) {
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

/** 도메인·카테고리 3단계 칩 (없음 → 포함 → 제외). */
@Composable
internal fun DomainChip(domain: String, count: Int, state: DomainState, onClick: () -> Unit) {
    val accent = when (state) {
        DomainState.Include -> IncludeColor
        DomainState.Exclude -> ExcludeColor
        DomainState.None -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val label = when (state) {
        DomainState.Include -> "+ $domain"
        DomainState.Exclude -> "- $domain"
        DomainState.None -> if (count > 0) "$domain $count" else domain
    }
    FilterChip(
        selected = state != DomainState.None,
        onClick = onClick,
        label = {
            Text(
                text = label,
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

@Composable
internal fun StateChip(label: String, active: Boolean, accent: Color, onClick: () -> Unit) {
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

/**
 * 도메인·고급 필터 시트.
 * 상단에 출처·카테고리 빠른 필터, 아래에 도메인 포함/제외 전체 목록.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DomainFilterSheet(
    domains: List<Pair<String, Int>>,
    domainState: (String) -> DomainState,
    onSet: (String, DomainState) -> Unit,
    onClear: () -> Unit,
    filter: LinkFilter,
    sourceCounts: Map<String, Int>,
    categoryCounts: Map<String, Int>,
    onSelectFilter: (LinkFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sources = remember(sourceCounts) {
        listOf(
            "GeekNews", "YouTube", "GitHub", "X", "Threads", "Reddit", "WikiDocs",
            "파이토치 한국", "브런치", "네이버 블로그", "티스토리",
        ).filter { (sourceCounts[it] ?: 0) > 0 }
    }
    val categories = remember(categoryCounts) {
        Classifier.CATEGORIES.filter { (categoryCounts[it] ?: 0) > 0 }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("도메인 · 고급 필터", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "출처·카테고리는 한 번 누르면 그 조건만, 도메인은 + 포함 / - 제외로 바꿔요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onClear) { Text("도메인 해제") }
            }

            if (sources.isNotEmpty() || categories.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "출처", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sources, key = { "src:$it" }) { source ->
                        QuickChip(
                            label = "$source ${sourceCounts[source] ?: 0}",
                            active = (filter as? LinkFilter.BySource)?.source == source,
                        ) { onSelectFilter(LinkFilter.BySource(source)) }
                    }
                }
                if (categories.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "카테고리", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { "cat:$it" }) { category ->
                            QuickChip(
                                label = "$category ${categoryCounts[category] ?: 0}",
                                active = (filter as? LinkFilter.ByCategory)?.category == category,
                            ) { onSelectFilter(LinkFilter.ByCategory(category)) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
            }

            Spacer(Modifier.height(8.dp))
            if (domains.isEmpty()) {
                Text(
                    "아직 도메인이 없어요. .txt 를 가져오면 여기에 쌓여요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RulesSheet(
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
                "키워드가 제목·설명·도메인·주소에 들어 있으면 그 카테고리로 덮어써요.",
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
                        Text(rule.keyword, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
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
internal fun SearchBuilderSheet(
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

/** 값 후보 한 줄 (도메인/카테고리 원탭 입력). */
@Composable
internal fun ValueRow(title: String, values: List<String>, onValue: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(
            text = title,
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
                FilterChip(
                    selected = false,
                    onClick = { onValue(value) },
                    label = { Text(value, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    shape = RoundedCornerShape(50),
                )
            }
        }
    }
}

/** 최근 검색 한 줄. */
@Composable
internal fun RecentSearchRow(
    recents: List<String>,
    onRecent: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                text = "최근",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 9.dp),
            )
        }
        items(items = recents, key = { it }) { recent ->
            FilterChip(
                selected = false,
                onClick = { onRecent(recent) },
                label = {
                    Text(recent, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                trailingIcon = {
                    IconButton(onClick = { onRemove(recent) }, modifier = Modifier.size(18.dp)) {
                        Icon(Icons.Rounded.Remove, contentDescription = "최근 검색 삭제", modifier = Modifier.size(12.dp))
                    }
                },
                shape = RoundedCornerShape(50),
            )
        }
        item {
            TextButton(onClick = onClear) { Text("지우기", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/** 내보내기 / 백업 시트. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportSheet(
    totalCount: Int,
    currentCount: Int,
    onSave: (com.linkdeck.app.data.ExportFormat, Boolean) -> Unit,
    onShare: (com.linkdeck.app.data.ExportFormat, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentOnly by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("내보내기 / 백업", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "링크를 파일로 내보내요. JSON 은 복원용 백업이고, TXT·마크다운은 다른 앱에 붙여넣을 목록이에요. " +
                    "API 키와 보안 설정은 어느 형식에도 담기지 않아요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(10.dp))
            Text("대상", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickChip("전체 링크 (${"%,d".format(totalCount)}건)", !currentOnly) { currentOnly = false }
                QuickChip(
                    label = "현재 필터/검색 결과 (${"%,d".format(currentCount)}건)",
                    active = currentOnly,
                ) { currentOnly = true }
            }
            if (currentOnly && currentCount == 0) {
                Text(
                    "지금 조건에 맞는 링크가 없어요.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(12.dp))
            ExportOption(
                title = "JSON 백업 (.json)",
                description = "제목·URL·날짜·출처·카테고리·태그·AI/유튜브 요약·메모·★·읽음 상태를 모두 담아요. 나중에 가져오기로 그대로 복원할 수 있어요.",
                onSave = { onSave(com.linkdeck.app.data.ExportFormat.JSON, currentOnly) },
            )
            Spacer(Modifier.height(8.dp))
            ExportOption(
                title = "텍스트 (.txt)",
                description = "날짜·출처·제목·주소와 요약/메모를 읽기 좋은 목록으로. 파일로 저장하거나 다른 앱으로 바로 보내요.",
                onSave = { onSave(com.linkdeck.app.data.ExportFormat.TXT, currentOnly) },
                onShare = { onShare(com.linkdeck.app.data.ExportFormat.TXT, currentOnly) },
            )
            Spacer(Modifier.height(8.dp))
            ExportOption(
                title = "마크다운 (.md)",
                description = "카테고리별 [제목](URL) 목록. 노션·옵시디언에 바로 붙여넣을 수 있어요.",
                onSave = { onSave(com.linkdeck.app.data.ExportFormat.MARKDOWN, currentOnly) },
                onShare = { onShare(com.linkdeck.app.data.ExportFormat.MARKDOWN, currentOnly) },
            )

            Spacer(Modifier.height(10.dp))
            Text(
                "복원: 메뉴 → .txt/.json 가져오기에서 백업 파일을 고르면 중복 주소는 건너뛰고 태그·요약·메모·★·읽음까지 되살려요.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ExportOption(
    title: String,
    description: String,
    onSave: () -> Unit,
    onShare: (() -> Unit)? = null,
) {
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = onSave) {
                    Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("파일로 저장")
                }
                if (onShare != null) {
                    OutlinedButton(onClick = onShare) { Text("공유") }
                }
            }
        }
    }
}
