package com.linkdeck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.sp
import com.linkdeck.app.data.Classifier
import com.linkdeck.app.data.ClassifyRule
import com.linkdeck.app.data.DomainState
import com.linkdeck.app.data.LinkFilter
import com.linkdeck.app.data.LinkFlag
import com.linkdeck.app.data.LinkMarks
import com.linkdeck.app.data.SearchQuery

internal val IncludeColor = Color(0xFF0E9F6E)
internal val ExcludeColor = Color(0xFFE53935)

private val PillShape = RoundedCornerShape(50)

/**
 * 작은 알약 버튼. Material FilterChip 의 테두리·체크 표시 없이 면 색만 바꾼다.
 * 검색 연산자 칩과 필터 태그가 같은 모양을 쓴다.
 */
@Composable
internal fun TagPill(
    label: String,
    selected: Boolean = false,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = PillShape,
        color = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 검색 연산자 칩. */
@Composable
internal fun QuickChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    TagPill(label = label, selected = active, onClick = onClick)
}

/** 출처 빠른 선택 칩(하나만 선택). */
@Composable
private fun SourceTagChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    TagPill(label = if (count > 0) "$label · $count" else label, selected = selected, onClick = onClick)
}

/**
 * 도메인·카테고리 3단계 칩. 누를 때마다 `포함(+) → 제외(−) → 해제` 로 돈다.
 * 선택 상태는 면 색과 앞의 +/− 기호로만 보여준다(테두리 없음).
 */
@Composable
internal fun TagFilterChip(
    label: String,
    count: Int,
    state: DomainState,
    onClick: () -> Unit,
) {
    val accent = when (state) {
        DomainState.Include -> IncludeColor
        DomainState.Exclude -> ExcludeColor
        DomainState.None -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        onClick = onClick,
        shape = PillShape,
        color = if (state == DomainState.None) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            accent.copy(alpha = 0.12f)
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state != DomainState.None) {
                Text(
                    text = if (state == DomainState.Include) "+" else "−",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = label,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = if (state == DomainState.None) FontWeight.Medium else FontWeight.SemiBold,
                color = if (state == DomainState.None) MaterialTheme.colorScheme.onSurface else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count > 0) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$count",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }
        }
    }
}

/** 적용 중인 필터 하나. */
internal enum class ActiveFilterKind { Domain, Category, Rating, Flag }

internal data class ActiveFilter(
    val label: String,
    val kind: ActiveFilterKind,
    val include: Boolean,
    val flag: LinkFlag = LinkFlag.NONE,
)

