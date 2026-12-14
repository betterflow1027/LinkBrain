package com.linkdeck.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import java.util.UUID

/**
 * 링크 보관함 저장소.
 * Room/KSP 를 쓰지 않고 안드로이드 표준 SQLiteOpenHelper 로만 구성해 빌드 충돌 가능성을 없앴다.
 */
class LinkDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext, DB_NAME, null, DB_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id TEXT PRIMARY KEY NOT NULL,
                url TEXT NOT NULL UNIQUE,
                date TEXT NOT NULL DEFAULT '',
                timestamp TEXT NOT NULL DEFAULT '',
                title TEXT NOT NULL DEFAULT '',
                source TEXT NOT NULL DEFAULT '기타',
                category TEXT NOT NULL DEFAULT '기타',
                domain TEXT NOT NULL DEFAULT '',
                source_label TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                note TEXT NOT NULL DEFAULT '',
                is_favorite INTEGER NOT NULL DEFAULT 0,
                rating INTEGER NOT NULL DEFAULT 0,
                flag TEXT NOT NULL DEFAULT 'none',
                is_read INTEGER NOT NULL DEFAULT 0,
                resolved_url TEXT NOT NULL DEFAULT '',
                description TEXT NOT NULL DEFAULT '',
                image_url TEXT NOT NULL DEFAULT '',
                image_tried_at INTEGER NOT NULL DEFAULT 0,
                fetched_at INTEGER NOT NULL DEFAULT 0,
                ai_summary TEXT NOT NULL DEFAULT '',
                ai_at INTEGER NOT NULL DEFAULT 0,
                summary_kind TEXT NOT NULL DEFAULT '',
                playlist_id TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_links_timestamp ON $TABLE(timestamp DESC)")
        db.execSQL("CREATE INDEX idx_links_read ON $TABLE(is_read)")
        db.execSQL("CREATE INDEX idx_links_favorite ON $TABLE(is_favorite)")
        db.execSQL("CREATE INDEX idx_links_rating ON $TABLE(rating)")
        db.execSQL("CREATE INDEX idx_links_source ON $TABLE(source)")
        db.execSQL("CREATE INDEX idx_links_domain ON $TABLE(domain)")
        db.execSQL("CREATE INDEX idx_links_category ON $TABLE(category)")
        db.execSQL("CREATE INDEX idx_links_playlist ON $TABLE(playlist_id)")
        db.execSQL(
            """
            CREATE TABLE $RULE_TABLE (
                id TEXT PRIMARY KEY NOT NULL,
                keyword TEXT NOT NULL,
                category TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1(1.0.0) 은 첫 실행 시 앱에 들어 있던 시드 데이터로 보관함을 채웠다.
        // v2 부터는 빈 보관함으로 시작하므로, 예전 데이터는 비우고 새 스키마로 다시 만든다.
        if (oldVersion < 2) {
            db.execSQL("DROP TABLE IF EXISTS $TABLE")
            db.execSQL("DROP TABLE IF EXISTS $RULE_TABLE")
            onCreate(db)
            return
        }
        // v3(1.2.0): AI 분류 요약·분류 시각을 링크에 함께 저장한다.
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN ai_summary TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN ai_at INTEGER NOT NULL DEFAULT 0")
        }
        // v4(1.3.0): 요약 종류(AI 분류 / 유튜브 핵심 요약)를 구분해 카드·상세에서 다르게 보여준다.
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN summary_kind TEXT NOT NULL DEFAULT ''")
        }
        // v5(1.4.0): 예전에 채팅 본문·껍데기 사이트 이름이 제목으로 들어간 링크는
        // fetched_at 을 되돌려 다음에 앱을 열 때 웹에서 진짜 제목을 다시 받게 한다.
        if (oldVersion < 5) {
            db.execSQL(
                """
                UPDATE $TABLE SET fetched_at = 0
                WHERE fetched_at <> 0 AND (
                    title LIKE '%http%'
                    OR title LIKE '%카카오톡%' OR title LIKE '%KakaoTalk%'
                    OR LOWER(TRIM(title)) IN (
                        'youtube','x','twitter','instagram','threads',
                        '네이버 블로그','naver blog','로그인','login','sign in'
                    )
                    OR LENGTH(title) > 120
                )
                """.trimIndent()
            )
        }
        // v6(1.4.1): 이미 저장된 링크의 주소도 지금의 규칙으로 정리하고,
        // 같은 글이 된 중복 링크는 즐겨찾기·읽음·메모·요약·태그를 남긴 채 하나로 합친다.
        if (oldVersion < 6) {
            migrateUrls(db)
        }
        // v7(1.5.0): 목록·격자에 대표 이미지(og:image)를 보여주기 위해 image_url 을 더한다.
        // 이미 컬럼이 있으면 아무것도 하지 않는다(SchemaUpgrade 가 판단).
        if (oldVersion < 7) {
            for (sql in SchemaUpgrade.imageColumnStatements(columnNames(db, TABLE))) {
                db.execSQL(sql)
            }
        }
        // v8(1.7.0): 즐겨찾기 대신 별점(0~5)과 4색 깃발을 쓴다.
        // 예전 즐겨찾기는 별점 5점으로 옮기고, 이미 있는 컬럼은 건너뛴다.
        if (oldVersion < 8) {
            for (sql in SchemaUpgrade.ratingFlagStatements(columnNames(db, TABLE))) {
                db.execSQL(sql)
            }
        }
        // v9(1.8.0): 유튜브 탭에서 재생목록별로 모아 보기 위한 playlist_id.
        // 이미 있는 컬럼이면 ALTER 를 건너뛴다(SchemaUpgrade 가 판단).
        if (oldVersion < 9) {
            for (sql in SchemaUpgrade.playlistStatements(columnNames(db, TABLE))) {
                db.execSQL(sql)
            }
            // 예전에 짧은 주소로 저장된 링크는 다시 수집해 진짜 주소로 바꾼다.
            for (sql in SchemaUpgrade.canonicalUrlStatements(TABLE)) {
                db.execSQL(sql)
            }
        }
        // v10(1.8.2): Threads 링크를 다시 수집하게 한다.
        // 1.8.1 까지는 threads.com 이 돌려준 `Threads` 껍데기 제목·빈 썸네일이 그대로 남았다.
        // 실패 표시까지 되돌려 두면, 업데이트 후 앱을 열 때 자동 검토가 본문·썸네일을 채운다.
        if (oldVersion < 10) {
            for (sql in SchemaUpgrade.threadsStatements(TABLE)) {
                db.execSQL(sql)
            }
        }
        // v11(1.8.4): Threads `/share/...` 공유 주소로 남은 링크를 다시 수집하게 한다.
        // 1.8.3 까지는 글쓴이·글 번호가 없는 공유 주소를 Threads 글로 알아보지 못해
        // 제목·썸네일이 빈 카드로 남았다. 공유 주소의 행을 도로 잡아 글 주소로 풀어 낸다.
        if (oldVersion < 11) {
            for (sql in SchemaUpgrade.threadsShareStatements(TABLE)) {
                db.execSQL(sql)
            }
        }
        // v12(1.8.7): 인스타그램 링크를 다시 수집하게 한다.
        // 1.8.6 까지는 일반 브라우저 UA 로만 읽어 `Instagram` 껍데기 제목·빈 썸네일이 남았다.
        // 이제 크롤러 UA 로 본문·글쓴이·og:image 를 받고 /share/ 주소는 게시물 주소로 바뀐다.
        if (oldVersion < 12) {
            for (sql in SchemaUpgrade.instagramStatements(TABLE)) {
                db.execSQL(sql)
            }
        }
        // v13(1.8.8): 로그인 벽·차단/오류 화면의 제목(`NAVER 로그인` 등)이 남은 링크를 다시 수집하게 한다.
        // 이제는 벽이 쿼리에 담아 보낸 실제 목적지 주소를 꺼내 브라우저로 열고, 제목을 못 받으면
        // 제목을 비운 채 목적지 주소만 남긴다.
        if (oldVersion < 13) {
            for (sql in SchemaUpgrade.wallTitleStatements(TABLE)) {
                db.execSQL(sql)
            }
        }
    }

    /** `PRAGMA table_info` 로 지금 테이블의 컬럼 이름만 읽는다. */
    private fun columnNames(db: SQLiteDatabase, table: String): List<String> =
        db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            val index = c.getColumnIndex("name")
            if (index < 0) return emptyList()
            buildList { while (c.moveToNext()) add(c.getString(index) ?: "") }
        }

    // ---------------------------------------------------------------- 주소 정리 (DB v6)

    /**
     * 저장된 링크 전체를 [UrlMigration] 으로 계산해 한 트랜잭션에서 반영한다.
     *
     * `url` 에 UNIQUE 제약이 있어서, 정리한 주소를 바로 덮어쓰면 아직 지우지 않은 중복 행과
     * 부딪힐 수 있다. 그래서 (1) 합쳐질 행을 먼저 지우고 (2) 주소가 바뀌는 행은 임시 주소로
     * 비켜 둔 뒤 (3) 최종 값을 쓴다. 중간에 실패하면 트랜잭션을 되돌리고 앱은 그대로 뜨게 한다
     * (정리가 안 된 채로 열릴 뿐, 보관함이 깨지지는 않는다).
     */
    private fun migrateUrls(db: SQLiteDatabase) {
        var started = false
        try {
            val plan = UrlMigration.plan(readRowsForMigration(db))
            if (plan.isEmpty) return
            db.beginTransaction()
            started = true

            for (change in plan.changes) {
                for (id in change.deleteIds) db.delete(TABLE, "id = ?", arrayOf(id))
            }
            for (change in plan.changes) {
                if (change.url == change.fromUrl) continue
                val cv = ContentValues().apply { put("url", "linkdeck-migrating:${change.id}") }
                db.update(TABLE, cv, "id = ?", arrayOf(change.id))
            }
            for (change in plan.changes) {
                val cv = ContentValues().apply {
                    put("url", change.url)
                    put("resolved_url", change.resolvedUrl)
                    put("domain", change.domain)
                    put("category", change.category)
                    put("title", change.title)
                    put("description", change.description)
                    put("note", change.note)
                    put("tags", change.tags.joinToString(","))
                    put("is_favorite", if (change.isFavorite) 1 else 0)
                    put("is_read", if (change.isRead) 1 else 0)
                    put("ai_summary", change.aiSummary)
                    put("ai_at", change.aiAt)
                    put("summary_kind", change.summaryKind)
                    put("fetched_at", change.fetchedAt)
                    put("timestamp", change.timestamp)
                    put("date", change.date)
                }
                db.update(TABLE, cv, "id = ?", arrayOf(change.id))
            }
            db.setTransactionSuccessful()
            Log.i(
                TAG,
                "주소 정리: 행 ${plan.changes.size}개 갱신, 중복 ${plan.deletedRows}개 병합(${plan.mergedGroups}묶음)",
            )
        } catch (t: Throwable) {
            Log.w(TAG, "주소 정리를 마치지 못했습니다. 보관함은 그대로 둡니다.", t)
        } finally {
            if (started) runCatching { db.endTransaction() }
        }
    }

    private fun readRowsForMigration(db: SQLiteDatabase): List<UrlMigration.Row> =
        db.rawQuery("SELECT * FROM $TABLE", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    fun str(name: String) = c.getString(c.getColumnIndexOrThrow(name)) ?: ""
                    fun flag(name: String) = c.getInt(c.getColumnIndexOrThrow(name)) != 0
                    add(
                        UrlMigration.Row(
                            id = str("id"),
                            url = str("url"),
                            date = str("date"),
                            timestamp = str("timestamp"),
                            title = str("title"),
                            category = str("category"),
                            domain = str("domain"),
                            tags = str("tags").split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            note = str("note"),
                            isFavorite = flag("is_favorite"),
                            isRead = flag("is_read"),
                            resolvedUrl = str("resolved_url"),
                            description = str("description"),
                            fetchedAt = c.getLong(c.getColumnIndexOrThrow("fetched_at")),
                            aiSummary = str("ai_summary"),
                            aiAt = c.getLong(c.getColumnIndexOrThrow("ai_at")),
                            summaryKind = str("summary_kind"),
                            createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        )
                    )
                }
            }
        }

    // ---------------------------------------------------------------- 조회

    fun count(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE", null).use { c ->
        if (c.moveToFirst()) c.getInt(0) else 0
    }

    fun counts(): LinkCounts = readableDatabase.rawQuery(
        "SELECT COUNT(*), COALESCE(SUM(CASE WHEN is_read = 0 THEN 1 ELSE 0 END), 0), " +
            "COALESCE(SUM(CASE WHEN rating > 0 THEN 1 ELSE 0 END), 0), " +
            "COALESCE(SUM(CASE WHEN flag <> 'none' THEN 1 ELSE 0 END), 0), " +
            "COALESCE(SUM(CASE WHEN TRIM(ai_summary) <> '' THEN 1 ELSE 0 END), 0) FROM $TABLE", null
    ).use { c ->
        if (c.moveToFirst()) {
            LinkCounts(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4))
        } else {
            LinkCounts()
        }
    }

    fun sourceCounts(): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        readableDatabase.rawQuery(
            "SELECT source, COUNT(*) FROM $TABLE GROUP BY source ORDER BY COUNT(*) DESC", null
        ).use { c ->
            while (c.moveToNext()) result[c.getString(0) ?: "기타"] = c.getInt(1)
        }
        return result
    }

    /** 도메인별 링크 수 (많은 순). */
    fun domainCounts(): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        readableDatabase.rawQuery(
            "SELECT domain, COUNT(*) FROM $TABLE WHERE domain <> '' GROUP BY domain ORDER BY COUNT(*) DESC, domain ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) result[c.getString(0) ?: ""] = c.getInt(1)
        }
        return result
    }

    fun categoryCounts(): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        readableDatabase.rawQuery(
            "SELECT category, COUNT(*) FROM $TABLE GROUP BY category ORDER BY COUNT(*) DESC", null
        ).use { c ->
            while (c.moveToNext()) result[c.getString(0) ?: "기타"] = c.getInt(1)
        }
        return result
    }

    fun query(query: LinkQuery): List<Link> {
        val where = StringBuilder()
        val args = ArrayList<String>()

        fun and(clause: String) {
            if (where.isNotEmpty()) where.append(" AND ")
            where.append(clause)
        }

        when (val filter = query.filter) {
            is LinkFilter.All -> Unit
            is LinkFilter.Stars -> and("rating > 0")
            is LinkFilter.Flagged -> and("flag <> 'none'")
            is LinkFilter.Unread -> and("is_read = 0")
            is LinkFilter.AiSummary -> and("TRIM(ai_summary) <> ''")
            is LinkFilter.YouTube -> and(PlaylistLibrary.youtubeClause())
            is LinkFilter.BySource -> {
                and("(source = ? OR source_label LIKE ?)")
                args.add(filter.source)
                args.add("%${SearchQuery.likeEscape(filter.source)}%")
            }
            is LinkFilter.ByCategory -> {
                and("category = ?")
                args.add(filter.category)
            }
        }

        if (query.includeDomains.isNotEmpty()) {
            and("domain IN (${query.includeDomains.joinToString(",") { "?" }})")
            args.addAll(query.includeDomains)
        }
        if (query.excludeDomains.isNotEmpty()) {
            and("domain NOT IN (${query.excludeDomains.joinToString(",") { "?" }})")
            args.addAll(query.excludeDomains)
        }
        if (query.includeCategories.isNotEmpty()) {
            and("category IN (${query.includeCategories.joinToString(",") { "?" }})")
            args.addAll(query.includeCategories)
        }
        if (query.excludeCategories.isNotEmpty()) {
            and("category NOT IN (${query.excludeCategories.joinToString(",") { "?" }})")
            args.addAll(query.excludeCategories)
        }
        query.minRating?.let { min ->
            and(if (query.minRatingExcluded) "rating < ?" else "rating >= ?")
            args.add(LinkMarks.normalizeRating(min).toString())
        }
        if (query.includeFlags.isNotEmpty()) {
            and("flag IN (${query.includeFlags.joinToString(",") { "?" }})")
            args.addAll(query.includeFlags.map { it.key })
        }
        if (query.excludeFlags.isNotEmpty()) {
            and("flag NOT IN (${query.excludeFlags.joinToString(",") { "?" }})")
            args.addAll(query.excludeFlags.map { it.key })
        }
        // 유튜브 탭에서 고른 재생목록만(고르지 않았으면 조건 없음).
        PlaylistLibrary.filterClause(query.playlistId)?.let { (clause, values) ->
            and(clause)
            args.addAll(values)
        }

        SearchQuery.parse(query.search).toSql()?.let { sql ->
            and("(${sql.where})")
            args.addAll(sql.args)
        }

        val sql = buildString {
            append("SELECT * FROM $TABLE")
            if (where.isNotEmpty()) append(" WHERE ").append(where)
            append(" ORDER BY ").append(LinkMarks.sortClause(query.sort))
        }
        return readableDatabase.rawQuery(sql, args.toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(c.toLink()) }
        }
    }

    fun findByUrl(url: String): Link? = readableDatabase.rawQuery(
        "SELECT * FROM $TABLE WHERE url = ? LIMIT 1", arrayOf(url)
    ).use { c -> if (c.moveToFirst()) c.toLink() else null }

    fun findById(id: String): Link? = readableDatabase.rawQuery(
        "SELECT * FROM $TABLE WHERE id = ? LIMIT 1", arrayOf(id)
    ).use { c -> if (c.moveToFirst()) c.toLink() else null }

    /**
     * 전체 검토에서 확인할 링크 (제목 없는 것 먼저, 최신순).
     * 후보를 한 번에 모두 골라 두므로, 실패하는 링크가 있어도 같은 링크를 반복해서 잡지 않는다(1.8.1).
     * @param includeFailed true 면 예전에 실패 표시(`fetched_at`·`image_tried_at`)가 남은 링크도 다시 잡는다.
     */
    fun pendingForReview(includeFailed: Boolean = false): List<Link> {
        val where = FullReview.whereSql(includeFailed)
        val rows = readableDatabase.rawQuery(
            "SELECT * FROM $TABLE WHERE $where",
            null,
        ).use { c -> buildList { while (c.moveToNext()) add(c.toLink()) } }
        return FullReview.selectForReview(rows, includeFailed)
    }

    /** [pendingForReview] 의 id 만(가벼운 목록). */
    fun pendingIds(includeFailed: Boolean = false): List<String> =
        pendingForReview(includeFailed).map { it.id }

    /** id 목록의 행을 읽는다. 그 사이 합쳐져 사라진 id 는 결과에서 빠진다. */
    fun linksByIds(ids: List<String>): List<Link> {
        if (ids.isEmpty()) return emptyList()
        val out = ArrayList<Link>(ids.size)
        for (chunk in ids.chunked(ID_CHUNK)) {
            val marks = chunk.joinToString(",") { "?" }
            readableDatabase.rawQuery(
                "SELECT * FROM $TABLE WHERE id IN ($marks)",
                chunk.toTypedArray(),
            ).use { c -> while (c.moveToNext()) out += c.toLink() }
        }
        return out
    }

    /** 아직 다 채우지 못한 링크 수(제목·썸네일·짧은 주소). 검토를 마친 뒤 남은 수를 안내하는 데 쓴다. */
    fun countIncomplete(): Int = pendingForReview(includeFailed = true).count { FullReview.isIncomplete(it) }

    /**
     * 주소만으로 썸네일 주소가 정해지는 링크(유튜브) 중 아직 이미지가 없는 것.
     * 페이지를 열지 않고 `img.youtube.com/vi/{id}/hqdefault.jpg` 로 바로 채울 수 있다.
     */
    fun pendingOfflineThumbnails(): List<Link> = readableDatabase.rawQuery(
        "SELECT * FROM $TABLE WHERE TRIM(image_url) = '' AND (" +
            "url LIKE '%youtube.com%' OR url LIKE '%youtu.be%' " +
            "OR resolved_url LIKE '%youtube.com%' OR resolved_url LIKE '%youtu.be%') " +
            "ORDER BY timestamp DESC, id DESC",
        null,
    ).use { c -> buildList { while (c.moveToNext()) add(c.toLink()) } }

    /**
     * 제목이 비었거나 대표 이미지가 없거나 짧은 주소로 남은 링크의 실패 표시를 되돌린다.
     * `fetched_at`/`image_tried_at` 에 남은 실패 기록이 수동 재시도를 막지 않게 한다.
     *
     * 1.8.1 부터는 한 번에 UPDATE 하지 않고, [FullReview.isIncomplete] 로 정확히 고른 행만 되돌린다
     * (껍데기 제목·짧은 주소 판정은 SQL 로 표현할 수 없어서다).
     * @return 되돌린 행 수
     */
    fun resetUncollected(): Int {
        val targets = pendingForReview(includeFailed = true).filter { FullReview.isIncomplete(it) }
        if (targets.isEmpty()) return 0
        val values = ContentValues().apply {
            put("fetched_at", 0)
            put("image_tried_at", 0)
        }
        val db = writableDatabase
        var changed = 0
        db.beginTransaction()
        try {
            for (chunk in targets.chunked(ID_CHUNK)) {
                val marks = chunk.joinToString(",") { "?" }
                changed += db.update(TABLE, values, "id IN ($marks)", chunk.map { it.id }.toTypedArray())
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return changed
    }

    fun all(): List<Link> = readableDatabase.rawQuery(
        "SELECT * FROM $TABLE ORDER BY timestamp DESC, id DESC", null
    ).use { c -> buildList { while (c.moveToNext()) add(c.toLink()) } }

    /** AI 분류 대상 목록(최신순). */
    fun aiCandidates(scope: AiScope): List<Link> {
        val sql = when (scope) {
            AiScope.UNCLASSIFIED ->
                "SELECT * FROM $TABLE WHERE category = '기타' AND TRIM(title) <> '' ORDER BY timestamp DESC, id DESC"
            AiScope.ALL ->
                "SELECT * FROM $TABLE ORDER BY timestamp DESC, id DESC"
        }
        return readableDatabase.rawQuery(sql, null).use { c ->
            buildList { while (c.moveToNext()) add(c.toLink()) }
        }
    }

    // ---------------------------------------------------------------- 쓰기

    /**
     * 새 링크 묶음을 넣는다. 이미 같은 주소가 있으면 건너뛴다.
     * 기존 항목의 제목이 비어 있고 가져온 쪽에 제목이 있으면 제목만 채워 준다.
     * @return 새로 들어간 건수
     */
    fun insertLinks(rows: List<NewLink>): Int {
        if (rows.isEmpty()) return 0
        val db = writableDatabase
        var inserted = 0
        db.beginTransaction()
        try {
            for (item in rows) {
                val now = System.currentTimeMillis()
                val cv = ContentValues().apply {
                    put("id", "ld-" + UUID.randomUUID().toString().replace("-", "").take(12))
                    put("url", item.url)
                    put("date", item.timestamp.take(10))
                    put("timestamp", item.timestamp)
                    put("title", item.title)
                    put("source", item.source)
                    put("category", item.category)
                    put("domain", item.domain)
                    put("source_label", item.sourceLabel)
                    put("tags", item.tags.joinToString(","))
                    put("image_url", item.imageUrl.trim().take(1000))
                    put("playlist_id", item.playlistId.trim())
                    put("is_read", 0)
                    put("is_favorite", 0)
                    put("rating", 0)
                    put("flag", LinkFlag.NONE.key)
                    put("created_at", now)
                }
                val row = db.insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                if (row != -1L) {
                    inserted++
                } else {
                    // 이미 저장된 유튜브 영상을 재생목록 싱크로 다시 만나면, 비어 있는 playlist_id 만 채운다.
                    if (item.playlistId.isNotBlank()) {
                        db.execSQL(
                            "UPDATE $TABLE SET playlist_id = ? WHERE url = ? AND TRIM(playlist_id) = ''",
                            arrayOf(item.playlistId, item.url),
                        )
                    }
                    if (item.title.isNotBlank()) {
                        db.execSQL(
                            "UPDATE $TABLE SET title = ?, category = ?, tags = ? WHERE url = ? AND title = ''",
                            arrayOf(item.title, item.category, item.tags.joinToString(","), item.url),
                        )
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    /** 링크 하나를 새로 넣는다 (공유하기). 이미 있으면 null. */
    fun insertLink(item: NewLink): Link? {
        if (findByUrl(item.url) != null) return null
        val now = System.currentTimeMillis()
        val id = "ld-" + UUID.randomUUID().toString().replace("-", "").take(12)
        val cv = ContentValues().apply {
            put("id", id)
            put("url", item.url)
            put("date", item.timestamp.take(10))
            put("timestamp", item.timestamp)
            put("title", item.title)
            put("source", item.source)
            put("category", item.category)
            put("domain", item.domain)
            put("source_label", item.sourceLabel)
            put("tags", item.tags.joinToString(","))
            put("image_url", item.imageUrl.trim().take(1000))
            put("playlist_id", item.playlistId.trim())
            put("is_read", 0)
            put("is_favorite", 0)
            put("rating", 0)
            put("flag", LinkFlag.NONE.key)
            put("created_at", now)
        }
        val row = writableDatabase.insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        return if (row == -1L) null else findById(id)
    }

    /**
     * 메타데이터 수집 결과를 반영한다. 단축 링크가 최종 주소로 풀리면 도메인도 최종 도메인으로 바꾸고,
     * 그 기준으로 다시 분류한 카테고리/태그를 함께 저장한다.
     *
     * 1.8.0 부터는 짧은 주소(share.google·t.co·bit.ly…)가 진짜 목적지로 풀리면 `url` 자체를 그 목적지로
     * 바꾼다([UrlCanonical]). 바꾼 주소가 이미 보관함에 있으면 두 행을 하나로 합치고 이 행을 지운다.
     * 로그인·동의·차단 화면에서 끝난 리다이렉트는 원래 주소를 그대로 둔다.
     *
     * [overwriteTitle] 은 대화 글·껍데기 제목을 웹에서 받은 진짜 제목으로 바꿀 때만 true 다.
     * 이미 웹에서 받아 둔 제목은 그대로 둔다.
     *
     * @return 갱신된(또는 합쳐져 살아남은) 링크 id. 링크가 없으면 null.
     */
    fun applyMetadata(
        id: String,
        title: String,
        overwriteTitle: Boolean,
        description: String,
        resolvedUrl: String,
        finalDomain: String,
        category: String,
        tags: List<String>,
        imageUrl: String = "",
        /** 리다이렉트가 끝난 원래의 최종 주소(정리 전). `url` 교체 판단에 쓴다. */
        finalUrlRaw: String = "",
        /** 최종 페이지의 제목. 로그인·차단 벽 판단에 쓴다. */
        finalTitle: String = "",
        /**
         * 저장된 제목이 거짓(로그인 벽·껍데기)인데 새 제목을 받지 못했을 때 제목을 비운다(1.8.8).
         * `NAVER 로그인` 같은 가짜 제목을 남기지 않고, 다음 수집에서 진짜 제목을 채우게 한다.
         */
        clearTitle: Boolean = false,
    ): String? {
        var current = findById(id) ?: return null

        // 리다이렉트가 진짜 목적지로 풀렸으면 url 자체를 바꾼다(같은 주소가 있으면 합친다).
        val canonical = if (finalUrlRaw.isNotBlank()) {
            UrlCanonical.replacement(current.url, finalUrlRaw, finalTitle)
        } else {
            null
        }
        if (canonical != null) {
            val survivorId = adoptCanonicalUrl(current, canonical)
            current = findById(survivorId) ?: return null
        }

        // 벽(로그인·차단)에서 끝난 리다이렉트의 도메인을 링크 도메인으로 덮어쓰지 않는다.
        val wall = finalUrlRaw.isNotBlank() && UrlCanonical.isWall(finalUrlRaw, finalTitle)
        val effectiveDomain = when {
            canonical != null -> UrlUtils.domainOf(canonical)
            wall -> current.domain
            else -> finalDomain
        }

        val updates = ContentValues()
        val cleanTitle = title.trim().take(300)
        if (cleanTitle.isNotBlank() && cleanTitle != current.title &&
            (overwriteTitle || current.title.isBlank())
        ) {
            updates.put("title", cleanTitle)
        } else if (clearTitle && current.title.isNotBlank()) {
            updates.put("title", "")
        }
        val cleanDescription = description.trim().take(500)
        if (current.description.isBlank() && cleanDescription.isNotBlank()) {
            updates.put("description", cleanDescription)
        }
        if (resolvedUrl.isNotBlank() && resolvedUrl != current.url && resolvedUrl != current.resolvedUrl) {
            updates.put("resolved_url", resolvedUrl)
        }
        // 대표 이미지는 새로 받았을 때만 바꾼다. 이번에 못 받았다고 이미 있던 썸네일을 지우지 않는다.
        val cleanImage = imageUrl.trim().take(1000)
        if (cleanImage.isNotBlank() && cleanImage != current.imageUrl) {
            updates.put("image_url", cleanImage)
        }
        if (effectiveDomain.isNotBlank() && effectiveDomain != current.domain) {
            updates.put("domain", effectiveDomain)
        }
        if (category.isNotBlank() && category != current.category) {
            updates.put("category", category)
        }
        if (tags.isNotEmpty() && tags != current.tags) {
            updates.put("tags", tags.joinToString(","))
        }
        updates.put("fetched_at", System.currentTimeMillis())
        if (updates.size() > 0) {
            writableDatabase.update(TABLE, updates, "id = ?", arrayOf(current.id))
        }
        return current.id
    }

    /**
     * `url` 을 풀린 목적지로 바꾼다. 같은 주소가 이미 있으면 [UrlCanonical.merge] 로 합치고 이 행을 지운다.
     * `url` 에 UNIQUE 제약이 있어, 합칠 행이 있으면 지우기 전에 덮어쓰지 않는다(먼저 합칠 행 값을 이미 가진
     * 행을 갱신하고, 그다음 이 행을 지운다).
     *
     * @return 살아남은 행의 id
     */
    private fun adoptCanonicalUrl(current: Link, target: String): String {
        val existing = findByUrl(target)
        if (existing == null) {
            val cv = ContentValues().apply {
                put("url", target)
                put("domain", UrlUtils.domainOf(target))
                put("source", UrlUtils.sourceFromUrl(target))
                put("resolved_url", "")
            }
            writableDatabase.update(TABLE, cv, "id = ?", arrayOf(current.id))
            Log.i(TAG, "짧은 주소 교체: ${current.url} → $target")
            return current.id
        }
        if (existing.id == current.id) return current.id

        val merged = UrlCanonical.merge(existing = existing, incoming = current)
        val cv = ContentValues().apply {
            put("url", merged.url)
            put("title", merged.title)
            put("description", merged.description)
            put("image_url", merged.imageUrl)
            put("source", merged.source)
            put("source_label", merged.sourceLabel)
            put("domain", merged.domain)
            put("category", merged.category)
            put("tags", merged.tags.joinToString(","))
            put("note", merged.note)
            put("rating", merged.rating)
            put("is_favorite", if (merged.rating > 0) 1 else 0)
            put("flag", merged.flag.key)
            put("is_read", if (merged.isRead) 1 else 0)
            put("ai_summary", merged.aiSummary)
            put("ai_at", merged.aiAt)
            put("summary_kind", merged.summaryKind)
            put("playlist_id", merged.playlistId)
            put("resolved_url", "")
            put("timestamp", merged.timestamp)
            put("date", merged.date)
            put("fetched_at", maxOf(existing.fetchedAt, current.fetchedAt))
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.update(TABLE, cv, "id = ?", arrayOf(existing.id))
            db.delete(TABLE, "id = ?", arrayOf(current.id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        Log.i(TAG, "짧은 주소 병합: ${current.url} → $target (${current.id} → ${existing.id})")
        return existing.id
    }

    fun updateClassification(id: String, category: String, tags: List<String>) {
        val cv = ContentValues().apply {
            put("category", category)
            put("tags", tags.joinToString(","))
        }
        writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id))
    }

    fun updateClassifications(items: List<Triple<String, String, List<String>>>): Int {
        if (items.isEmpty()) return 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((id, category, tags) in items) {
                val cv = ContentValues().apply {
                    put("category", category)
                    put("tags", tags.joinToString(","))
                }
                db.update(TABLE, cv, "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return items.size
    }

    /**
     * AI 분류 결과(카테고리·태그·한 줄 요약)를 한 번에 반영한다.
     * 링크 하나가 실패해도 나머지는 그대로 저장되도록 트랜잭션으로 묶는다.
     */
    fun applyAiResults(items: List<AiUpdate>, now: Long = System.currentTimeMillis()): Int {
        if (items.isEmpty()) return 0
        val db = writableDatabase
        var changed = 0
        db.beginTransaction()
        try {
            for (item in items) {
                val cv = ContentValues().apply {
                    put("category", item.category)
                    put("tags", item.tags.joinToString(","))
                    put("ai_summary", item.summary.take(200))
                    put("ai_at", now)
                    put("summary_kind", "ai")
                }
                changed += db.update(TABLE, cv, "id = ?", arrayOf(item.id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return changed
    }

    /**
     * 유튜브 핵심 요약(핵심 5줄 + 주요 포인트)을 저장한다. 여러 줄을 그대로 보관한다.
     */
    fun setYoutubeSummary(id: String, summary: String, now: Long = System.currentTimeMillis()) {
        val cv = ContentValues().apply {
            put("ai_summary", summary.take(2_000))
            put("ai_at", now)
            put("summary_kind", "youtube")
        }
        writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id))
    }

    /**
     * JSON 백업 복원. 같은 URL 은 건너뛰고, 나머지는 태그·요약·메모·즐겨찾기·읽음 상태까지 그대로 넣는다.
     */
    fun insertRestored(items: List<BackupLink>): RestoreResult {
        if (items.isEmpty()) return RestoreResult()
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            for (item in items) {
                val now = System.currentTimeMillis()
                // 예전에 내보낸 백업에는 공유·추적 파라미터가 붙은 주소가 들어 있다.
                // 새로 저장하는 링크와 같은 규칙으로 정리해 두어야 중복도 생기지 않는다.
                val url = UrlUtils.normalize(item.url.trim())
                if (url.isEmpty()) continue
                val domain = UrlUtils.domainOf(url).ifBlank { item.domain }
                val timestamp = item.timestamp.ifBlank { item.date + " 00:00" }
                val cv = ContentValues().apply {
                    put("id", "ld-" + UUID.randomUUID().toString().replace("-", "").take(12))
                    put("url", url)
                    put("date", (if (item.date.isNotBlank()) item.date else timestamp).take(10))
                    put("timestamp", timestamp)
                    put("title", item.title.take(300))
                    put("source", item.source.ifBlank { UrlUtils.sourceFromUrl(url) })
                    put("category", item.category.ifBlank { "기타" })
                    put("domain", domain)
                    put("source_label", item.sourceLabel)
                    put("tags", item.tags.joinToString(","))
                    put("note", item.note.take(1000))
                    val rating = LinkMarks.ratingForFavorite(item.isFavorite, item.rating)
                    put("rating", rating)
                    put("is_favorite", if (rating > 0) 1 else 0)
                    put("flag", item.flag.key)
                    put("is_read", if (item.isRead) 1 else 0)
                    put("resolved_url", if (item.resolvedUrl.isBlank()) "" else UrlUtils.normalize(item.resolvedUrl))
                    put("description", item.description.take(500))
                    put("image_url", item.imageUrl.trim().take(1000))
                    put("playlist_id", item.playlistId.trim())
                    put("ai_summary", item.aiSummary.take(2_000))
                    put("ai_at", if (item.aiSummary.isNotBlank()) now else 0L)
                    put("summary_kind", if (item.aiSummary.isBlank()) "" else item.summaryKind)
                    put(
                        "fetched_at",
                        if (item.title.isNotBlank() || item.description.isNotBlank()) now else 0L,
                    )
                    put("created_at", now)
                }
                val row = db.insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                if (row != -1L) added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return RestoreResult(added = added, skipped = items.size - added, found = items.size)
    }

    /** AI 로 아직 분류하지 않은 링크 수(진행률·안내용). */
    fun unclassifiedCount(): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM $TABLE WHERE category = '기타' AND TRIM(title) <> ''", null
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun markFetched(id: String) {
        writableDatabase.execSQL(
            "UPDATE $TABLE SET fetched_at = ? WHERE id = ? AND fetched_at = 0",
            arrayOf(System.currentTimeMillis(), id)
        )
    }

    /** 별점을 저장한다. `is_favorite` 도 함께 맞춰 1.6.0 이하의 즐겨찾기 조회와 어긋나지 않게 한다. */
    fun setRating(id: String, rating: Int) {
        val value = LinkMarks.normalizeRating(rating)
        val cv = ContentValues().apply {
            put("rating", value)
            put("is_favorite", if (value > 0) 1 else 0)
        }
        writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id))
    }

    /** 4색 깃발을 저장한다. 모르는 값은 '없음'으로. */
    fun setFlag(id: String, flag: LinkFlag) {
        val cv = ContentValues().apply { put("flag", flag.key) }
        writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id))
    }

    /** 예전 호출 호환: 즐겨찾기 = 별점 5점 / 없음 = 0점. */
    fun setFavorite(id: String, favorite: Boolean) {
        setRating(id, if (favorite) LinkMarks.MAX_RATING else 0)
    }

    fun setRead(id: String, read: Boolean) {
        val cv = ContentValues().apply { put("is_read", if (read) 1 else 0) }
        writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id))
    }

    /** 대표 이미지 주소만 갱신한다(이미지 채우기 작업). */
    fun setImage(id: String, imageUrl: String, now: Long = System.currentTimeMillis()) {
        val clean = imageUrl.trim().take(1000)
        if (clean.isEmpty()) return
        val cv = ContentValues().apply {
            put("image_url", clean)
            put("image_tried_at", now)
        }
        writableDatabase.update(TABLE, cv, "id = ? AND TRIM(image_url) = ''", arrayOf(id))
    }

    /** 이 링크는 이미지를 찾아봤지만 없었다고 표시한다(같은 링크를 반복 요청하지 않게). */
    fun markImageTried(id: String, now: Long = System.currentTimeMillis()) {
        val cv = ContentValues().apply { put("image_tried_at", now) }
        writableDatabase.update(TABLE, cv, "id = ? AND image_tried_at = 0", arrayOf(id))
    }

    fun setNote(id: String, note: String) {
        val cv = ContentValues().apply { put("note", note.take(1000)) }
        writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id))
    }

    fun delete(id: String) {
        writableDatabase.delete(TABLE, "id = ?", arrayOf(id))
    }

    fun markAllRead(): Int {
        val cv = ContentValues().apply { put("is_read", 1) }
        return writableDatabase.update(TABLE, cv, "is_read = 0", null)
    }

    fun resetFetchedForRetry(): Int {
        val cv = ContentValues().apply { put("fetched_at", 0) }
        return writableDatabase.update(TABLE, cv, "title = ''", null)
    }

    // ---------------------------------------------------------------- 분류 규칙

    fun rules(): List<ClassifyRule> = readableDatabase.rawQuery(
        "SELECT * FROM $RULE_TABLE ORDER BY created_at ASC", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                add(
                    ClassifyRule(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        keyword = c.getString(c.getColumnIndexOrThrow("keyword")) ?: "",
                        category = c.getString(c.getColumnIndexOrThrow("category")) ?: "기타",
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) != 0,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    )
                )
            }
        }
    }

    fun addRule(keyword: String, category: String): ClassifyRule {
        val rule = ClassifyRule(
            id = "rule-" + UUID.randomUUID().toString().replace("-", "").take(10),
            keyword = keyword.trim().take(60),
            category = category,
            enabled = true,
            createdAt = System.currentTimeMillis(),
        )
        val cv = ContentValues().apply {
            put("id", rule.id)
            put("keyword", rule.keyword)
            put("category", rule.category)
            put("enabled", 1)
            put("created_at", rule.createdAt)
        }
        writableDatabase.insertWithOnConflict(RULE_TABLE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return rule
    }

    fun deleteRule(id: String) {
        writableDatabase.delete(RULE_TABLE, "id = ?", arrayOf(id))
    }

    // ---------------------------------------------------------------- 내부

    private fun Cursor.toLink(): Link {
        fun str(name: String) = getString(getColumnIndexOrThrow(name)) ?: ""
        fun flag(name: String) = getInt(getColumnIndexOrThrow(name)) != 0
        return Link(
            id = str("id"),
            url = str("url"),
            date = str("date"),
            timestamp = str("timestamp"),
            title = str("title"),
            source = str("source"),
            category = str("category"),
            domain = str("domain"),
            sourceLabel = str("source_label"),
            tags = str("tags").split(",").map { it.trim() }.filter { it.isNotEmpty() },
            note = str("note"),
            rating = LinkMarks.normalizeRating(getInt(getColumnIndexOrThrow("rating"))),
            flag = LinkFlag.fromKey(str("flag")),
            isRead = flag("is_read"),
            resolvedUrl = str("resolved_url"),
            description = str("description"),
            imageUrl = str("image_url"),
            imageTriedAt = getLong(getColumnIndexOrThrow("image_tried_at")),
            fetchedAt = getLong(getColumnIndexOrThrow("fetched_at")),
            aiSummary = str("ai_summary"),
            aiAt = getLong(getColumnIndexOrThrow("ai_at")),
            summaryKind = str("summary_kind"),
            playlistId = str("playlist_id"),
        )
    }

    companion object {
        const val DB_NAME = "linkdeck.db"
        const val DB_VERSION = 13
        private const val TAG = "LinkDatabase"

        /** id IN (...) 조회·갱신을 한 번에 넘기는 최대 id 수(SQLite 변수 한도보다 넉넉히 작게). */
        private const val ID_CHUNK = 400
        const val TABLE = "links"
        const val RULE_TABLE = "classify_rules"
    }
}
