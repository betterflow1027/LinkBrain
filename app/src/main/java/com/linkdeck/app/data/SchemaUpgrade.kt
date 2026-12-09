package com.linkdeck.app.data

/**
 * DB 스키마를 올릴 때 쓰는 SQL 판단만 모아 둔 곳.
 *
 * 안드로이드 SQLite 없이도 "이미 컬럼이 있으면 아무것도 하지 않는다"를 JVM 테스트로 확인할 수 있게
 * 분리했다. [LinkDatabase.onUpgrade] 는 `PRAGMA table_info(links)` 로 실제 컬럼 목록을 읽어
 * [imageColumnStatements] 에 넘기고, 돌려받은 문장만 실행한다.
 */
object SchemaUpgrade {

    const val LINKS_TABLE = "links"
    const val IMAGE_URL_COLUMN = "image_url"

    /** links 테이블 컬럼 이름들(소문자 비교). */
    fun hasColumn(existingColumns: Collection<String>, column: String): Boolean =
        existingColumns.any { it.equals(column, ignoreCase = true) }

    /**
     * DB v7(1.5.0): 링크 대표 이미지 주소를 담는 `image_url` 컬럼을 더한다.
     *
     * - 이미 컬럼이 있으면 빈 목록(두 번 실행해도 안전).
     * - 없으면 `ALTER TABLE ... ADD COLUMN image_url TEXT NOT NULL DEFAULT ''` 한 문장.
     */
    fun imageColumnStatements(
        existingColumns: Collection<String>,
        table: String = LINKS_TABLE,
    ): List<String> {
        if (hasColumn(existingColumns, IMAGE_URL_COLUMN)) return emptyList()
        return listOf(
            "ALTER TABLE $table ADD COLUMN $IMAGE_URL_COLUMN TEXT NOT NULL DEFAULT ''",
        )
    }
}
