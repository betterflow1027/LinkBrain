package com.linkdeck.app.data

import java.security.MessageDigest

/**
 * 썸네일 캐시 키와 "지금 불러와야 하는가" 판단 (1.8.6).
 *
 * 그림은 언제나 **이미지 주소(url)** 로만 찾는다. 게시물 id 나 목록에서의 자리로 찾으면,
 * 게시물이 자리를 옮기거나 다른 게시물의 자리를 물려받을 때 이전 게시물 그림이 따라온다.
 * 그래서 메모리·디스크 캐시 파일 이름도 주소에서만 만든다.
 *
 * 안드로이드에 기대지 않는 순수 로직이라 `tests/run-tests.sh` 에서 그대로 검증한다.
 */
object ThumbnailKey {

    /** 메모리·디스크 캐시에서 [url] 의 그림을 찾는 파일 이름(32자 MD5 hex + `.img`). */
    fun cacheFileName(url: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(url.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) } + ".img"
    }

    /**
     * 지금 [current] 그림을 들고 있는 슬롯이 [url] 에 대해 새로 불러와야 하는지.
     *
     * - 주소가 비었으면 그릴 것이 없으니 불러오지 않는다(이전 그림을 남기지 않는다).
     * - 이미 그림이 있으면 다시 받지 않는다(목록을 다시 그릴 때 깜빡이지 않는다).
     */
    fun shouldLoad(url: String, current: Any?): Boolean = url.isNotBlank() && current == null
}
