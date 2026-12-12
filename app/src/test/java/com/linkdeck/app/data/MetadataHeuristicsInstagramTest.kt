package com.linkdeck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1.8.7 인스타그램 제목 수집 회귀 테스트.
 *
 * `instagram.com` 은 일반 브라우저 UA 에게 `<title>Instagram</title>` 빈 껍데기만 주고,
 * Meta 링크 미리보기 크롤러(`facebookexternalhit/1.1`)에게만 og 태그를 준다.
 * 여기서는 그 크롤러 응답에서 제목·글쓴이·설명·이미지·게시물 주소를 뽑는 규칙을 지킨다.
 *
 * HTML 은 2026-12-12 에 `https://www.instagram.com/share/BAkJ3NgEym` →
 * `https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/` 로 풀린 실제 응답에서 옮겼다.
 */
class MetadataHeuristicsInstagramTest {

    private val shareUrl = "https://www.instagram.com/share/BAkJ3NgEym"
    private val postUrl = "https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/"
    private val caption = "앤트로픽이 공개한 LLM 성능 높여주는 오픈소스"

    private val crawlerHtml = """
        <html><head>
        <title>Instagram</title>
        <meta name="twitter:title" content="&#xc870;&#xcf54;&#xb529; (&#064;youtubejocoding) &#x2022; Instagram &#xb9b4;&#xc2a4;" />
        <meta property="og:title" content="Instagram&#xc758; &#xc870;&#xcf54;&#xb529;&#xb2d8; : &quot;$caption&quot;" />
        <meta property="og:image" content="https://scontent-sea5-1.cdninstagram.com/v/t51/957871961_n.jpg?stp=cmp1&amp;_nc_cat=111" />
        <meta property="og:url" content="$postUrl" />
        <meta property="og:description" content="172 likes, 6 comments - youtubejocoding - December 11, 2026: &quot;$caption&quot;. " />
        </head><body></body></html>
    """.trimIndent()

    private val englishHtml = """
        <html><head>
        <title>Instagram</title>
        <meta name="twitter:title" content="&#xc870;&#xcf54;&#xb529; (&#064;youtubejocoding) &#x2022; Instagram reel" />
        <meta property="og:title" content="&#xc870;&#xcf54;&#xb529; on Instagram: &quot;$caption&quot;" />
        <meta property="og:url" content="$postUrl" />
        <meta property="og:description" content="172 likes, 6 comments - youtubejocoding on December 11, 2026: &quot;$caption&quot;. " />
        </head><body></body></html>
    """.trimIndent()

    private val shellHtml = "<html><head><title>Instagram</title></head><body></body></html>"

    @Test
    fun instagramHostsOnly() {
        assertTrue(MetadataHeuristics.isInstagramHost("instagram.com"))
        assertTrue(MetadataHeuristics.isInstagramHost("www.instagram.com"))
        assertTrue(MetadataHeuristics.isInstagramHost("m.instagram.com"))
        assertFalse(MetadataHeuristics.isInstagramHost("l.instagram.com"))
        assertFalse(MetadataHeuristics.isInstagramHost("threads.com"))
    }

    @Test
    fun postAndShareUrlsAreSeparated() {
        val reel = MetadataHeuristics.instagramPost(postUrl)
        assertEquals("youtubejocoding", reel?.handle)
        assertEquals("reel", reel?.kind)
        assertEquals("DgzsFBqOtEP", reel?.code)
        assertEquals("p", MetadataHeuristics.instagramPost("https://instagram.com/p/DgzsFBqOtEP/?igsh=x")?.kind)

        assertNull(MetadataHeuristics.instagramPost(shareUrl))
        assertNull(MetadataHeuristics.instagramPost("https://www.instagram.com/youtubejocoding/"))
        assertNull(MetadataHeuristics.instagramPost("https://www.instagram.com/reels/audio/1234/"))

        assertTrue(MetadataHeuristics.isInstagramShareUrl(shareUrl))
        assertFalse(MetadataHeuristics.isInstagramShareUrl(postUrl))
    }

    @Test
    fun canonicalPostUrlDropsShareTokenAndQuery() {
        assertEquals(postUrl, MetadataHeuristics.instagramCanonicalUrl("$postUrl?igsh=abc123"))
        assertEquals(
            "https://www.instagram.com/reel/DgzsFBqOtEP/",
            MetadataHeuristics.instagramCanonicalUrl("https://instagram.com/reel/DgzsFBqOtEP/"),
        )
        assertEquals("", MetadataHeuristics.instagramCanonicalUrl(shareUrl))
    }

    @Test
    fun crawlerHtmlGivesCaptionAuthorAndImage() {
        val data = MetadataHeuristics.parseInstagramHtml(crawlerHtml, postUrl)
        assertNotNull(data)
        assertEquals(caption, data?.title)
        assertEquals("조코딩 (@youtubejocoding)", data?.author)
        assertEquals(postUrl, data?.canonicalUrl)
        assertEquals(
            "https://scontent-sea5-1.cdninstagram.com/v/t51/957871961_n.jpg?stp=cmp1&_nc_cat=111",
            data?.imageUrl,
        )
        assertTrue(data?.description.orEmpty().startsWith("조코딩 (@youtubejocoding) · 172 likes, 6 comments"))
        assertFalse(MetadataHeuristics.isPlaceholderTitle(data?.title.orEmpty(), "https://instagram.com"))
    }

    @Test
    fun englishResponseGivesSameCard() {
        val korean = MetadataHeuristics.parseInstagramHtml(crawlerHtml, postUrl)
        val english = MetadataHeuristics.parseInstagramHtml(englishHtml, postUrl)
        assertEquals(korean?.title, english?.title)
        assertEquals(korean?.author, english?.author)
        assertEquals(
            "조코딩 (@youtubejocoding) · 172 likes, 6 comments · December 11, 2026",
            english?.description,
        )
    }

    @Test
    fun browserShellIsNotATitle() {
        assertNull(MetadataHeuristics.parseInstagramHtml(shellHtml, shareUrl))
        assertNull(MetadataHeuristics.parseInstagramHtml("", postUrl))
    }

    @Test
    fun shareUrlBecomesPostUrlForStorage() {
        val data = MetadataHeuristics.parseInstagramHtml(crawlerHtml, postUrl)
        val replacement = UrlCanonical.replacement(shareUrl, data?.canonicalUrl.orEmpty(), data?.title.orEmpty())
        assertEquals(
            "https://instagram.com/youtubejocoding/reel/DgzsFBqOtEP",
            UrlUtils.normalize(replacement.orEmpty()),
        )
        assertEquals(
            "Instagram",
            UrlUtils.sourceFromUrl("https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/"),
        )
    }

    @Test
    fun migrationRefetchesBrokenInstagramRows() {
        val sql = SchemaUpgrade.instagramStatements("links").joinToString("\n")
        assertTrue(sql.contains("fetched_at = 0"))
        assertTrue(sql.contains("image_tried_at = 0"))
        assertTrue(sql.contains("'instagram.com'"))
        assertTrue(sql.contains("'인스타그램'"))
    }
}
