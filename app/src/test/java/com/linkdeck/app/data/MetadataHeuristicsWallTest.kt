package com.linkdeck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1.8.8 로그인 벽·차단/오류 화면 **공통** 처리 회귀 테스트.
 *
 * 네이버만 따로 고치지 않고 호스트·경로·제목 세 가지 규칙으로 판단한다. 여기서 지키려는 것:
 *  - `naver.me/…` 같은 짧은 주소는 단축 주소로 본다(목적지로 풀릴 때까지 다시 연다).
 *  - 로그인 화면 호스트(`nid.naver.com` 등)와 경로(`/login`, `/signin`, `/auth` …)는 벽이다.
 *  - 벽이 쿼리에 담아 보낸 실제 목적지(`url`·`continue`·`redirect_uri` …)를 복원한다.
 *  - 벽의 제목(`NAVER 로그인`, `[에러] 에러페이지 - 시스템오류`)은 진짜 제목이 아니다.
 *    단, `쿠팡 로그인 오류 해결법` 같은 본문 제목은 벽으로 오인하지 않는다.
 *
 * 실제 사슬(2026-12-15 확인): `https://naver.me/FlBCOmXW` → 307 →
 * `https://m.smartstore.naver.com/maybomnal/products/13736361827?NaPm=…` → 307 →
 * `https://nid.naver.com/nidlogin.login?url=…` (제목 `NAVER 로그인`).
 */
class MetadataHeuristicsWallTest {

    private val shortUrl = "https://naver.me/FlBCOmXW"
    private val storeUrl = "https://m.smartstore.naver.com/maybomnal/products/13736361827"
    private val loginUrl = "https://nid.naver.com/nidlogin.login?url=" +
        "https%3A%2F%2Fm.smartstore.naver.com%2Fmaybomnal%2Fproducts%2F13736361827%3F" +
        "NaPm%3Dct%253Dmxngw4zd%257Cci%253DERa1d8c2b8"
    private val errorPageTitle = "[에러] 에러페이지 - 시스템오류"

    // ------------------------------------------------------------ 짧은 주소

    @Test
    fun naverShortUrlIsTreatedAsRedirectWrapper() {
        assertTrue(MetadataHeuristics.isRedirectWrapper(shortUrl))
        assertTrue(UrlCanonical.isShortener(shortUrl))
        assertTrue(FullReview.isWrapper(shortUrl))
        assertFalse(MetadataHeuristics.isRedirectWrapper(storeUrl))
    }

    // ------------------------------------------------------------ 벽 판정 (주소)

    @Test
    fun loginHostsAndPathsAreWalls() {
        assertTrue(MetadataHeuristics.isLoginWallUrl(loginUrl))
        assertTrue(MetadataHeuristics.isLoginWallUrl("https://nid.naver.com/nidlogin.login"))
        assertTrue(
            MetadataHeuristics.isLoginWallUrl(
                "https://accounts.google.com/signin/v2/identifier?flowName=GlifWebSignIn",
            ),
        )
        assertTrue(MetadataHeuristics.isLoginWallUrl("https://github.com/login?return_to=%2Fissues"))
        assertTrue(MetadataHeuristics.isLoginWallUrl("https://example.com/auth/callback?code=x"))

        assertFalse(MetadataHeuristics.isLoginWallUrl(storeUrl))
        assertFalse(MetadataHeuristics.isLoginWallUrl("https://example.com/posts/42"))
        assertFalse(MetadataHeuristics.isLoginWallUrl("https://blog.naver.com/someone/223456789"))
    }

    // ------------------------------------------------------------ 벽 판정 (제목)

    @Test
    fun loginAndErrorShellTitlesAreWalls() {
        assertTrue(MetadataHeuristics.isLoginWallTitle("NAVER 로그인"))
        assertTrue(MetadataHeuristics.isLoginWallTitle("네이버 로그인"))
        assertTrue(MetadataHeuristics.isLoginWallTitle("네이버 : 로그인"))
        assertTrue(MetadataHeuristics.isLoginWallTitle("로그인"))
        assertTrue(MetadataHeuristics.isLoginWallTitle("Sign in"))
        assertTrue(MetadataHeuristics.isLoginWallTitle("Instagram 로그인 • Instagram"))
        assertTrue(MetadataHeuristics.isLoginWallTitle(errorPageTitle))
        assertTrue(MetadataHeuristics.isLoginWallTitle("시스템오류"))
    }

