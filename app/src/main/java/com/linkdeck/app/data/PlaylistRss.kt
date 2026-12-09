package com.linkdeck.app.data

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 유튜브 재생목록 주소 해석과 재생목록 RSS(Atom) 해석.
 *
 * 유튜브는 `공개`·`일부공개` 재생목록에 대해 아래 주소로 RSS(Atom) 피드를 제공한다.
 * 로그인도 API 키도 필요 없다.
 *
 *   https://www.youtube.com/feeds/videos.xml?playlist_id=PL...
 *
 * 이 파일은 안드로이드에 의존하지 않으므로 JVM 테스트(tests/Harness.kt)로 그대로 검증한다.
 * 실제 다운로드·보관함 저장은 PlaylistSync.kt 가 맡는다.
 */
object YouTubePlaylist {

    /**
     * 재생목록 ID 로 인정하는 접두사.
     *  PL·OL…  : 사용자가 만든 재생목록·앨범
     *  UU·UULF·UULV : 채널의 업로드 영상(자동)
     *  LL      : 좋아요 표시한 영상
     *  RD      : 믹스/라디오
     *  FL      : 즐겨찾기
     *  SE      : 검색 결과 임시 목록
     */
    private val PREFIXES = listOf("PL", "OL", "UU", "LL", "RD", "FL", "SE")

    /** 재생목록 ID 모양. 접두사 2~4자 + 본문(보통 16~32자). */
    private val ID = Regex("^[A-Za-z0-9_-]{10,64}$")

    /** 주소 안의 `list=` 값. `?list=`, `&list=`, `#list=` 모두 받는다. */
    private val LIST_PARAM = Regex("[?&#]list=([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE)

    /**
     * 붙여넣은 글에서 재생목록 ID 를 뽑는다. 못 뽑으면 null.
     *
     * 받는 모양:
     *  - `https://www.youtube.com/playlist?list=PLxxxx`
     *  - `https://youtube.com/watch?v=영상&list=PLxxxx&index=3`
     *  - `https://m.youtube.com/watch?v=영상&list=PLxxxx`
     *  - `https://music.youtube.com/playlist?list=OLAK5uy_xxxx`
     *  - `PLxxxx` / `UUxxxx` / `OLAK5uy_xxxx` 같은 ID 그대로
     *  - 위 주소가 문장 속에 섞여 있는 경우
     */
    fun playlistId(input: String?): String? {
        val raw = input?.trim().orEmpty()
        if (raw.isEmpty()) return null
        // 유튜브 공유 메뉴가 HTML 로 넘겨줄 때 `&amp;list=` 로 오는 경우가 있다.
        val text = raw.replace("&amp;", "&")
        if (isId(text)) return text

        val source = if (text.contains("http", ignoreCase = true)) {
            UrlUtils.findFirstUrl(text) ?: text
        } else {
            text
        }

        LIST_PARAM.find(source)?.groupValues?.getOrNull(1)?.let { candidate ->
            if (isId(candidate)) return candidate
        }
        // ID 뒤에 공백·설명이 붙은 경우 ("PLxxxx 즐겨찾기")
        val firstToken = source.trim().substringBefore(' ').substringBefore('\n').trim()
        return if (isId(firstToken)) firstToken else null
    }

    /** RSS 주소. */
    fun feedUrl(playlistId: String): String =
        "https://www.youtube.com/feeds/videos.xml?playlist_id=$playlistId"

    /** 재생목록 페이지 주소 (사용자가 확인하고 싶을 때). */
    fun pageUrl(playlistId: String): String =
        "https://www.youtube.com/playlist?list=$playlistId"

    private fun isId(value: String): Boolean =
        ID.matches(value) && PREFIXES.any { value.startsWith(it) }
}

/** 재생목록 RSS 의 영상 한 개. */
data class PlaylistVideo(
    val videoId: String,
    /** `https://www.youtube.com/watch?v=…` (피드의 alternate 링크 우선) */
    val url: String,
    val title: String,
    val channel: String,
    /** 피드의 `<published>` 원문 (ISO 8601). 없으면 빈 문자열. */
    val published: String,
    val thumbnail: String,
)

/** 재생목록 RSS 한 장. */
data class PlaylistFeed(
    /** 재생목록 제목. 비공개·삭제된 목록이면 빈 문자열. */
    val title: String,
    /** 최신순 영상 (유튜브는 최대 15개까지 준다). */
    val videos: List<PlaylistVideo>,
)

/**
 * 유튜브 재생목록 RSS(Atom) 해석기.
 *
 * XML 라이브러리를 쓰지 않고 필요한 태그만 정규식으로 읽는다.
 * (피드 구조가 단순하고, 새 의존성을 늘리지 않기 위해)
 */
object PlaylistRss {

    private val DOT = setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)