/**
 * 도메인·카테고리 필터 시트.
 *
 * 위쪽에 지금 적용 중인 조건을 알약으로 모아 두고(눌러서 하나씩 해제, 초기화 한 번),
 * 아래는 출처·카테고리·도메인 태그 구름. 태그를 누르면 포함 → 제외 → 해제 순으로 바뀐다.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DomainFilterSheet(
    domains: List<Pair<String, Int>>,
    domainState: (String) -> DomainState,
    categoryState: (String) -> DomainState,
    onCycleDomain: (String) -> Unit,
    onCycleCategory: (String) -> Unit,
    onSetDomain: (String, DomainState) -> Unit,
    onSetCategory: (String, DomainState) -> Unit,
    includeDomains: Set<String>,
    excludeDomains: Set<String>,
    includeCategories: Set<String>,
    excludeCategories: Set<String>,
    minRating: Int?,
    minRatingExcluded: Boolean,
    onCycleRating: (Int) -> Unit,
    onClearRating: () -> Unit,
    flagState: (LinkFlag) -> DomainState,
    onCycleFlag: (LinkFlag) -> Unit,
    onSetFlag: (LinkFlag, DomainState) -> Unit,
    includeFlags: Set<LinkFlag>,
    excludeFlags: Set<LinkFlag>,
    filter: LinkFilter,
    sourceCounts: Map<String, Int>,
    categoryCounts: Map<String, Int>,
    onSelectFilter: (LinkFilter) -> Unit,
    onClear: () -> Unit,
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
    val active = remember(
        includeDomains, excludeDomains, includeCategories, excludeCategories,
        minRating, minRatingExcluded, includeFlags, excludeFlags,
    ) {
        buildList {
            includeDomains.sorted().forEach { add(ActiveFilter(it, ActiveFilterKind.Domain, include = true)) }
            excludeDomains.sorted().forEach { add(ActiveFilter(it, ActiveFilterKind.Domain, include = false)) }
            includeCategories.sorted().forEach { add(ActiveFilter(it, ActiveFilterKind.Category, include = true)) }
            excludeCategories.sorted().forEach { add(ActiveFilter(it, ActiveFilterKind.Category, include = false)) }
            if (minRating != null) {
                add(
                    ActiveFilter(
                        label = "★ ${minRating}+",
                        kind = ActiveFilterKind.Rating,
                        include = !minRatingExcluded,
                    ),
                )
            }
            includeFlags.forEach { add(ActiveFilter("${it.emoji} ${it.label}", ActiveFilterKind.Flag, true, it)) }
            excludeFlags.forEach { add(ActiveFilter("${it.emoji} ${it.label}", ActiveFilterKind.Flag, false, it)) }
        }
    }

    fun ratingStateOf(threshold: Int): DomainState = when {
        minRating != threshold -> DomainState.None
        minRatingExcluded -> DomainState.Exclude
        else -> DomainState.Include
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("필터", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClear, enabled = active.isNotEmpty()) { Text("초기화") }
            }
            Text(
                "태그를 한 번 누르면 포함(+), 두 번 누르면 제외(−), 세 번이면 해제돼요. 별점·깃발도 같아요.",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (active.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        "적용 중 ${active.size}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(7.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        active.forEach { item ->
                            val accent = if (item.include) IncludeColor else ExcludeColor
                            Surface(
                                onClick = {
                                    when (item.kind) {
                                        ActiveFilterKind.Domain -> onSetDomain(item.label, DomainState.None)
                                        ActiveFilterKind.Category -> onSetCategory(item.label, DomainState.None)
                                        ActiveFilterKind.Rating -> onClearRating()
                                        ActiveFilterKind.Flag -> onSetFlag(item.flag, DomainState.None)
                                    }
                                },
                                shape = PillShape,
                                color = accent.copy(alpha = 0.12f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = (if (item.include) "포함 " else "제외 ") + item.label,
                                        fontSize = 11.5.sp,
                                        color = accent,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "${item.label} 해제",
                                        modifier = Modifier.size(12.dp),
                                        tint = accent,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (sources.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("출처")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sources.forEach { source ->
                        SourceTagChip(
                            label = source,
                            count = sourceCounts[source] ?: 0,
                            selected = (filter as? LinkFilter.BySource)?.source == source,
                        ) { onSelectFilter(LinkFilter.BySource(source)) }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("별점")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(1, 3, 4, 5).forEach { threshold ->
                    TagFilterChip(
                        label = "★ ${threshold}+",
                        count = 0,
                        state = ratingStateOf(threshold),
                    ) { onCycleRating(threshold) }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("깃발")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LinkFlag.choices.forEach { option ->
                    TagFilterChip(
                        label = if (option.isSet) "${option.emoji} ${option.label}" else "깃발 없음",
                        count = 0,
                        state = flagState(option),
                    ) { onCycleFlag(option) }
                }
            }

            if (categories.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("카테고리")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { category ->
                        TagFilterChip(
                            label = category,
                            count = categoryCounts[category] ?: 0,
                            state = categoryState(category),
                        ) { onCycleCategory(category) }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("도메인")
            if (domains.isEmpty()) {
                Text(
                    "아직 도메인이 없어요. .txt 를 가져오면 여기에 쌓여요.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    domains.take(MAX_DOMAIN_CHIPS).forEach { (domain, count) ->
                        TagFilterChip(
                            label = domain,
                            count = count,
                            state = domainState(domain),
                        ) { onCycleDomain(domain) }
                    }
                }
                if (domains.size > MAX_DOMAIN_CHIPS) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "도메인 ${domains.size - MAX_DOMAIN_CHIPS}개는 검색창의 site: 로 좁힐 수 있어요.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(onClick = onDismiss) { Text("닫기") }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(bottom = 6.dp),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 한 시트에 그리는 도메인 칩 상한(보관함이 아주 클 때 시트가 무거워지지 않게). */