    @Test
    fun contentTitlesAreNotMistakenForWalls() {
        assertFalse(MetadataHeuristics.isLoginWallTitle("쿠팡 로그인 오류 해결법"))
        assertFalse(MetadataHeuristics.isLoginWallTitle("로그인 없이 네이버 블로그 보기"))
        assertFalse(MetadataHeuristics.isLoginWallTitle("마이봄날 안전 도어가드 후기"))
        assertFalse(MetadataHeuristics.isLoginWallTitle(""))
    }

    @Test
    fun wideRuleForUrlDecisionsAndNarrowRuleForTitles() {
        // 기술 글 제목에도 들어가는 말은 주소 판단에만 쓰고, 제목은 지우지 않는다.
        assertTrue(MetadataHeuristics.isLoginWallTitle("reCAPTCHA 적용기"))
        assertFalse(MetadataHeuristics.isLoginShellTitle("reCAPTCHA 적용기"))
        assertFalse(MetadataHeuristics.isLoginShellTitle("쿠팡 로그인 오류 해결법"))
        // 404·차단 문구는 1.8.7 처럼 벽으로 본다(주소를 그 페이지로 바꾸지 않는다).
        assertTrue(MetadataHeuristics.isLoginWallTitle("페이지를 찾을 수 없습니다"))
        assertTrue(UrlCanonical.isWall("https://example.com/gone", "페이지를 찾을 수 없습니다"))
    }

    @Test
    fun placeholderTitlesCoverWallsAndKeepRealTitles() {
        assertTrue(MetadataHeuristics.isPlaceholderTitle("NAVER 로그인", loginUrl))
        assertTrue(MetadataHeuristics.isPlaceholderTitle("네이버 : 로그인", shortUrl))
        assertTrue(MetadataHeuristics.isPlaceholderTitle(errorPageTitle, storeUrl))
        // 최종 주소가 로그인 화면이면 제목이 무엇이든 껍데기다.
        assertTrue(MetadataHeuristics.isPlaceholderTitle("마이봄날 안전 도어가드", loginUrl))

        assertFalse(MetadataHeuristics.isPlaceholderTitle("마이봄날 안전 도어가드", storeUrl))
        assertFalse(MetadataHeuristics.isPlaceholderTitle("쿠팡 로그인 오류 해결법", "https://example.com/a"))
    }

    @Test
    fun loginTitleIsNeverSavedAsRealTitle() {
        assertFalse(
            MetadataHeuristics.shouldReplaceTitle(
                existing = "",
                fetchedAt = 0L,
                metadataTitle = "NAVER 로그인",
                finalUrl = loginUrl,
            ),
        )
        assertTrue(
            MetadataHeuristics.shouldReplaceTitle(
                existing = "",
                fetchedAt = 0L,
                metadataTitle = "마이봄날 안전 도어가드",
                finalUrl = storeUrl,
            ),
        )
    }

    // ------------------------------------------------------------ 목적지 복원

    @Test
    fun destinationIsRestoredFromLoginWallQuery() {
        val restored = MetadataHeuristics.destinationUrl(loginUrl)
        assertNotNull(restored)
        // 추적 파라미터(NaPm)는 정리되어 실제 상품 주소만 남는다.
        assertEquals(storeUrl, UrlUtils.normalize(restored.orEmpty()))
        assertTrue(restored.orEmpty().startsWith(storeUrl))
    }

    @Test
    fun destinationIsRestoredFromCommonQueryNames() {
        assertEquals(
            "https://mail.google.com/mail/u/0/",
            MetadataHeuristics.destinationUrl(
                "https://accounts.google.com/signin/oauth?continue=https%3A%2F%2Fmail.google.com%2Fmail%2Fu%2F0%2F",
            ),
        )
        assertEquals(
            "https://example.com/post/1",
            MetadataHeuristics.destinationUrl(
                "https://example.com/login?redirect_url=https%3A%2F%2Fexample.com%2Fpost%2F1",
            ),
        )
        assertEquals(
            "https://example.com/post/1",
            MetadataHeuristics.destinationUrl(
                "https://nid.naver.com/nidlogin.login?url=https%253A%252F%252Fexample.com%252Fpost%252F1",
            ),
        )
    }