    private val ENTRY = Regex("<entry\\b[^>]*>(.*?)</entry>", DOT)
    private val TITLE = Regex("<title\\b[^>]*>(.*?)</title>", DOT)
    private val VIDEO_ID = Regex("<yt:videoId\\b[^>]*>(.*?)</yt:videoId>", DOT)
    private val CHANNEL = Regex("<author\\b[^>]*>.*?<name\\b[^>]*>(.*?)</name>", DOT)
    private val PUBLISHED = Regex("<published\\b[^>]*>(.*?)</published>", DOT)
    private val THUMBNAIL = Regex("<media:thumbnail\\b[^>]*\\burl\\s*=\\s*\"([^\"]*)\"", DOT)
    private val LINK_ALT_FIRST =
        Regex("<link\\b[^>]*\\brel\\s*=\\s*\"alternate\"[^>]*\\bhref\\s*=\\s*\"([^\"]*)\"", DOT)
    private val LINK_HREF_FIRST =
        Regex("<link\\b[^>]*\\bhref\\s*=\\s*\"([^\"]*)\"[^>]*\\brel\\s*=\\s*\"alternate\"", DOT)
    private val CDATA = Regex("<!\\[CDATA\\[(.*?)]]>", DOT)
    private val VIDEO_ID_SHAPE = Regex("^[A-Za-z0-9_-]{6,20}$")

    private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.KOREA)

    /**
     * 피드 본문을 해석한다. Atom 피드가 아니면(404·오류 HTML 등) null.
     * 영상이 없는 재생목록은 [PlaylistFeed.videos] 가 빈 목록으로 돌아온다.
     */
    fun parse(xml: String): PlaylistFeed? {
        val text = xml.trim()
        if (text.isEmpty()) return null
        if (!text.contains("<feed", ignoreCase = true)) return null

        val entries = ENTRY.findAll(text).toList()
        // 피드 제목은 entry 밖에서 찾는다(entry 의 <title> 은 영상 제목).
        val outside = ENTRY.replace(text, " ")
        val feedTitle = clean(TITLE.find(outside)?.groupValues?.getOrNull(1))
        return PlaylistFeed(
            title = feedTitle,
            videos = dedupe(entries.mapNotNull { entry(it.groupValues[1]) }),
        )
    }

    /**
     * 같은 영상이 두 번 들어 있는 피드에서 처음 것만 남긴다(순서 유지).
     * 보관함 쪽에서도 `url` UNIQUE 로 한 번 더 걸러지지만, 한 번의 저장 묶음에 같은 주소를 넣지 않는다.
     */
    fun dedupe(videos: List<PlaylistVideo>): List<PlaylistVideo> {
        if (videos.size < 2) return videos
        val seen = HashSet<String>(videos.size)
        return videos.filter { seen.add(it.videoId) }
    }

    /** `<entry>` 하나를 영상으로. videoId 가 없으면 null. */
    fun entry(body: String): PlaylistVideo? {
        val videoId = clean(VIDEO_ID.find(body)?.groupValues?.getOrNull(1))
        if (!VIDEO_ID_SHAPE.matches(videoId)) return null
        val title = clean(TITLE.find(body)?.groupValues?.getOrNull(1))
        val channel = clean(CHANNEL.find(body)?.groupValues?.getOrNull(1))
        val published = clean(PUBLISHED.find(body)?.groupValues?.getOrNull(1))
        val thumbnail = clean(THUMBNAIL.find(body)?.groupValues?.getOrNull(1))
            .ifBlank { "https://img.youtube.com/vi/$videoId/hqdefault.jpg" }
        val alternate = clean(
            (LINK_ALT_FIRST.find(body) ?: LINK_HREF_FIRST.find(body))?.groupValues?.getOrNull(1),
        )
        val url = if (alternate.startsWith("http")) alternate
        else "https://www.youtube.com/watch?v=$videoId"
        return PlaylistVideo(
            videoId = videoId,
            url = url,
            title = title,
            channel = channel,
            published = published,
            thumbnail = thumbnail,
        )
    }

    /**
     * `<published>2026-12-01T09:12:33+00:00</published>` 를 보관함의 시각 표기
     * `yyyy-MM-dd HH:mm` (기기 시간대)로 바꾼다. 해석할 수 없으면 빈 문자열.
     */
    fun stamp(published: String, zone: ZoneId = ZoneId.systemDefault()): String {
        val raw = published.trim()
        if (raw.isEmpty()) return ""
        return runCatching {
            OffsetDateTime.parse(raw).atZoneSameInstant(zone).format(STAMP)
        }.getOrElse {
            // 시간대 없이 오는 경우도 있어 마지막으로 한 번 더 시도한다.
            runCatching {
                java.time.LocalDateTime.parse(raw).format(STAMP)
            }.getOrDefault("")
        }
    }

    /** CDATA·엔티티·태그를 걷어내고 한 줄로 만든다. */
    private fun clean(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        var text: String = raw
        CDATA.find(text)?.let { match -> text = match.groupValues[1] }
        text = text.replace("<![CDATA[", "").replace("]]>", "")
        text = text.replace(Regex("<[^>]*>"), " ")
        text = CaptionText.decodeEntities(text)
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
