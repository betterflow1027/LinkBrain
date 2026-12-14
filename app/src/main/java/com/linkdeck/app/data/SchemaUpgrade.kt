package com.linkdeck.app.data

/**
 * DB 스키마를 올릴 때 쓰는 SQL 판단만 모아 둔 곳.
 *
 * 안드로이드 SQLite 없이도 "이미 컬럼이 있으면 아무것도 하지 않는다"를 JVM 테스트로 확인할 수 있게
 * 분리했다. [LinkDatabase.onUpgrade] 는 `PRAGMA table_info(links)` 로 실제 컬럼 목록을 읽어
 * [imageColumnStatements]·[ratingFlagStatements] 에 넘기고, 돌려받은 문장만 실행한다.
 */
object SchemaUpgrade {

    const val LINKS_TABLE = "links"
    const val IMAGE_URL_COLUMN = "image_url"
    const val IMAGE_TRIED_COLUMN = "image_tried_at"
    const val RATING_COLUMN = "rating"
    const val FLAG_COLUMN = "flag"
    const val PLAYLIST_ID_COLUMN = "playlist_id"

    /** links 테이블 컬럼 이름들(소문자 비교). */
    fun hasColumn(existingColumns: Collection<String>, column: String): Boolean =
        existingColumns.any { it.equals(column, ignoreCase = true) }

