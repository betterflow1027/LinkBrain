package com.linkdeck.app.data

/**
 * 순수 로직 JVM 테스트 하네스.
 *
 * 안드로이드에 의존하지 않는 파일만 컴파일해 검증한다:
 *   data/MiniJson.kt, data/YouTubeParsing.kt, data/UrlUtils.kt,
 *   data/MetadataHeuristics.kt, data/TxtParser.kt, data/BackupJson.kt
 *
 * 실행: android-apps/linkdeck/tests/run-tests.sh
 */

private var passed = 0
private var failed = 0

private fun check(name: String, condition: Boolean, detail: String = "") {
    if (condition) {
        passed++
        println("PASS  $name")
    } else {
        failed++
        println("FAIL  $name ${if (detail.isNotBlank()) "→ $detail" else ""}")
    }
}

private fun eq(name: String, expected: Any?, actual: Any?) {
    check(name, expected == actual, "expected=$expected actual=$actual")
}

private const val HTML = """
<!doctype html><html><head><title>영상</title>
<script>var ytInitialPlayerResponse = {"videoDetails":{"videoId":"dQw4w9WgXcQ","title":"테스트 영상 {제목}","author":"테스트 채널"},"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[
{"baseUrl":"https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ\u0026lang=ko\u0026kind=asr","languageCode":"ko","kind":"asr","name":{"simpleText":"한국어(자동)"}},
{"baseUrl":"https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ\u0026lang=ko","languageCode":"ko","name":{"runs":[{"text":"한국어"}]}},
{"baseUrl":"https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ\u0026lang=en\u0026kind=asr","languageCode":"en","kind":"asr","name":{"simpleText":"English (auto)"}},
{"baseUrl":"https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ\u0026lang=ja","languageCode":"ja","name":{"simpleText":"日本語"}}
]}}}; var other = 1;</script></head><body></body></html>
"""

/** ytInitialPlayerResponse 없이 captionTracks 만 남은 HTML (정규식 폴백). */
private const val HTML_REGEX_ONLY = """
<html><script>window.x = {"captionTracks":[{"baseUrl":"https://yt/api?lang=en\u0026kind=asr","languageCode":"en","kind":"asr","name":{"simpleText":"English (auto)"}}]};</script></html>
"""

private const val TRACKS_JSON = """
{"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[
  {"baseUrl":"https://yt/a?lang=ko&kind=asr","languageCode":"ko","kind":"asr"},
  {"baseUrl":"https://yt/b?lang=en","languageCode":"en"}
]}}}
"""

private const val XML = """
<?xml version="1.0" encoding="utf-8" ?><transcript>
<text start="0.1" dur="2.2">안녕하세요 &amp; 반갑습니다</text>
<text start="2.3" dur="1.8"><00:00:02.300>이건 <font color="#ffffff">자막</font> 테스트예요.</text>
<text start="4.1" dur="1.0">  여러   칸도   하나로  </text>
</transcript>
"""

private const val JSON3 = """
{"wireMagic":"pb3","events":[
 {"tStartMs":0,"dDurationMs":1500,"segs":[{"utf8":"첫 번째 "},{"utf8":"줄"}]},
 {"tStartMs":1500,"dDurationMs":1500,"segs":[{"utf8":"두 번째 줄 &amp; 기호"}]},
 {"tStartMs":3000,"dDurationMs":0}
]}
"""

private const val BACKUP = """
{
  "app": "LinkDeck",
  "format": "linkdeck-backup",
  "version": 2,
  "exportedAt": "2026-12-09T14:00:00+0900",
  "count": 2,
  "items": [
    {
      "id": "ld-1",
      "url": "https://github.com/betterflow1027/LinkBrain",
      "title": "LinkBrain \"링크 보관함\"",
      "date": "2026-12-08",
      "timestamp": "2026-12-08 13:20",
      "source": "GitHub",
      "sourceLabel": "GitHub",
      "domain": "github.com",
      "category": "개발·오픈소스",
      "tags": ["Kotlin", "#Android"],
      "note": "첫 줄\n둘째 줄",
      "isFavorite": true,
      "isRead": true,
      "resolvedUrl": "",
      "description": "",
      "aiSummary": "[핵심]\n1. 링크 앱",
      "summaryKind": "youtube"
    },
    {
      "url": "https://youtu.be/dQw4w9WgXcQ",
      "title": "영상",
      "isFavorite": 1,
      "isRead": "true",
      "tags": []
    },
    { "url": "not-a-url", "title": "무시" },
    { "title": "url 없음" }
  ]
}
"""

