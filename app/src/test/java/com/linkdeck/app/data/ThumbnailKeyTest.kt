package com.linkdeck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1.8.6 썸네일 미갱신 버그의 캐시 쪽 회귀 테스트.
 *
 * 화면(Compose) 쪽은 `remember(url)` 로 상태를 새로 만드는 것이 핵심이고,
 * 여기서는 그림을 주소로만 찾는다는 성질(주소가 다르면 캐시 이름도 다르다)을 지킨다.
 */
class ThumbnailKeyTest {

    private val a = "https://example.com/a.png"
    private val b = "https://example.com/b.png"

    @Test
    fun sameUrlAlwaysSameCacheName() {
        assertEquals(ThumbnailKey.cacheFileName(a), ThumbnailKey.cacheFileName(a))
    }

    @Test
    fun differentUrlsNeverShareCacheName() {
        assertNotEquals(ThumbnailKey.cacheFileName(a), ThumbnailKey.cacheFileName(b))
        assertNotEquals(
            ThumbnailKey.cacheFileName("https://example.com/img/1.png"),
            ThumbnailKey.cacheFileName("https://example.com/img/2.png"),
        )
        assertNotEquals(ThumbnailKey.cacheFileName(a), ThumbnailKey.cacheFileName("$a?s=1"))
    }

    @Test
    fun cacheNameIsMd5HexWithImgSuffix() {
        val name = ThumbnailKey.cacheFileName(a)
        assertEquals(36, name.length)
        assertTrue(name.endsWith(".img"))
        assertTrue(name.dropLast(4).all { it in "0123456789abcdef" })
        assertEquals(36, ThumbnailKey.cacheFileName("").length)
    }

    @Test
    fun sixtyFourUrlsGetSixtyFourNames() {
        val names = (1..64).map { ThumbnailKey.cacheFileName("https://example.com/img/$it.png") }
        assertEquals(64, names.toSet().size)
    }

    @Test
    fun blankUrlNeverLoads() {
        assertFalse(ThumbnailKey.shouldLoad("", null))
        assertFalse(ThumbnailKey.shouldLoad("   ", null))
    }

    @Test
    fun loadsOnlyWhenSlotIsEmpty() {
        assertTrue(ThumbnailKey.shouldLoad(a, null))
        assertFalse(ThumbnailKey.shouldLoad(a, "이미 그린 그림"))
    }
}