    @Test
    fun destinationRestoreIgnoresNonWallsAndLoops() {
        // 벽이 아닌 주소의 `url=` 쿼리는 목적지가 아니다.
        assertNull(MetadataHeuristics.destinationUrl(storeUrl))
        assertNull(MetadataHeuristics.destinationUrl("https://example.com/watch?url=https%3A%2F%2Fexample.com%2F2"))
        // 목적지가 없거나, 상대 경로이거나, 다시 로그인 벽이면 복원하지 않는다.
        assertNull(MetadataHeuristics.destinationUrl("https://nid.naver.com/nidlogin.login"))
        assertNull(MetadataHeuristics.destinationUrl("https://nid.naver.com/nidlogin.login?url=%2Fmy%2Fpage"))
        assertNull(
            MetadataHeuristics.destinationUrl(
                "https://nid.naver.com/nidlogin.login?url=https%3A%2F%2Fnid.naver.com%2Fnidlogin.login%3Furl%3Dx",
            ),
        )
    }

    // ------------------------------------------------------------ 주소 교체·WebView 폴백

    @Test
    fun urlIsNotReplacedWithLoginWallButWithDestination() {
        assertNull(UrlCanonical.replacement(shortUrl, loginUrl, ""))
        assertNull(UrlCanonical.replacement(shortUrl, loginUrl, "NAVER 로그인"))
        // 목적지를 복원한 뒤에는 짧은 주소를 실제 상품 주소로 바꾼다(제목은 비어 있음).
        assertEquals(storeUrl, UrlCanonical.replacement(shortUrl, storeUrl, ""))
        // 그 주소에 오류 페이지만 왔다면 벽으로 보고 그대로 둔다.
        assertNull(UrlCanonical.replacement(shortUrl, storeUrl, errorPageTitle))

        assertTrue(UrlCanonical.isWall(loginUrl))
        assertFalse(UrlCanonical.isWall(storeUrl))
    }

    @Test
    fun browserFallbackRunsForWallsShellsAndStorePages() {
        assertTrue(MetadataHeuristics.needsBrowser(shortUrl, loginUrl, ""))
        assertTrue(MetadataHeuristics.needsBrowser(storeUrl, storeUrl, ""))
        assertTrue(MetadataHeuristics.needsBrowser(storeUrl, storeUrl, errorPageTitle))
        assertTrue(
            MetadataHeuristics.needsBrowser(
                "https://example.com/login",
                "https://example.com/login",
                "로그인",
            ),
        )
        assertFalse(
            MetadataHeuristics.needsBrowser(
                "https://example.com/post/1",
                "https://example.com/post/1",
                "논문 제목",
            ),
        )
    }

    // ------------------------------------------------------------ 기존 카드 재수집

    @Test
    fun rowsWithWallTitlesAreSelectedForReview() {
        val broken = Link(
            id = "1",
            url = shortUrl,
            date = "2026-12-15",
            timestamp = "2026-12-15 00:40",
            title = "NAVER 로그인",
            source = "기타",
            category = "기타",
            domain = "naver.me",
            imageUrl = "",
            imageTriedAt = 100L,
            fetchedAt = 100L,
        )
        assertFalse(FullReview.hasRealTitle(broken))
        assertTrue(FullReview.isIncomplete(broken))
        // 실패 표시가 남아 있으면 자동 검토에서는 빠진다(DB v13 이 되돌린 뒤에 다시 잡힌다).
        assertFalse(FullReview.needsWork(broken, includeFailed = false))
        assertTrue(FullReview.needsWork(broken, includeFailed = true))
        assertTrue(FullReview.needsWork(broken.copy(imageTriedAt = 0L, fetchedAt = 0L)))

        // 자동 검토 SQL 도 껍데기 제목을 후보로 본다(실패 표시가 없는 행만).
        val auto = FullReview.whereSql(includeFailed = false)
        assertTrue(auto.contains("LOWER(TRIM(title)) = 'naver 로그인'"))
        assertTrue(auto.contains("image_tried_at = 0"))
    }

    @Test
    fun migrationRefetchesWallRows() {
        val sql = SchemaUpgrade.wallTitleStatements("links").joinToString("\n")
        assertTrue(sql.contains("fetched_at = 0"))
        assertTrue(sql.contains("image_tried_at = 0"))
        assertTrue(sql.contains("'naver.me'"))
        assertTrue(sql.contains("'nid.naver.com'"))
        assertTrue(sql.contains("LOWER(TRIM(title)) = 'naver 로그인'"))
    }
}