fun main() {
    // ---------------------------------------------------------------- videoId
    eq("watch URL", "dQw4w9WgXcQ", YouTubeUrl.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    eq(
        "watch URL with list/t",
        "dQw4w9WgXcQ",
        YouTubeUrl.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123&t=42s"),
    )
    eq("shorts URL", "abcdefgh123", YouTubeUrl.videoId("https://youtube.com/shorts/abcdefgh123?feature=share"))
    eq("youtu.be URL", "dQw4w9WgXcQ", YouTubeUrl.videoId("https://youtu.be/dQw4w9WgXcQ?si=tracking"))
    eq("embed URL", "abcdefgh123", YouTubeUrl.videoId("https://www.youtube.com/embed/abcdefgh123"))
    eq("live URL", "abcdefgh123", YouTubeUrl.videoId("https://m.youtube.com/live/abcdefgh123?feature=share"))
    eq("music URL", "abcdefgh123", YouTubeUrl.videoId("https://music.youtube.com/watch?v=abcdefgh123"))
    check("playlist without v", YouTubeUrl.videoId("https://www.youtube.com/playlist?list=PL123") == null)
    check("non-youtube url", YouTubeUrl.videoId("https://github.com/betterflow1027/LinkBrain") == null)
    check("empty url", YouTubeUrl.videoId("") == null)
    check("invalid id chars", YouTubeUrl.videoId("https://youtu.be/not an id!") == null)
    eq(
        "space fallback",
        "dQw4w9WgXcQ",
        YouTubeUrl.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1 2"),
    )
    eq("watchUrl", "https://www.youtube.com/watch?v=dQw4w9WgXcQ", YouTubeUrl.watchUrl("dQw4w9WgXcQ"))
    check("isYouTube true", YouTubeUrl.isYouTube("https://youtu.be/dQw4w9WgXcQ"))
    check("isYouTube false", !YouTubeUrl.isYouTube("https://example.com/watch?v=dQw4w9WgXcQ"))

    // ---------------------------------------------------------------- player / caption tracks
    val json = YouTubePage.playerJson(HTML)
    check("playerJson extracted", json != null && json!!.startsWith("{") && json.endsWith("}"))
    check("playerJson balanced braces", json != null && json.count { it == '{' } == json.count { it == '}' })

    val info = YouTubePage.info(HTML)
    eq("video title", "테스트 영상 {제목}", info.title)
    eq("channel", "테스트 채널", info.channel)
    eq("track count", 4, info.tracks.size)
    eq("first track lang", "ko", info.tracks[0].lang)
    check("first track auto", info.tracks[0].auto)
    check("baseUrl unescaped", info.tracks[0].baseUrl.contains("&lang=ko") && !info.tracks[0].baseUrl.contains("\\u0026"))

    val picked = YouTubePage.pick(info.tracks)
    eq("pick korean manual first", "https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ&lang=ko", picked?.baseUrl)
    check("picked is manual", picked != null && !picked.auto)

    // 한국어 수동이 없으면 한국어 자동
    val onlyAuto = YouTubePage.tracksOf(MiniJson.parse(TRACKS_JSON))
    eq("tracksOf parsed", 2, onlyAuto.size)
    eq("pick korean asr", "https://yt/a?lang=ko&kind=asr", YouTubePage.pick(onlyAuto)?.baseUrl)

    // 영어만 있으면 영어
    val enOnly = listOf(
        CaptionTrack("https://yt/en-manual", "en", false),
        CaptionTrack("https://yt/ja", "ja", false),
    )
    eq("pick english manual", "https://yt/en-manual", YouTubePage.pick(enOnly)?.baseUrl)

    // 일본어만 → 아무 수동
    eq("pick any manual", "https://yt/ja", YouTubePage.pick(listOf(CaptionTrack("https://yt/ja", "ja", false)))?.baseUrl)
    check("pick empty", YouTubePage.pick(emptyList()) == null)

    // 정규식 폴백 (playerResponse 없음)
    val fallback = YouTubePage.info(HTML_REGEX_ONLY)
    eq("regex fallback tracks", 1, fallback.tracks.size)
    check("regex fallback asr", fallback.tracks.firstOrNull()?.auto == true)
    check("regex fallback url", fallback.tracks.firstOrNull()?.baseUrl?.contains("lang=en") == true)

    // 자막 주소 형식
    eq(
        "withFormat json3",
        "https://yt/api?lang=en&fmt=json3",
        YouTubePage.withFormat("https://yt/api?lang=en", "json3"),
    )
    eq(
        "withFormat replaces",
        "https://yt/api?fmt=json3",
        YouTubePage.withFormat("https://yt/api?fmt=srv1", "json3"),
    )
    eq(
        "withFormat adds ?",
        "https://yt/api?fmt=json3",
        YouTubePage.withFormat("https://yt/api", "json3"),
    )

    // ---------------------------------------------------------------- caption text
    val xmlText = CaptionText.parseXml(XML)
    eq(
        "xml text",
        "안녕하세요 & 반갑습니다 이건 자막 테스트예요. 여러 칸도 하나로",
        xmlText,
    )
    check("xml no tags", !xmlText.contains("<") && !xmlText.contains(">"))
    check("xml entity decoded", xmlText.contains("& 반갑습니다"))

    val jsonText = CaptionText.parse(JSON3)
    eq("json3 text", "첫 번째 줄 두 번째 줄 &amp; 기호", jsonText)

    eq("auto detect xml", xmlText, CaptionText.parse(XML))
    eq("auto detect json3", jsonText, CaptionText.parse(JSON3))

    eq("entities", "<a> & \"b\" 'c'", CaptionText.decodeEntities("&lt;a&gt; &amp; &quot;b&quot; &apos;c&apos;"))
    eq("numeric entity", "가", CaptionText.decodeEntities("&#44032;"))
    eq("hex entity", "가", CaptionText.decodeEntities("&#xAC00;"))

    val long = "가".repeat(500)
    eq("clip shorter kept", long, CaptionText.clip(long, 1000))
    check("clip cuts", CaptionText.clip(long, 100).length == 100)

    // ---------------------------------------------------------------- prompt / summary
    val user = YouTubePrompt.user("제목", "채널", "자막 내용")
    check("prompt has format", user.contains("[핵심]") && user.contains("[포인트]"))
    check("prompt has transcript", user.contains("자막 내용"))

    val summary = YouTubePrompt.clean(
        """
        ```text
        [핵심]
        1. 첫째 줄
        2. 둘째 줄
        [포인트]
        - 포인트 하나
        ```
        """.trimIndent(),
    )
    check("clean keeps format", summary.startsWith("[핵심]") && summary.contains("[포인트]"))
    check("clean strips fence", !summary.contains("```"))
    eq("preview one line", "첫째 줄 둘째 줄 - 포인트 하나", YouTubePrompt.preview(summary))

    // ---------------------------------------------------------------- JSON 백업 복원
    check("backup detected", BackupJson.looksLikeBackup(BACKUP))
    check("txt not backup", !BackupJson.looksLikeBackup("LinkDeck 링크 2건\n1. 제목\n   https://a.b"))
    check("plain json not backup", !BackupJson.looksLikeBackup("""{"name":"홍길동","items":[1,2]}"""))
    check("empty not backup", !BackupJson.looksLikeBackup(""))

    val restored = BackupJson.parse(BACKUP)
    eq("backup items", 2, restored?.size)
    val first = restored?.firstOrNull()
    eq("backup title quoted", "LinkBrain \"링크 보관함\"", first?.title)
    eq("backup category", "개발·오픈소스", first?.category)
    eq("backup tags", listOf("Kotlin", "Android"), first?.tags)
    eq("backup note newline", "첫 줄\n둘째 줄", first?.note)
    check("backup favorite", first?.isFavorite == true)
    check("backup read", first?.isRead == true)
    eq("backup aiSummary", "[핵심]\n1. 링크 앱", first?.aiSummary)
    eq("backup summaryKind", "youtube", first?.summaryKind)
    eq("backup timestamp", "2026-12-08 13:20", first?.timestamp)
    val second = restored?.getOrNull(1)
    check("backup numeric bool", second?.isFavorite == true && second?.isRead == true)
    eq("backup default source", "기타", second?.source)
    check("backup parse not-backup null", BackupJson.parse("{\"a\":1}") == null)

    // ---------------------------------------------------------------- URL 정리 (진짜 주소만 남기기)
    eq(
        "youtube si 제거",
        "https://youtube.com/watch?v=dQw4w9WgXcQ",
        UrlUtils.normalize("https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=AbCdEf123"),
    )
    eq(
        "youtube feature·si 제거, list 유지",
        "https://youtube.com/watch?v=dQw4w9WgXcQ&list=PL123",
        UrlUtils.normalize("https://m.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123&feature=share&si=x"),
    )
    eq(
        "youtu.be 공유 파라미터 제거",
        "https://youtu.be/dQw4w9WgXcQ",
        UrlUtils.normalize("https://youtu.be/dQw4w9WgXcQ?si=tracking&feature=share"),
    )
    eq("x s·t 제거", "https://x.com/jack/status/20", UrlUtils.normalize("https://x.com/jack/status/20?s=20&t=AbCd"))
    eq(
        "utm·fbclid 제거",
        "https://example.com/a",
        UrlUtils.normalize("https://example.com/a?utm_source=x&utm_medium=y&fbclid=z"),
    )
    eq(
        "igsh·mibextid 제거",
        "https://instagram.com/p/ABC",
        UrlUtils.normalize("https://www.instagram.com/p/ABC/?igsh=MXY1&mibextid=abc"),
    )
    eq(
        "네이버 블로그 모바일 주소 통일",
        "https://blog.naver.com/ss_yi/220033860848",
        UrlUtils.normalize("https://m.blog.naver.com/ss_yi/220033860848?trackingCode=blog_home"),
    )
    eq(
        "네이버 PostView 파라미터 정리",
        "https://blog.naver.com/PostView.naver?blogId=ss_yi&logNo=220033860848",
        UrlUtils.normalize("https://blog.naver.com/PostView.naver?blogId=ss_yi&logNo=220033860848&noTrackingCode=true"),
    )
    eq("검색어 s 는 남긴다", "https://example.com/?s=고양이", UrlUtils.normalize("https://www.example.com/?s=고양이"))
    eq("스킴·호스트 소문자", "https://example.com/post", UrlUtils.normalize("HTTPS://WWW.Example.com/post/)."))
    eq("추적만 남은 링크", "https://example.com/a", UrlUtils.normalize("https://example.com/a?utm_source=twitter"))
    eq("글번호·페이지 유지", "https://example.com/list?id=99&page=2", UrlUtils.normalize("https://example.com/list?id=99&page=2&utm_source=x"))
    eq(
        "네이버 검색어 유지",
        "https://search.naver.com/search.naver?where=news&query=한글",
        UrlUtils.normalize("https://search.naver.com/search.naver?where=news&query=한글&sm=tab_opt"),
    )
    eq("게시물 파라미터 a 유지", "https://example.com/view?a=1&b=2", UrlUtils.normalize("https://example.com/view?a=1&b=2"))
    eq("본문에서 URL만", "https://example.com/a", UrlUtils.findFirstUrl("이거 진짜 웃기다 ㅋㅋㅋ https://example.com/a"))
    eq("짧은 주소 표시", "youtube.com/watch?v=…&list=…", UrlUtils.prettyUrl("https://www.youtube.com/watch?v=x&list=y"))

    // ---------------------------------------------------------------- .txt 가져오기 (채팅 글을 제목으로 쓰지 않기)
    val kakao = """
        2026년 3월 23일 오후 11:30, 김도겸 : 이거 봐봐 완전 웃기다 ㅋㅋㅋ https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=abc
        2026년 3월 23일 오후 11:31, 나 : 진짜 웃기네 https://m.blog.naver.com/ss_yi/220033860848
        2026년 3월 23일 오후 11:32, 나 : 링크 없이 그냥 하는 말
    """.trimIndent()
    val kakaoParsed = TxtParser.parse(kakao, 0L)
    check("대화 형식 인식", kakaoParsed.conversationFormat)
    eq("대화 링크 수", 2, kakaoParsed.links.size)
    eq("채팅 글은 제목이 아님", "", kakaoParsed.links[0].title)
    eq("대화 URL 정리", "https://youtube.com/watch?v=dQw4w9WgXcQ", kakaoParsed.links[0].url)
    eq("대화 네이버 URL 정리", "https://blog.naver.com/ss_yi/220033860848", kakaoParsed.links[1].url)

    val plainList = """
        제목 하나 - https://example.com/a?utm_source=newsletter
        https://github.com/betterflow1027/LinkBrain
    """.trimIndent()
    val plainParsed = TxtParser.parse(plainList, 0L)
    check("일반 목록 형식", !plainParsed.conversationFormat)
    eq("일반 목록 링크 수", 2, plainParsed.links.size)
    eq("일반 목록 제목 유지", "제목 하나", plainParsed.links[0].title)
    eq("일반 목록 URL 정리", "https://example.com/a", plainParsed.links[0].url)
    eq("제목 없는 줄은 빈 제목", "", plainParsed.links[1].title)

    // ---------------------------------------------------------------- 제목 판정
    check("유튜브 껍데기 제목", MetadataHeuristics.isPlaceholderTitle("YouTube", "https://youtube.com/watch?v=x"))
    check("네이버 블로그 껍데기", MetadataHeuristics.isPlaceholderTitle("네이버 블로그", "https://blog.naver.com/a/1"))
    check("naver blog 껍데기", MetadataHeuristics.isPlaceholderTitle("naver blog", "https://blog.naver.com/a/1"))
    check("차단 페이지 껍데기", MetadataHeuristics.isPlaceholderTitle("Just a moment...", "https://a.b/c"))
    check("로그인 껍데기", MetadataHeuristics.isPlaceholderTitle("로그인", "https://instagram.com/p/x"))
    check("도메인 그대로", MetadataHeuristics.isPlaceholderTitle("github.com", "https://github.com/x/y"))
    check("두 글자 제목", MetadataHeuristics.isPlaceholderTitle("X", "https://x.com/jack"))
    check("진짜 제목은 통과", !MetadataHeuristics.isPlaceholderTitle("고양이가 밥을 먹는 이유", "https://a.b/c"))
    check("URL 같은 제목", MetadataHeuristics.isUrlLike("https://a.b/c"))
    check("대화 글 판정", MetadataHeuristics.isChatterLike("이거 봐봐 ㅋㅋ 카톡에서 보냈어"))

    check("처음 받은 제목 교체", MetadataHeuristics.shouldReplaceTitle("", 0L, "진짜 제목", "https://a.b/c"))
    check("대화 글 제목 교체", MetadataHeuristics.shouldReplaceTitle("이거 봐봐 ㅋㅋㅋ", 0L, "진짜 제목", "https://a.b/c"))
    check("껍데기 제목 교체", MetadataHeuristics.shouldReplaceTitle("YouTube", 123L, "진짜 제목", "https://youtube.com/watch?v=x"))
    check("이미 받은 제목은 유지", !MetadataHeuristics.shouldReplaceTitle("진짜 제목", 123L, "다른 제목", "https://a.b/c"))
    check("껍데기 새 제목 거부", !MetadataHeuristics.shouldReplaceTitle("", 0L, "Just a moment...", "https://a.b/c"))
    check("빈 새 제목 거부", !MetadataHeuristics.shouldReplaceTitle("", 0L, "", "https://a.b/c"))

    // ---------------------------------------------------------------- 사이트별 처리
    eq(
        "네이버 블로그는 모바일 주소로",
        "https://m.blog.naver.com/ss_yi/220033860848",
        MetadataHeuristics.fetchUrlFor("https://blog.naver.com/ss_yi/220033860848"),
    )
    eq(
        "네이버 PostView 는 모바일로",
        "https://m.blog.naver.com/PostView.naver?blogId=ss_yi&logNo=220033860848",
        MetadataHeuristics.fetchUrlFor("https://blog.naver.com/PostView.naver?blogId=ss_yi&logNo=220033860848&noTrackingCode=true"),
    )
    eq(
        "모바일 주소는 그대로",
        "https://m.blog.naver.com/ss_yi/1",
        MetadataHeuristics.fetchUrlFor("https://m.blog.naver.com/ss_yi/1"),
    )
    eq("다른 사이트는 그대로", "https://example.com/a", MetadataHeuristics.fetchUrlFor("https://example.com/a"))

    val ytOEmbed = MetadataHeuristics.oEmbed("https://youtu.be/dQw4w9WgXcQ")
    check(
        "유튜브 oEmbed 주소",
        ytOEmbed != null && ytOEmbed.kind == MetadataHeuristics.OEmbedKind.YOUTUBE &&
            ytOEmbed.endpoint ==
            "https://www.youtube.com/oembed?url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3DdQw4w9WgXcQ&format=json",
    )
    check(
        "X oEmbed 주소",
        MetadataHeuristics.oEmbed("https://x.com/jack/status/20")?.kind == MetadataHeuristics.OEmbedKind.X,
    )
    check("일반 사이트는 oEmbed 없음", MetadataHeuristics.oEmbed("https://example.com/a") == null)
    check("X 상태 아닌 링크는 oEmbed 없음", MetadataHeuristics.oEmbed("https://x.com/jack") == null)

    val ytJson = """{"title":"Rick Astley - Never Gonna Give You Up","author_name":"Rick Astley"}"""
    eq(
        "유튜브 oEmbed 제목",
        "Rick Astley - Never Gonna Give You Up",
        MetadataHeuristics.parseOEmbed(ytJson, MetadataHeuristics.OEmbedKind.YOUTUBE)?.first,
    )
    val xJson = """{"author_name":"jack","html":"\u003Cblockquote class=\"twitter-tweet\"\u003E\u003Cp lang=\"en\" dir=\"ltr\"\u003Ejust setting up my twttr\u003C/p\u003E&mdash; jack (@jack) \u003Ca href=\"https://x.com/jack/status/20\"\u003EMarch 21, 2006\u003C/a\u003E\u003C/blockquote\u003E"}"""
    eq(
        "X oEmbed 본문",
        "just setting up my twttr",
        MetadataHeuristics.parseOEmbed(xJson, MetadataHeuristics.OEmbedKind.X)?.first,
    )
    eq(
        "X 문서 제목에서 본문",
        "just setting up my twttr",
        MetadataHeuristics.xTextFromDocumentTitle("jack on X: \"just setting up my twttr\" / X"),
    )
    eq("X 문서 제목 형식 다르면 빈 값", "", MetadataHeuristics.xTextFromDocumentTitle("X"))

    check("share.google 감지", MetadataHeuristics.isRedirectWrapper("https://share.google/abc"))
    check("t.co 감지", MetadataHeuristics.isRedirectWrapper("https://t.co/abc"))
    check("일반 주소는 아님", !MetadataHeuristics.isRedirectWrapper("https://example.com/a"))

    val headHtml = "<html><head><title>t</title></head><body><p>본문</p></body></html>"
    val headBytes = headHtml.toByteArray()
    val headEnd = MetadataHeuristics.findHeadEnd(headBytes)
    eq("head 끝 위치", "<html><head><title>t</title></head>", String(headBytes.copyOfRange(0, headEnd)))
    val upperHead = "<HTML><HEAD><TITLE>t</TITLE></HEAD><BODY>x</BODY></HTML>".toByteArray()
    check("대문자 head 도 찾음", MetadataHeuristics.findHeadEnd(upperHead) > 0)
    check("head 없으면 -1", MetadataHeuristics.findHeadEnd("<title>t</title>".toByteArray()) == -1)

    // ---------------------------------------------------------------- 공유 제목 정리
    eq("카톡 대화 제목 버림", "", UrlUtils.sanitizeSharedTitle("이거 봐봐 ㅋㅋㅋ 카톡에서 보냈어", "https://example.com/a"))
    eq("여러 줄 제목 버림", "", UrlUtils.sanitizeSharedTitle("첫 줄\n둘째 줄", "https://example.com/a"))
    eq("주소만인 제목 버림", "", UrlUtils.sanitizeSharedTitle("youtu.be", "https://youtu.be/x"))
    eq("사이트 이름 제목 버림", "", UrlUtils.sanitizeSharedTitle("YouTube", "https://youtu.be/x"))
    eq("정상 제목 유지", "고양이 키우기", UrlUtils.sanitizeSharedTitle("고양이 키우기", "https://example.com/a"))
    eq("URL 든 제목 버림", "", UrlUtils.sanitizeSharedTitle("https://example.com/a 공유", "https://example.com/a"))

    println()
    println("결과: 통과 $passed · 실패 $failed")
    if (failed > 0) kotlin.system.exitProcess(1)
}