private const val MAX_DOMAIN_CHIPS = 80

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
    var starPlus by remember { mutableStateOf(seed.minRating) }
    var starExact by remember { mutableStateOf(seed.exactRating) }
    var flags by remember { mutableStateOf(seed.flags) }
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
        starPlus?.let { parts.add("star:${it}+") }
        starExact?.let { parts.add("star:$it") }
        flags.forEach { parts.add("flag:${it.key}") }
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
                    TagFilterChip(
                        label = domain,
                        count = 0,
                        state = state,
                    ) {
                        run {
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
                        }
                    }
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
                    TagFilterChip(
                        label = item,
                        count = 0,
                        state = state,
                    ) {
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
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("상태", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickChip("안 읽음", unread == true) { unread = if (unread == true) null else true }
                QuickChip("읽음", unread == false) { unread = if (unread == false) null else false }
                QuickChip("별점 있음", starred == true) { starred = if (starred == true) null else true }
            }

            Spacer(Modifier.height(8.dp))
            Text("별점", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 3, 4).forEach { threshold ->
                    QuickChip("★ ${threshold}+", starPlus == threshold) {
                        starPlus = if (starPlus == threshold) null else threshold
                        starExact = null
                    }
                }
                QuickChip("★ 5", starExact == LinkMarks.MAX_RATING) {
                    starExact = if (starExact == LinkMarks.MAX_RATING) null else LinkMarks.MAX_RATING
                    starPlus = null
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("깃발", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinkFlag.choices.forEach { option ->
                    val selected = flags == setOf(option)
                    QuickChip(
                        label = if (option.isSet) "${option.emoji} ${option.label}" else "깃발 없음",
                        active = selected,
                    ) { flags = if (selected) emptySet() else setOf(option) }
                }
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
                        starPlus = null
                        starExact = null
                        flags = emptySet()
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
    val minRating: Int?,
    val exactRating: Int?,
    val flags: Set<LinkFlag>,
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
            val flags = LinkedHashSet<LinkFlag>()
            var unread: Boolean? = null
            var starred: Boolean? = null
            var minRating: Int? = null
            var exactRating: Int? = null
            parsed.groups.forEach { group ->
                sites.addAll(group.sites)
                notSites.addAll(group.notSites)
                categories.addAll(group.categories)
                notCategories.addAll(group.notCategories)
                terms.addAll(group.terms)
                negations.addAll(group.negations)
                group.unread?.let { unread = it }
                group.starred?.let { starred = it }
                group.minRating?.let { minRating = minRating ?: it }
                group.ratings.firstOrNull()?.let { exactRating = exactRating ?: it }
                flags.addAll(group.flags)
            }
            return BuilderSeed(
                sites = sites.distinct(),
                notSites = notSites.distinct(),
                categories = categories.distinct(),
                notCategories = notCategories.distinct(),
                unread = unread,
                starred = starred,
                minRating = minRating,
                exactRating = exactRating,
                flags = flags,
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
                TagPill(label = value) { onValue(value) }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                TagPill(label = recent) { onRecent(recent) }
                IconButton(onClick = { onRemove(recent) }, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = "최근 검색 삭제", modifier = Modifier.size(12.dp))
                }
            }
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
