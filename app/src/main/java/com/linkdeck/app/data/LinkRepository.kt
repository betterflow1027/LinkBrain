package com.linkdeck.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** .txt 가져오기 결과. */
data class ImportResult(
    /** 파일 안에서 찾은 URL 출현 수 */
    val urlCount: Int = 0,
    /** 파일 안에서 정리한 고유 링크 수 */
    val uniqueCount: Int = 0,
    /** 새로 보관함에 들어간 수 */
    val added: Int = 0,
    /** 이미 있거나 파일 안에서 겹쳐서 건너뛴 수 (urlCount - added) */
    val duplicates: Int = 0,
    /** 대화 내보내기 형식이었는지 */
    val conversationFormat: Boolean = false,
    /** LinkDeck JSON 백업 파일을 복원했는지 */
    val backupFormat: Boolean = false,
    /** 파일을 읽지 못했을 때의 안내 문구 */
    val error: String? = null,
) {
    val hasLinks: Boolean get() = urlCount > 0
}

/** DB + 메타데이터 수집 + .txt 임포트 + 검색 기록을 화면에서 쓰기 좋게 감싼 저장소. */
class LinkRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = LinkDatabase(appContext)
    private val resolver = MetadataResolver(appContext)
    private val history = SearchHistory(appContext)
    private val ai = AiClassifier()
    private val youtube = YouTubeSummarizer()
    private val io = Dispatchers.IO

    data class FetchResult(val link: Link?, val success: Boolean)

    suspend fun totalCount(): Int = withContext(io) { db.count() }

    suspend fun counts(): LinkCounts = withContext(io) { db.counts() }

    suspend fun sourceCounts(): Map<String, Int> = withContext(io) { db.sourceCounts() }

    suspend fun domainCounts(): Map<String, Int> = withContext(io) { db.domainCounts() }

    suspend fun categoryCounts(): Map<String, Int> = withContext(io) { db.categoryCounts() }

    suspend fun query(query: LinkQuery): List<Link> = withContext(io) { db.query(query) }

    suspend fun find(id: String): Link? = withContext(io) { db.findById(id) }

    /**
     * 전체 검토에서 확인할 링크 id (제목 없는 것 먼저, 최신순) — 보관함 **전체**에서 뽑는다.
     * @param includeFailed true 면 예전 실패 표시를 무시하고 다시 잡는다(수동 `미수집 제목·썸네일 채우기`).
     */
    suspend fun pendingIds(includeFailed: Boolean = false): List<String> =
        withContext(io) { db.pendingIds(includeFailed) }

    /** id 묶음의 링크를 읽는다(검토 묶음 40건 단위). */
    suspend fun linksByIds(ids: List<String>): List<Link> = withContext(io) { db.linksByIds(ids) }

    /** 아직 다 채우지 못한 링크 수(검토 후 남은 미수집 안내). */
    suspend fun incompleteCount(): Int = withContext(io) { db.countIncomplete() }

    /**
     * 주소만으로 썸네일이 정해지는 유튜브 링크의 대표 이미지를 네트워크 없이 바로 채운다.
     * 앱을 열 때 한 번 돌려, 1.6.0 이전에 들어온 영상 링크에도 썸네일이 보이게 한다.
     */
    suspend fun backfillOfflineThumbnails(): Int = withContext(io) {
        var changed = 0
        for (link in db.pendingOfflineThumbnails()) {
            val image = MetadataHeuristics.offlineThumbnail(link.url, link.openUrl)
            if (image.isNotBlank()) {
                db.setImage(link.id, image)
                changed++
            }
        }
        changed
    }

    /** 제목·썸네일이 비어 있는 링크를 다시 시도할 수 있게 표시를 되돌린다. */
    suspend fun resetUncollected(): Int = withContext(io) { db.resetUncollected() }

    suspend fun setFavorite(id: String, favorite: Boolean) = withContext(io) { db.setFavorite(id, favorite) }

    /** 별점 0~5 저장. `is_favorite` 도 함께 맞춘다. */
    suspend fun setRating(id: String, rating: Int) = withContext(io) { db.setRating(id, rating) }

    /** 4색 깃발 저장. */
    suspend fun setFlag(id: String, flag: LinkFlag) = withContext(io) { db.setFlag(id, flag) }

    suspend fun setRead(id: String, read: Boolean) = withContext(io) { db.setRead(id, read) }

    suspend fun setNote(id: String, note: String) = withContext(io) { db.setNote(id, note) }

    suspend fun delete(id: String) = withContext(io) { db.delete(id) }

    suspend fun markAllReadCount(): Int = withContext(io) { db.markAllRead() }

    suspend fun resetTitlesForRetry(): Int = withContext(io) { db.resetFetchedForRetry() }

    // ------------------------------------------------------------ 검색 기록

    suspend fun recentSearches(): List<String> = withContext(io) { history.load() }

    suspend fun rememberSearch(query: String): List<String> = withContext(io) {
        if (query.isBlank()) history.load() else history.push(query)
    }

    suspend fun removeSearch(query: String): List<String> = withContext(io) { history.remove(query) }

    suspend fun clearSearches(): List<String> = withContext(io) { history.clear() }

    // ------------------------------------------------------------ 분류 규칙

    suspend fun rules(): List<ClassifyRule> = withContext(io) { db.rules() }

    suspend fun addRule(keyword: String, category: String): List<ClassifyRule> = withContext(io) {
        if (keyword.isNotBlank()) db.addRule(keyword, category)
        db.rules()
    }

    suspend fun deleteRule(id: String): List<ClassifyRule> = withContext(io) {
        db.deleteRule(id)
        db.rules()
    }

    /** 저장된 링크를 지금의 규칙으로 다시 분류한다. */
    suspend fun reclassifyAll(): Int = withContext(io) {
        val rules = db.rules()
        val items = db.all().map { link ->
            val classification = Classifier.classify(
                url = link.openUrl,
                domain = link.domainLabel,
                title = link.title,
                description = link.description,
                source = link.source,
                rules = rules,
            )
            Triple(link.id, classification.category, classification.tags)
        }
        db.updateClassifications(items)
    }

    // ------------------------------------------------------------ AI 분류

    suspend fun aiCandidates(scope: AiScope): List<Link> = withContext(io) { db.aiCandidates(scope) }

    suspend fun unclassifiedCount(): Int = withContext(io) { db.unclassifiedCount() }

    suspend fun applyAiResults(updates: List<AiUpdate>): Int = withContext(io) { db.applyAiResults(updates) }

    /** 한 묶음(최대 [AiBatch.BATCH_SIZE]건)을 AI 로 분류한다. 네트워크 작업이라 IO 로 넘긴다. */
    suspend fun classifyChunk(
        provider: AiProvider,
        model: String,
        apiKey: String,
        items: List<AiItem>,
        onRetry: ((String) -> Unit)? = null,
    ): List<AiResult> = withContext(io) {
        ai.classifyChunk(
            provider = provider,
            model = model,
            apiKey = apiKey,
            items = items,
            allowedCategories = Classifier.CATEGORIES,
            onRetry = onRetry,
        )
    }

    suspend fun testAiConnection(provider: AiProvider, model: String, apiKey: String): String =
        withContext(io) { ai.testConnection(provider, model, apiKey) }

    // ------------------------------------------------------------ 유튜브 핵심 요약

    /** 유튜브 자막(또는 Gemini 영상 분석)으로 핵심 5줄 + 포인트를 받아 DB 에 저장한다. */
    suspend fun summarizeYoutube(
        link: Link,
        provider: AiProvider,
        model: String,
        apiKey: String,
    ): YouTubeSummary = withContext(io) {
        val result = youtube.summarize(
            provider = provider,
            model = model,
            apiKey = apiKey,
            videoUrl = link.openUrl,
            fallbackTitle = link.title,
        )
        db.setYoutubeSummary(link.id, result.summary)
        result
    }

    suspend fun setYoutubeSummary(id: String, summary: String) = withContext(io) {
        db.setYoutubeSummary(id, summary)
    }

    // ------------------------------------------------------------ 유튜브 재생목록 동기화

    private val playlists = PlaylistStore(appContext)
    private val playlistFetcher = PlaylistFetcher()

    /** 등록된 재생목록과 설정. */
    suspend fun playlistData(): PlaylistData = withContext(io) { playlists.load() }

    /**
     * 재생목록을 추가하고 바로 한 번 읽어 보관함에 넣는다.
     * 주소에서 ID 를 못 뽑거나, 비공개·삭제된 재생목록이면 그 이유를 돌려준다.
     */
    suspend fun addPlaylist(
        input: String,
        label: String,
        tag: String,
        category: String,
    ): PlaylistAddResult = withContext(io) {
        val playlistId = YouTubePlaylist.playlistId(input)
            ?: return@withContext PlaylistAddResult(
                ok = false,
                message = "재생목록 주소가 아니에요. 유튜브에서 재생목록을 연 뒤 " +
                    "주소창의 ?list=PL… 전체를 붙여넣거나 PL… ID 를 넣어 주세요.",
            )
        var data = playlists.load()
        if (data.items.any { it.playlistId == playlistId }) {
            return@withContext PlaylistAddResult(
                ok = false,
                message = "이미 등록된 재생목록이에요.",
                items = data.items,
            )
        }
        val fetched = playlistFetcher.fetch(playlistId)
        val feed = fetched.feed
            ?: return@withContext PlaylistAddResult(false, fetched.error, items = data.items)

        val item = PlaylistSource(
            id = "pl-${playlistId.takeLast(10)}-${System.currentTimeMillis().toString().takeLast(4)}",
            playlistId = playlistId,
            label = label.trim().take(40),
            tag = tag.trim().take(20),
            category = category,
            enabled = true,
            feedTitle = feed.title,
        )
        data = data.copy(items = data.items + item)
        playlists.save(data)
        PlaylistScheduler.reschedule(appContext, force = true)

        val report = syncPlaylists(onlyId = item.id, manual = true)
        val name = item.displayName
        val message = when {
            report.failed > 0 -> "「$name」을(를) 추가했지만 영상을 가져오지 못했어요: ${report.firstError}"
            feed.videos.isEmpty() ->
                "「$name」 재생목록을 추가했어요. 지금은 영상이 없어요(비어 있거나 공개 범위 밖)."
            report.added > 0 ->
                "「$name」 추가 · 영상 ${feed.videos.size}개 중 ${report.added}개를 보관함에 넣었어요"
            else ->
                "「$name」 추가 · 영상 ${feed.videos.size}개 모두 이미 보관함에 있어요"
        }
        PlaylistAddResult(
            ok = report.failed == 0,
            message = message,
            source = item,
            added = report.added,
            total = feed.videos.size,
            items = report.items,
        )
    }

    /**
     * 등록된 재생목록을 읽어 새 영상을 보관함에 넣는다.
     * 이미 있는 주소는 [LinkDatabase.insertLinks] 가 건너뛰므로 몇 번을 실행해도 중복되지 않는다.
     */
    suspend fun syncPlaylists(onlyId: String? = null, manual: Boolean = false): PlaylistSyncReport =
        withContext(io) {
            var data = playlists.load()
            val targets = data.items.filter { it.enabled && (onlyId == null || it.id == onlyId) }
            if (targets.isEmpty()) {
                return@withContext PlaylistSyncReport(items = data.items, skipped = true)
            }
            val rules = db.rules()
            var synced = 0
            var added = 0
            var failed = 0
            var firstError = ""
            val fresh = ArrayList<PlaylistSource>()
            for (item in targets) {
                val now = System.currentTimeMillis()
                val result = playlistFetcher.fetch(item.playlistId)
                val feed = result.feed
                if (feed == null) {
                    failed++
                    if (firstError.isBlank()) firstError = result.error
                    fresh += item.copy(lastSyncAt = now, lastError = result.error)
                    continue
                }
                val rows = feed.videos.map { video -> playlistRow(item, video, rules) }
                val inserted = if (rows.isEmpty()) 0 else db.insertLinks(rows)
                synced++
                added += inserted
                fresh += item.copy(
                    lastSyncAt = now,
                    lastAdded = inserted,
                    lastError = "",
                    feedTitle = feed.title.ifBlank { item.feedTitle },
                )
            }
            val merged = fresh.associateBy { it.id }
            data = data.copy(
                items = data.items.map { merged[it.id] ?: it },
                lastRunAt = System.currentTimeMillis(),
            )
            playlists.save(data)
            PlaylistSyncReport(
                synced = synced,
                added = added,
                failed = failed,
                firstError = firstError,
                items = data.items,
            )
        }

    /**
     * 앱을 열 때 한 번. `앱 열 때 자동 동기화` 가 켜져 있고, 마지막 실행에서 10분이 지났을 때만 읽는다
     * (앱을 자주 열어도 유튜브에 같은 요청을 반복하지 않게).
     */
    suspend fun syncPlaylistsOnOpen(): PlaylistSyncReport? = withContext(io) {
        val data = playlists.load()
        if (!data.settings.autoOnOpen) return@withContext null
        if (data.items.none { it.enabled }) return@withContext null
        if (System.currentTimeMillis() - data.lastRunAt < OPEN_THROTTLE_MS) return@withContext null
        syncPlaylists(manual = false)
    }

    suspend fun setPlaylistEnabled(id: String, enabled: Boolean): PlaylistData = withContext(io) {
        val data = playlists.load()
        val updated = data.copy(items = data.items.map { if (it.id == id) it.copy(enabled = enabled) else it })
        playlists.save(updated)
        if (updated.settings.intervalHours > 0) PlaylistScheduler.reschedule(appContext, force = true)
        updated
    }

    suspend fun deletePlaylist(id: String): PlaylistData = withContext(io) {
        val data = playlists.load()
        val updated = data.copy(items = data.items.filterNot { it.id == id })
        playlists.save(updated)
        if (updated.settings.intervalHours > 0) PlaylistScheduler.reschedule(appContext, force = true)
        updated
    }

    suspend fun savePlaylistSettings(settings: PlaylistSettings): PlaylistData = withContext(io) {
        val data = playlists.load()
        val updated = data.copy(settings = settings)
        playlists.save(updated)
        PlaylistScheduler.reschedule(appContext, force = true)
        updated
    }

    /** 재생목록 영상 한 개를 보관함에 넣을 값으로 만든다. */
    private fun playlistRow(
        item: PlaylistSource,
        video: PlaylistVideo,
        rules: List<ClassifyRule>,
    ): NewLink {
        val url = UrlUtils.normalize(video.url)
        val domain = UrlUtils.domainOf(url)
        val classification = Classifier.classify(
            url = url,
            domain = domain,
            title = video.title,
            description = "",
            source = "YouTube",
            rules = rules,
        )
        val tags = buildList {
            if (item.tag.isNotBlank()) add(item.tag)
            addAll(classification.tags)
        }.distinct().take(6)
        return NewLink(
            url = url,
            title = video.title.take(300),
            source = "YouTube",
            sourceLabel = item.label.take(40),
            domain = domain,
            category = item.category.ifBlank { classification.category },
            tags = tags,
            timestamp = PlaylistRss.stamp(video.published).ifBlank { nowStamp() },
            imageUrl = video.thumbnail,
            playlistId = item.playlistId,
        )
    }

    // ------------------------------------------------------------ 내보내기 / 백업

    /** 선택한 링크를 JSON 백업 문자열로. API 키·AI 설정은 포함하지 않는다. */
    suspend fun exportBackupJson(links: List<Link>): String = withContext(io) {
        BackupFormat.toJson(links)
    }

    suspend fun exportText(links: List<Link>): String = withContext(io) {
        BackupFormat.toText(links)
    }

    suspend fun exportMarkdown(links: List<Link>): String = withContext(io) {
        BackupFormat.toMarkdown(links)
    }

    /** JSON 백업 복원. 백업 형식이 아니면 null. */
    suspend fun restoreBackup(text: String): RestoreResult? = withContext(io) {
        val items = BackupFormat.parse(text) ?: return@withContext null
        db.insertRestored(items)
    }


    // ------------------------------------------------------------ 공유하기

    /** 공유받은 링크 저장. alreadyExists 가 true 면 기존 링크를 돌려준다. */
    suspend fun saveShared(rawText: String, subject: String?): Pair<Link?, Boolean> = withContext(io) {
        val raw = UrlUtils.findFirstUrl(rawText)
            ?: UrlUtils.findFirstUrl(subject)
            ?: return@withContext null to false
        val normalized = UrlUtils.normalize(raw)
        db.findByUrl(normalized)?.let { return@withContext it to true }
        val title = UrlUtils.sanitizeSharedTitle(subject, normalized)
        val inserted = db.insertLink(newLink(normalized, title, "", ""))
        inserted to false
    }

    private fun newLink(
        url: String,
        title: String,
        sourceLabel: String,
        timestamp: String,
    ): NewLink {
        val domain = UrlUtils.domainOf(url)
        val source = UrlUtils.sourceFromLabel(sourceLabel) ?: UrlUtils.sourceFromUrl(url)
        val classification = Classifier.classify(
            url = url,
            domain = domain,
            title = title,
            description = "",
            source = source,
            rules = db.rules(),
        )
        return NewLink(
            url = url,
            title = title,
            source = source,
            sourceLabel = sourceLabel,
            domain = domain,
            category = classification.category,
            tags = classification.tags,
            timestamp = timestamp.ifBlank { nowStamp() },
        )
    }

    // ------------------------------------------------------------ .txt 가져오기

    /** 사용자가 고른 .txt 파일(SAF URI)을 읽어 링크를 보관함에 넣는다. */
    suspend fun importFile(uri: Uri): ImportResult = withContext(io) {
        val text = readText(uri)
            ?: return@withContext ImportResult(error = "파일을 읽지 못했어요")
        if (text.isBlank()) return@withContext ImportResult(error = "파일이 비어 있어요")
        importText(text)
    }

    /** 여러 파일을 한 번에 가져온다. 각 파일 결과를 합쳐 하나로 돌려준다. */
    suspend fun importFiles(uris: List<Uri>): ImportResult = withContext(io) {
        var urlCount = 0
        var unique = 0
        var added = 0
        var conversation = false
        var backup = false
        var error: String? = null
        for (uri in uris) {
            val text = readText(uri)
            if (text == null) {
                error = error ?: "파일을 읽지 못했어요"
                continue
            }
            if (text.isBlank()) continue
            val result = importText(text)
            urlCount += result.urlCount
            unique += result.uniqueCount
            added += result.added
            conversation = conversation || result.conversationFormat
            backup = backup || result.backupFormat
            if (result.error != null) error = error ?: result.error
        }
        ImportResult(
            urlCount = urlCount,
            uniqueCount = unique,
            added = added,
            duplicates = (urlCount - added).coerceAtLeast(0),
            conversationFormat = conversation,
            backupFormat = backup,
            error = if (urlCount == 0) error else null,
        )
    }

    /**
     * 이미 읽어 들인 텍스트에서 링크를 뽑아 보관함에 넣는다.
     * LinkDeck JSON 백업이면 태그·요약·메모·즐겨찾기·읽음까지 되살린다(중복 URL 스킵).
     */
    suspend fun importText(text: String): ImportResult = withContext(io) {
        val backup = BackupFormat.parse(text)
        if (backup != null) {
            val restored = db.insertRestored(backup)
            return@withContext ImportResult(
                urlCount = restored.found,
                uniqueCount = restored.found,
                added = restored.added,
                duplicates = restored.skipped.coerceAtLeast(0),
                backupFormat = true,
            )
        }
        val parsed = TxtParser.parse(text, System.currentTimeMillis())
        if (parsed.links.isEmpty()) {
            return@withContext ImportResult(
                urlCount = parsed.urlCount,
                uniqueCount = 0,
                added = 0,
                duplicates = 0,
                conversationFormat = parsed.conversationFormat,
                error = if (parsed.urlCount == 0) "텍스트에서 링크를 찾지 못했어요" else null,
            )
        }
        val rules = db.rules()
        val rows = parsed.links.map { item ->
            val classification = Classifier.classify(
                url = item.url,
                domain = item.domain,
                title = item.title,
                description = "",
                source = item.source,
                rules = rules,
            )
            NewLink(
                url = item.url,
                title = item.title,
                source = item.source,
                sourceLabel = item.sourceLabel,
                domain = item.domain,
                category = classification.category,
                tags = classification.tags,
                timestamp = item.timestamp,
            )
        }
        val added = db.insertLinks(rows)
        ImportResult(
            urlCount = parsed.urlCount,
            uniqueCount = parsed.links.size,
            added = added,
            duplicates = (parsed.urlCount - added).coerceAtLeast(0),
            conversationFormat = parsed.conversationFormat,
        )
    }

    // ------------------------------------------------------------ 메타데이터

    /** 링크 하나의 제목/설명을 가져와 DB 에 저장하고, 최종 주소 기준으로 다시 분류한다. */
    suspend fun fetchMetadata(link: Link): FetchResult = withContext(io) {
        val metadata = resolver.resolve(link.openUrl)
        if (metadata == null) {
            db.markFetched(link.id)
            // 제목도 썸네일도 못 받았다. 이번 회차에서 다시 잡지 않도록 시도 표시를 남긴다(1.8.1).
            db.markImageTried(link.id)
            return@withContext FetchResult(null, false)
        }
        // 리다이렉트로 풀린 최종 주소. 로그인·동의·차단 화면에서 끝났으면 그 주소는 버리고
        // 원래 링크 주소를 기준으로 분류한다(1.8.0).
        val touchedUrl = metadata.finalUrl.ifBlank { link.openUrl }
        val walled = UrlCanonical.isWall(touchedUrl, metadata.title)
        val finalUrl = if (walled) UrlUtils.normalize(link.url) else UrlUtils.normalize(touchedUrl)
        val finalDomain = if (walled) link.domain else UrlUtils.domainOf(finalUrl).ifBlank { link.domain }

        // 받아 온 제목·설명·썸네일이 모두 비었더라도, 로그인 벽 대신 실제 목적지 주소를 얻었다면
        // 그 주소는 저장한다(1.8.8 — `naver.me` → 스마트스토어). 주소까지 그대로면 이번 시도는 실패다.
        val urlChanged = metadata.finalUrl.isNotBlank() && !walled &&
            finalUrl.isNotBlank() && finalUrl != UrlUtils.normalize(link.url)
        if (metadata.title.isBlank() && metadata.description.isBlank() &&
            metadata.imageUrl.isBlank() && !urlChanged
        ) {
            db.markFetched(link.id)
            db.markImageTried(link.id)
            return@withContext FetchResult(db.findById(link.id), false)
        }

        // 제목은 웹에서 받은 진짜 제목이 있으면 그것으로. 대화 글·껍데기 제목은 덮어쓴다.
        val replaceTitle = MetadataHeuristics.shouldReplaceTitle(
            existing = link.title,
            fetchedAt = link.fetchedAt,
            metadataTitle = metadata.title,
            finalUrl = finalUrl,
        )
        val title = if (replaceTitle) metadata.title.trim().take(300) else link.title
        // 새 제목을 받지 못했는데 저장된 제목이 로그인 벽·껍데기면 지운다(1.8.8).
        // `NAVER 로그인` 을 그대로 두면 주소만 고쳐진 카드에 가짜 제목이 남는다.
        val clearTitle = !replaceTitle && metadata.title.isBlank() &&
            link.title.isNotBlank() &&
            MetadataHeuristics.isPlaceholderTitle(link.title, link.openUrl)
        val description = link.description.ifBlank { metadata.description.trim().take(500) }

        // 최종 주소가 아직 짧은 링크 껍데기라면 resolvedUrl 로 저장하지 않는다.
        // (벽에서 끝난 리다이렉트도 저장하지 않는다 — 로그인 화면이 링크의 열 주소가 되면 안 된다.)
        val resolvedUrl = if (
            !walled &&
            finalUrl.isNotBlank() &&
            finalUrl != link.url &&
            finalUrl != link.resolvedUrl &&
            !MetadataHeuristics.isRedirectWrapper(touchedUrl)
        ) {
            finalUrl
        } else {
            ""
        }

        val classification = Classifier.classify(
            url = finalUrl.ifBlank { link.openUrl },
            domain = finalDomain,
            title = title.ifBlank { link.title },
            description = description,
            source = link.source,
            rules = db.rules(),
        )
        val survivorId = db.applyMetadata(
            id = link.id,
            title = title,
            overwriteTitle = replaceTitle,
            description = description,
            resolvedUrl = resolvedUrl,
            finalDomain = finalDomain,
            category = classification.category,
            tags = classification.tags,
            imageUrl = metadata.imageUrl,
            finalUrlRaw = touchedUrl,
            finalTitle = metadata.title,
            clearTitle = clearTitle,
        )
        // 짧은 주소가 풀린 목적지가 이미 보관함에 있었으면 두 행이 하나로 합쳐진다.
        // 살아남은 행(합쳐졌으면 그쪽)을 다시 읽어 화면에 돌려준다.
        val survivor = db.findById(survivorId ?: link.id)
        // 이번 시도로도 진짜 제목이나 대표 이미지를 얻지 못했으면 시도 표시를 남긴다(1.8.1).
        // 그래야 앱을 열 때마다 같은 링크를 다시 열지 않고, 사용자가 수동으로 다시 채울 때만 재시도한다.
        if (survivor != null && (!FullReview.hasRealTitle(survivor) || survivor.imageUrl.isBlank())) {
            db.markImageTried(survivor.id)
        }
        FetchResult(survivor, true)
    }

    suspend fun exportJson(): String = withContext(io) {
        val items = db.all()
        val array = JSONArray()
        for (link in items) {
            array.put(JSONObject().apply {
                put("id", link.id)
                put("url", link.url)
                put("title", link.title)
                put("date", link.date)
                put("timestamp", link.timestamp)
                put("source", link.source)
                put("sourceLabel", link.sourceLabel)
                put("category", link.category)
                put("tags", JSONArray(link.tags))
                put("domain", link.domain)
                put("note", link.note)
                put("isFavorite", link.isFavorite)
                put("isRead", link.isRead)
                put("resolvedUrl", link.resolvedUrl)
                put("description", link.description)
            })
        }
        val root = JSONObject().apply {
            put("app", "LinkDeck")
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.KOREA).format(Date()))
            put("count", items.size)
            put("items", array)
        }
        root.toString(2)
    }

    // ------------------------------------------------------------ 파일 읽기

    /**
     * 파일 URI 를 문자열로 읽는다. UTF-8(BOM 포함)을 먼저 시도하고,
     * 깨지면 EUC-KR/CP949 로 다시 읽는다. 너무 큰 파일은 앞부분만 쓴다.
     */
    private fun readText(uri: Uri): String? {
        val bytes = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (total < MAX_FILE_BYTES) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                out.toByteArray()
            }
        }.getOrNull() ?: return null
        if (bytes.isEmpty()) return ""
        return decode(bytes)
    }

    private fun decode(bytes: ByteArray): String {
        val offset = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) 3 else 0
        val body = if (offset > 0) bytes.copyOfRange(offset, bytes.size) else bytes

        runCatching {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(body)).toString()
        }.onSuccess { return it }

        for (name in listOf("x-windows-949", "EUC-KR", "MS949")) {
            val charset = runCatching { Charset.forName(name) }.getOrNull() ?: continue
            runCatching { String(body, charset) }.onSuccess { return it }
        }
        return String(body, Charsets.UTF_8)
    }

    private fun nowStamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(Date())

    companion object {
        /** .txt 한 파일에서 읽을 최대 크기(8MB). 이보다 크면 앞부분만 가져온다. */
        private const val MAX_FILE_BYTES = 8 * 1024 * 1024

        /** 앱을 열 때 자동 동기화를 다시 하지 않는 최소 간격(10분). */
        private const val OPEN_THROTTLE_MS = 10 * 60 * 1000L
    }
}