    /**
     * DB v7(1.5.0): 링크 대표 이미지 주소(`image_url`)와, 이미지를 한 번 찾아봤는지
     * (`image_tried_at`)를 더한다. `image_tried_at` 이 없으면 og:image 가 없는 링크를
     * 앱을 열 때마다 다시 받게 되므로, 실패한 링크도 한 번만 시도하도록 함께 둔다.
     *
     * - 이미 있는 컬럼은 건너뛴다(두 번 실행해도 안전).
     */
    fun imageColumnStatements(
        existingColumns: Collection<String>,
        table: String = LINKS_TABLE,
    ): List<String> = buildList {
        if (!hasColumn(existingColumns, IMAGE_URL_COLUMN)) {
            add("ALTER TABLE $table ADD COLUMN $IMAGE_URL_COLUMN TEXT NOT NULL DEFAULT ''")
        }
        if (!hasColumn(existingColumns, IMAGE_TRIED_COLUMN)) {
            add("ALTER TABLE $table ADD COLUMN $IMAGE_TRIED_COLUMN INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * DB v8(1.7.0): 별점(`rating` 0~5)과 4색 깃발(`flag` = none·red·blue·white)을 더한다.
     *
     * - 예전 즐겨찾기(`is_favorite = 1`)는 별점 5점으로 옮긴다(이미 별점이 있는 행은 그대로).
     * - `is_favorite` 컬럼은 남겨 두고, 별점을 저장할 때 0점 여부로 함께 맞춘다.
     *   (1.6.0 이하가 읽던 값과 같은 뜻을 유지해 백업·조회가 어긋나지 않게.)
     * - 컬럼이 이미 있으면 ALTER 는 건너뛰고, 즐겨찾기 → 별점 반영만 다시 확인한다(두 번 실행해도 안전).
     */
    fun ratingFlagStatements(
        existingColumns: Collection<String>,
        table: String = LINKS_TABLE,
    ): List<String> = buildList {
        if (!hasColumn(existingColumns, RATING_COLUMN)) {
            add("ALTER TABLE $table ADD COLUMN $RATING_COLUMN INTEGER NOT NULL DEFAULT 0")
        }
        if (!hasColumn(existingColumns, FLAG_COLUMN)) {
            add("ALTER TABLE $table ADD COLUMN $FLAG_COLUMN TEXT NOT NULL DEFAULT 'none'")
        }
        // 별점이 아직 없는 즐겨찾기만 5점으로. 이미 별점을 매긴 행은 건드리지 않는다.
        add(
            "UPDATE $table SET $RATING_COLUMN = ${LinkMarks.MAX_RATING} " +
                "WHERE is_favorite = 1 AND $RATING_COLUMN = 0"
        )
    }

    /**
     * DB v9(1.8.0): 유튜브 탭의 재생목록별 보기를 위해 `playlist_id` 를 더한다.
     *
     * - 컬럼이 이미 있으면 ALTER 는 건너뛴다(두 번 실행해도 안전).
     * - 조회가 `playlist_id = ?` 로 걸리므로 인덱스도 함께 만들되, `IF NOT EXISTS` 로 중복을 피한다.
     * - 기존 링크는 빈 문자열로 남고, 재생목록 동기화가 다시 그 영상을 만났을 때 채워진다.
     */
    fun playlistStatements(
        existingColumns: Collection<String>,
        table: String = LINKS_TABLE,
    ): List<String> = buildList {
        if (!hasColumn(existingColumns, PLAYLIST_ID_COLUMN)) {
            add("ALTER TABLE $table ADD COLUMN $PLAYLIST_ID_COLUMN TEXT NOT NULL DEFAULT ''")
        }
        add(
            "CREATE INDEX IF NOT EXISTS idx_links_playlist ON $table($PLAYLIST_ID_COLUMN)"
        )
    }

    /**
     * DB v9(1.8.0): 짧은 주소(`share.google`·`t.co`·`bit.ly`…)로 저장된 예전 링크를 다시 수집하게 한다.
     *
     * `fetched_at = 0` 으로 되돌리면 앱을 열 때 제목 수집 큐가 그 링크를 다시 읽고,
     * 진짜 목적지가 나오면 `url` 자체가 목적지로 바뀌며 짧은 주소가 보관함에서 사라진다.
     * 진짜 주소로 이미 바뀐 링크는 `domain` 이 짧은 주소가 아니므로 다시 잡히지 않는다.
     */
    fun canonicalUrlStatements(table: String = LINKS_TABLE): List<String> {
        val hosts = UrlCanonical.SHORTENER_HOSTS.joinToString(",") { "'$it'" }
        return listOf("UPDATE $table SET fetched_at = 0 WHERE domain IN ($hosts)")
    }

    /**
     * DB v10(1.8.2): Threads 링크를 다시 수집하게 한다.
     *
     * 1.8.1 까지는 `threads.com` 이 일반 브라우저 UA 에게 돌려준 `<title>Threads</title>` 껍데기와
     * 빈 썸네일이 그대로 저장됐다. 이 행들의 `fetched_at`·`image_tried_at` 을 0 으로 되돌리면
     * 업데이트 후 앱을 열 때 자동 검토가 도로 잡아 본문·글쓴이·og:image 를 채운다.
     * (도메인이 이미 threads 로 풀린 행만 건드린다. `share.google` 로 남은 행은 v9 이 이미 되돌렸다.)
     */
    fun threadsStatements(table: String = LINKS_TABLE): List<String> {
        val hosts = THREADS_HOSTS.joinToString(",") { "'$it'" }
        return listOf(
            "UPDATE $table SET fetched_at = 0, image_tried_at = 0 " +
                "WHERE domain IN ($hosts) " +
                "AND (TRIM(image_url) = '' OR LOWER(TRIM(title)) = 'threads')"
        )
    }

    /**
     * DB v11(1.8.4): Threads `/share/...` 공유 주소로 저장된 링크를 다시 수집하게 한다.
     *
     * 1.8.3 까지는 `/@글쓴이/post/번호` 모양만 Threads 글로 알아봐서, 공유 주소는
     * 제목·썸네일이 빈 카드로 남았다. `fetched_at`·`image_tried_at` 을 0 으로 되돌리면
     * 업데이트 후 앱을 열 때 자동 검토가 도로 잡아 글 주소로 풀고 본문·썸네일을 채운다.
     *
     * 함께 되돌리는 행: Threads 인데 제목이 비었거나 `Threads` 껍데기로 남았거나 썸네일이 없는 행
     * (1.8.2 의 v10 과 같은 조건에 공유 주소를 더한 것). 한 번의 업데이트에 한 번씩만 다시 시도한다.
     */
    fun threadsShareStatements(table: String = LINKS_TABLE): List<String> {
        val hosts = THREADS_HOSTS.joinToString(",") { "'$it'" }
        val share = listOf("threads.com", "threads.net")
            .flatMap { host -> listOf("%://$host/share/%", "%://www.$host/share/%") }
            .joinToString(" OR ") { pattern ->
                "LOWER(url) LIKE '$pattern' OR LOWER(resolved_url) LIKE '$pattern'"
            }
        return listOf(
            "UPDATE $table SET fetched_at = 0, image_tried_at = 0 " +
                "WHERE domain IN ($hosts) " +
                "AND ($share " +
                "OR TRIM(title) = '' OR LOWER(TRIM(title)) = 'threads' OR TRIM(image_url) = '')"
        )
    }

    /** Threads 도메인 표기(www. 는 [UrlUtils.domainOf] 가 떼지만 예전 행을 위해 함께 둔다). */
    val THREADS_HOSTS: List<String> = listOf(
        "threads.com", "www.threads.com", "threads.net", "www.threads.net",
    )

    /**
     * DB v12(1.8.7): 인스타그램 링크를 다시 수집하게 한다.
     *
     * 1.8.6 까지는 `instagram.com` 을 일반 브라우저 UA 로만 읽어 `<title>Instagram</title>` 껍데기와
     * 빈 썸네일이 그대로 남았다(자바스크립트로 그리는 사이트). 이 행들의 `fetched_at`·`image_tried_at`
     * 을 0 으로 되돌리면 업데이트 후 앱을 열 때 자동 검토가 도로 잡아 크롤러 UA 로 본문·글쓴이·og:image
     * 를 채우고, `/share/...` 공유 주소는 게시물 주소로 바뀐다.
     */
    fun instagramStatements(table: String = LINKS_TABLE): List<String> {
        val hosts = INSTAGRAM_HOSTS.joinToString(",") { "'$it'" }
        return listOf(
            "UPDATE $table SET fetched_at = 0, image_tried_at = 0 " +
                "WHERE domain IN ($hosts) " +
                "AND (TRIM(title) = '' OR LOWER(TRIM(title)) IN ('instagram','인스타그램') " +
                "OR TRIM(image_url) = '')"
        )
    }

    /** 인스타그램 도메인 표기(www. 는 [UrlUtils.domainOf] 가 떼지만 예전 행을 위해 함께 둔다). */
    val INSTAGRAM_HOSTS: List<String> = listOf(
        "instagram.com", "www.instagram.com",
    )

    /**
     * DB v13(1.8.8): 로그인 벽·차단/오류 화면의 제목이 저장된 링크를 다시 수집하게 한다.
     *
     * 1.8.7 까지는 `naver.me` 같은 짧은 주소가 `nid.naver.com/nidlogin.login?url=…` 로 튕길 때
     * 그 로그인 페이지의 제목(`NAVER 로그인`)을 진짜 제목으로 저장했다. 이제는 벽이 쿼리에 담아 보낸
     * 실제 목적지 주소를 꺼내 브라우저로 열고, 제목을 못 받으면 제목을 비운 채 목적지 주소만 남긴다.
     * `fetched_at`·`image_tried_at` 을 0 으로 되돌리면 업데이트 후 앱을 열 때 자동 검토가 그 카드를
     * 다시 잡는다.
     */
    fun wallTitleStatements(table: String = LINKS_TABLE): List<String> {
        val exact = WALL_TITLES
            .map { it.replace("'", "''") }
            .joinToString(" OR ") { "LOWER(TRIM(title)) = '$it'" }
        val domains = WALL_HOSTS.joinToString(", ") { "'$it'" }
        return listOf(
            "UPDATE $table SET fetched_at = 0, image_tried_at = 0 " +
                "WHERE domain IN ($domains) " +
                "OR ($exact) " +
                "OR LOWER(TRIM(title)) LIKE '%로그인' " +
                "OR LOWER(TRIM(title)) LIKE '%login'"
        )
    }

    /** 로그인 벽이 목적지로 넘어가기 전에 머무는 단축 주소·로그인 호스트. */
    val WALL_HOSTS: List<String> = listOf(
        "naver.me", "nid.naver.com",
    )

    /** 껍데기로 저장된 로그인·오류 화면 제목. */
    private val WALL_TITLES: List<String> = listOf(
        "naver 로그인", "네이버 로그인", "네이버 : 로그인", "네이버 로그인 : naver",
        "[에러] 에러페이지 - 시스템오류", "에러페이지 - 시스템오류", "시스템오류",
        "로그인", "login", "sign in", "signin",
    )
}
