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
}
