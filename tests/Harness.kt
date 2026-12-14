package com.linkdeck.app.data

/**
 * 순수 로직 JVM 테스트 하네스.
 *
 * 안드로이드에 의존하지 않는 파일만 컴파일해 검증한다:
 *   data/MiniJson.kt, data/YouTubeParsing.kt, data/UrlUtils.kt,
 *   data/MetadataHeuristics.kt, data/TxtParser.kt, data/BackupJson.kt,
 *   data/UrlMigration.kt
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

/** 유튜브 재생목록 RSS 한 장 (영상 3개 + videoId 없는 항목 하나). */
private const val PLAYLIST_FEED = """
<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns="http://www.w3.org/2005/Atom" xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
  <link rel="self" href="https://www.youtube.com/feeds/videos.xml?playlist_id=PLabc123DEF456ghi789"/>
  <id>yt:playlist:PLabc123DEF456ghi789</id>
  <yt:playlistId>PLabc123DEF456ghi789</yt:playlistId>
  <title>관심 채널 모음</title>
  <published>2026-01-01T00:00:00+00:00</published>
  <entry>
    <id>yt:video:dQw4w9WgXcQ</id>
    <yt:videoId>dQw4w9WgXcQ</yt:videoId>
    <yt:channelId>UCtest</yt:channelId>
    <title>반도체 &amp; AI 전망 (2026년)</title>
    <link rel="alternate" href="https://www.youtube.com/watch?v=dQw4w9WgXcQ"/>
    <author>
      <name>테스트 채널</name>
      <uri>https://www.youtube.com/channel/UCtest</uri>
    </author>
    <published>2026-12-01T09:12:33+00:00</published>
    <updated>2026-12-02T00:00:00+00:00</updated>
    <media:group>
      <media:title>미디어 제목</media:title>
      <media:thumbnail url="https://i1.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg" width="480" height="360"/>
      <media:description>설명입니다</media:description>
    </media:group>
  </entry>
  <entry>
    <id>yt:video:zzzzzzzzzzz</id>
    <yt:videoId>zzzzzzzzzzz</yt:videoId>
    <title><![CDATA[두 번째 영상 #2]]></title>
    <link rel="alternate" href="https://www.youtube.com/watch?v=zzzzzzzzzzz"/>
    <author><name>테스트 채널</name></author>
    <published>2026-11-30T05:00:00+00:00</published>
    <media:group><media:title>다른 미디어 제목</media:title></media:group>
  </entry>
  <entry>
    <id>yt:video:abcdefgh123</id>
    <yt:videoId>abcdefgh123</yt:videoId>
    <title>세 번째 &quot;영상&quot;</title>
    <link href="https://www.youtube.com/watch?v=abcdefgh123" rel="alternate"/>
    <author><name>다른 채널</name></author>
    <published>2026-11-29T22:00:00+00:00</published>
  </entry>
  <entry>
    <id>yt:video:broken</id>
    <title>videoId 없는 항목</title>
  </entry>
</feed>
"""

/** 영상이 하나도 없는 재생목록. */
private const val EMPTY_PLAYLIST_FEED = """
<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns="http://www.w3.org/2005/Atom" xmlns:yt="http://www.youtube.com/xml/schemas/2015">
  <title>빈 재생목록</title>
  <entryCount>0</entryCount>
</feed>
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
    eq("빈 경로는 슬래시 없이", "https://example.com", UrlUtils.normalize("https://example.com/"))
    eq("추적만 있던 빈 경로도 한 주소로", "https://example.com", UrlUtils.normalize("https://www.example.com/?utm_source=x"))
    eq("끝 슬래시 제거", "https://example.com/a", UrlUtils.normalize("https://example.com/a/"))
    eq("경로에 붙은 해시 제거", "https://example.com/a?page=2", UrlUtils.normalize("https://example.com/a?page=2&utm_source=x#comments"))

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
        MetadataHeuristics.parseOEmbed(ytJson, MetadataHeuristics.OEmbedKind.YOUTUBE)?.title,
    )
    val xJson = """{"author_name":"jack","html":"\u003Cblockquote class=\"twitter-tweet\"\u003E\u003Cp lang=\"en\" dir=\"ltr\"\u003Ejust setting up my twttr\u003C/p\u003E&mdash; jack (@jack) \u003Ca href=\"https://x.com/jack/status/20\"\u003EMarch 21, 2006\u003C/a\u003E\u003C/blockquote\u003E"}"""
    eq(
        "X oEmbed 본문",
        "just setting up my twttr",
        MetadataHeuristics.parseOEmbed(xJson, MetadataHeuristics.OEmbedKind.X)?.title,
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

    // ---------------------------------------------------------------- 기존 링크 주소 정리·중복 병합 (DB v6)
    // 한 행만 정리: 추적 파라미터·www 를 떼고 도메인도 다시 계산한다.
    val messyRows = listOf(
        UrlMigration.Row(
            id = "ld-youtube",
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=AbCdEf123",
            title = "영상 제목",
            domain = "www.youtube.com",
            timestamp = "2026-12-01 10:00",
            date = "2026-12-01",
            fetchedAt = 123L,
            createdAt = 1_000L,
        ),
        UrlMigration.Row(
            id = "ld-blog",
            url = "https://m.blog.naver.com/ss_yi/220033860848?trackingCode=blog_home#post",
            domain = "m.blog.naver.com",
            timestamp = "2026-12-02 11:00",
            date = "2026-12-02",
        ),
        UrlMigration.Row(
            id = "ld-ig",
            url = "https://www.instagram.com/p/ABC/?igsh=MXY1&mibextid=abc",
            domain = "www.instagram.com",
            timestamp = "2026-12-03 12:00",
            date = "2026-12-03",
        ),
        UrlMigration.Row(
            id = "ld-utm",
            url = "https://example.com/a?utm_source=x&fbclid=z#top",
            domain = "example.com",
            timestamp = "2026-12-04 13:00",
            date = "2026-12-04",
        ),
    )
    val cleaned = UrlMigration.plan(messyRows)
    eq("기존 행 4건 모두 정리", 4, cleaned.changes.size)
    eq("기존 행 중복 없음", 0, cleaned.deletedRows)
    val cleanedById = cleaned.changes.associateBy { it.id }
    eq(
        "기존 유튜브 주소 정리",
        "https://youtube.com/watch?v=dQw4w9WgXcQ",
        cleanedById["ld-youtube"]?.url,
    )
    eq("기존 유튜브 도메인 다시", "youtube.com", cleanedById["ld-youtube"]?.domain)
    eq(
        "기존 네이버 모바일·해시 정리",
        "https://blog.naver.com/ss_yi/220033860848",
        cleanedById["ld-blog"]?.url,
    )
    eq(
        "기존 인스타그램 추적값 정리",
        "https://instagram.com/p/ABC",
        cleanedById["ld-ig"]?.url,
    )
    eq("기존 utm·해시 정리", "https://example.com/a", cleanedById["ld-utm"]?.url)
    check("제목은 건드리지 않음", cleanedById["ld-youtube"]?.title == "영상 제목")
    check("이미 깨끗한 주소는 그대로", UrlMigration.plan(listOf(
        UrlMigration.Row(
            id = "ld-clean-one",
            url = "https://github.com/betterflow1027/LinkBrain",
            title = "LinkBrain",
            domain = "github.com",
            timestamp = "2026-12-08 13:20",
            date = "2026-12-08",
            fetchedAt = 5L,
        ),
    )).isEmpty)
    check("주소 없는 행은 건드리지 않음", UrlMigration.plan(listOf(UrlMigration.Row(id = "ld-empty", url = "  "))).isEmpty)

    // 중복 병합: 깨끗한 주소 + 추적값 붙은 주소 → 한 행
    val cleanRow = UrlMigration.Row(
        id = "ld-clean",
        url = "https://example.com/post",
        domain = "example.com",
        timestamp = "2026-12-02 09:00",
        date = "2026-12-02",
        createdAt = 2_000L,
    )
    val richRow = UrlMigration.Row(
        id = "ld-rich",
        url = "https://www.example.com/post/?utm_source=twitter&fbclid=abc",
        title = "고양이가 밥을 먹는 이유",
        category = "아티클·블로그",
        domain = "www.example.com",
        tags = listOf("고양이", "반려동물"),
        note = "나중에 읽기",
        isFavorite = true,
        isRead = true,
        resolvedUrl = "https://example.com/post?utm_source=twitter",
        description = "고양이 식사 습관 설명",
        fetchedAt = 900L,
        aiSummary = "고양이 식사 습관",
        aiAt = 500L,
        summaryKind = "ai",
        timestamp = "2026-12-01 08:00",
        date = "2026-12-01",
        createdAt = 1_000L,
    )
    val mergedPlan = UrlMigration.plan(listOf(cleanRow, richRow))
    eq("중복은 한 묶음", 1, mergedPlan.changes.size)
    eq("중복 1행 삭제", 1, mergedPlan.deletedRows)
    val merged = mergedPlan.changes.first()
    eq("정보 많은 행이 남는다", "ld-rich", merged.id)
    eq("합쳐져 지울 행", listOf("ld-clean"), merged.deleteIds)
    eq("합쳐진 주소", "https://example.com/post", merged.url)
    eq("합쳐진 태그", listOf("고양이", "반려동물"), merged.tags)
    eq("메모 유지", "나중에 읽기", merged.note)
    check("즐겨찾기 유지", merged.isFavorite)
    check("읽음 유지", merged.isRead)
    eq("AI 요약 유지", "고양이 식사 습관", merged.aiSummary)
    eq("요약 종류 유지", "ai", merged.summaryKind)
    eq("요약 시각 유지", 500L, merged.aiAt)
    eq("카테고리 유지", "아티클·블로그", merged.category)
    eq("설명 유지", "고양이 식사 습관 설명", merged.description)
    check("졌던 행의 title 은 살아남는다", merged.title == "고양이가 밥을 먹는 이유")
    eq("가장 먼저 저장된 시각 유지", "2026-12-01 08:00", merged.timestamp)
    eq("date 도 시각에 맞춤", "2026-12-01", merged.date)
    eq("주소와 같아진 resolved_url 은 비움", "", merged.resolvedUrl)
    eq("합쳐진 뒤 도메인", "example.com", merged.domain)

    // 적용 결과(지우기 → 임시 주소 → 최종 값)를 흉내 내 UNIQUE(url) 이 지켜지는지 확인한다.
    val appliedMerged = applyMigration(listOf(cleanRow, richRow), mergedPlan)
    eq("병합 후 행 수", 1, appliedMerged.size)
    eq("병합 후 주소", "https://example.com/post", appliedMerged.first().url)
    check("같은 계산 두 번은 빈 계획", UrlMigration.plan(appliedMerged).isEmpty)
    check("정리 후 목록 주소 중복 없음", appliedMerged.map { it.url }.toSet().size == appliedMerged.size)

    // 세 행이 한 주소로 모이는 경우
    val triple = listOf(
        UrlMigration.Row(id = "ld-1", url = "https://example.com/a?utm_source=x", timestamp = "2026-12-03 10:00", date = "2026-12-03", createdAt = 3_000L),
        UrlMigration.Row(id = "ld-2", url = "https://www.example.com/a", timestamp = "2026-12-01 10:00", date = "2026-12-01", createdAt = 1_000L),
        UrlMigration.Row(id = "ld-3", url = "https://example.com/a#hash", timestamp = "2026-12-02 10:00", date = "2026-12-02", createdAt = 2_000L),
    )
    val triplePlan = UrlMigration.plan(triple)
    eq("세 행이 한 묶음", 1, triplePlan.changes.size)
    eq("세 행 중 2행 병합", 2, triplePlan.deletedRows)
    eq("먼저 저장된 행이 남는다", "ld-2", triplePlan.changes.first().id)
    eq("세 행의 가장 이른 시각", "2026-12-01 10:00", triplePlan.changes.first().timestamp)
    val appliedTriple = applyMigration(triple, triplePlan)
    eq("세 행 → 한 행", 1, appliedTriple.size)
    check("세 행 정리도 두 번은 빈 계획", UrlMigration.plan(appliedTriple).isEmpty)

    // 같은 주소 문자열이 두 번 들어 있는 경우(백업 복원 등)도 안전하게
    val sameUrl = listOf(
        UrlMigration.Row(id = "ld-s1", url = "https://example.com/same", timestamp = "2026-12-05 10:00", date = "2026-12-05"),
        UrlMigration.Row(id = "ld-s2", url = "https://example.com/same", tags = listOf("보관"), timestamp = "2026-12-06 10:00", date = "2026-12-06"),
    )
    val samePlan = UrlMigration.plan(sameUrl)
    eq("같은 주소도 한 묶음", 1, samePlan.changes.size)
    eq("같은 주소 중복 삭제", 1, samePlan.deletedRows)
    eq("태그 가져옴", listOf("보관"), samePlan.changes.first().tags)

    // 메모가 서로 다르면 둘 다 남긴다.
    val notesPlan = UrlMigration.plan(
        listOf(
            UrlMigration.Row(id = "ld-n1", url = "https://x.com/jack/status/20", note = "첫 메모", timestamp = "2026-12-01 10:00", date = "2026-12-01"),
            UrlMigration.Row(id = "ld-n2", url = "https://x.com/jack/status/20?s=20&t=AbCd", note = "둘째 메모", isFavorite = true, timestamp = "2026-12-02 10:00", date = "2026-12-02"),
        ),
    ).changes.first()
    eq("서로 다른 메모는 이어 붙임", "둘째 메모\n\n첫 메모", notesPlan.note)
    eq("X 공유 파라미터 정리", "https://x.com/jack/status/20", notesPlan.url)

    // 껍데기 제목은 대표 행이어도 진짜 제목에게 자리를 내준다.
    val titlePlan = UrlMigration.plan(
        listOf(
            UrlMigration.Row(id = "ld-good", url = "https://youtube.com/watch?v=abcdefgh123", title = "진짜 영상 제목", timestamp = "2026-12-01 10:00", date = "2026-12-01", fetchedAt = 100L, createdAt = 9_000L),
            UrlMigration.Row(id = "ld-shell", url = "https://www.youtube.com/watch?v=abcdefgh123&si=x", title = "YouTube", isFavorite = true, timestamp = "2026-12-02 10:00", date = "2026-12-02", createdAt = 8_000L),
        ),
    ).changes.first()
    eq("껍데기 제목 대신 진짜 제목", "진짜 영상 제목", titlePlan.title)
    check("껍데기 행이 남아도 제목은 진짜로", titlePlan.id == "ld-shell")

    // resolved_url 만 정리되는 경우(단축 주소→최종 주소)
    val redirectRow = UrlMigration.Row(
        id = "ld-bitly",
        url = "https://bit.ly/abc",
        domain = "bit.ly",
        resolvedUrl = "https://www.example.com/post/?utm_source=share",
        timestamp = "2026-12-01 10:00",
        date = "2026-12-01",
    )
    val redirect = UrlMigration.plan(listOf(redirectRow)).changes.first()
    eq("resolved_url 도 정리", "https://example.com/post", redirect.resolvedUrl)
    eq("도메인은 최종 주소 기준", "example.com", redirect.domain)
    eq("url 은 그대로", "https://bit.ly/abc", redirect.url)

    // 대소문자만 다른 태그는 하나로
    val tagPlan = UrlMigration.plan(
        listOf(
            UrlMigration.Row(id = "ld-t1", url = "https://a.b/1", tags = listOf("Kotlin", "Android"), timestamp = "2026-12-01 10:00", date = "2026-12-01"),
            UrlMigration.Row(id = "ld-t2", url = "https://a.b/1?utm_source=x", tags = listOf("kotlin", "서버"), timestamp = "2026-12-02 10:00", date = "2026-12-02"),
        ),
    ).changes.first()
    eq("태그는 대소문자 무시하고 합침", listOf("Kotlin", "Android", "서버"), tagPlan.tags)

    // 대표 행 고르기: 즐겨찾기 > 메모/요약/읽음 > 제목
    val prefPlan = UrlMigration.plan(
        listOf(
            UrlMigration.Row(id = "ld-plain", url = "https://example.com/p", title = "진짜 글 제목", timestamp = "2026-12-01 10:00", date = "2026-12-01", createdAt = 1L),
            UrlMigration.Row(id = "ld-fav", url = "https://example.com/p?utm_source=x", isFavorite = true, timestamp = "2026-12-02 10:00", date = "2026-12-02", createdAt = 2L),
        ),
    ).changes.first()
    eq("즐겨찾기 행이 남는다", "ld-fav", prefPlan.id)
    eq("남은 행이 비어도 제목은 가져옴", "진짜 글 제목", prefPlan.title)

    // 실제 DB 의 세 단계(지우기 → 임시 주소 → 최종 값)를 거치며 UNIQUE(url) 이 깨지지 않는지.
    val mixed = messyRows + listOf(
        UrlMigration.Row(
            id = "ld-dup-of-youtube",
            url = "https://youtube.com/watch?v=dQw4w9WgXcQ&feature=share",
            title = "",
            note = "영상 메모",
            isRead = true,
            timestamp = "2026-12-05 10:00",
            date = "2026-12-05",
            createdAt = 500L,
        ),
    )
    val mixedPlan = UrlMigration.plan(mixed)
    val appliedMixed = applyMigration(mixed, mixedPlan)
    eq("정리 후 행 수(중복 1건 병합)", mixed.size - 1, appliedMixed.size)
    eq("정리 후 주소 중복 없음", appliedMixed.size, appliedMixed.map { it.url }.toSet().size)
    check("정리된 뒤 다시 계산하면 빈 계획", UrlMigration.plan(appliedMixed).isEmpty)
    val mergedYoutube = appliedMixed.firstOrNull { it.title == "영상 제목" }
    check("병합 후에도 유튜브 행 하나", mergedYoutube != null)
    eq("병합된 주소", "https://youtube.com/watch?v=dQw4w9WgXcQ", mergedYoutube?.url)
    eq("병합된 메모", "영상 메모", mergedYoutube?.note)
    check("병합된 읽음", mergedYoutube?.isRead == true)

    // ---------------------------------------------------------------- 대표 이미지 (og:image)
    val imageHtml = """
        <html><head>
          <meta name="twitter:image" content="https://cdn.example.com/twitter.jpg">
          <meta property="og:image" content="https://cdn.example.com/og.jpg">
        </head><body></body></html>
    """
    eq("og:image 우선", "https://cdn.example.com/og.jpg", MetadataHeuristics.extractImageUrl(imageHtml, "https://example.com/post"))
    eq(
        "og:image:secure_url 최우선",
        "https://secure.example.com/s.jpg",
        MetadataHeuristics.extractImageUrl(
            """<meta property="og:image" content="https://cdn.example.com/og.jpg"><meta property="og:image:secure_url" content="https://secure.example.com/s.jpg">""",
            "https://example.com/",
        ),
    )
    eq(
        "twitter:image 만 있을 때",
        "https://cdn.example.com/twitter.jpg",
        MetadataHeuristics.extractImageUrl(
            """<meta name="twitter:image" content="https://cdn.example.com/twitter.jpg">""",
            "https://example.com/",
        ),
    )
    eq(
        "속성 순서가 뒤집혀도 찾음",
        "https://cdn.example.com/d.jpg",
        MetadataHeuristics.extractImageUrl(
            """<meta content="https://cdn.example.com/d.jpg" property="og:image">""",
            "https://example.com/",
        ),
    )
    eq(
        "상대 경로는 base 기준 절대 주소로",
        "https://example.com/images/a.jpg",
        MetadataHeuristics.extractImageUrl("""<meta property="og:image" content="/images/a.jpg">""", "https://example.com/post/1"),
    )
    eq(
        "폴더 상대 경로",
        "https://example.com/blog/img/a.jpg",
        MetadataHeuristics.extractImageUrl("""<meta property="og:image" content="img/a.jpg">""", "https://example.com/blog/post"),
    )
    eq(
        "프로토콜 상대 주소",
        "https://cdn.example.com/p.jpg",
        MetadataHeuristics.extractImageUrl("""<meta property="og:image" content="//cdn.example.com/p.jpg">""", "https://example.com/"),
    )
    eq(
        "&amp; 는 & 로",
        "https://img.example.com/a.jpg?w=600&h=400",
        MetadataHeuristics.extractImageUrl(
            """<meta property="og:image" content="https://img.example.com/a.jpg?w=600&amp;h=400">""",
            "https://example.com/",
        ),
    )
    eq(
        "link rel=image_src",
        "https://cdn.example.com/link.jpg",
        MetadataHeuristics.extractImageUrl(
            """<link rel="image_src" href="https://cdn.example.com/link.jpg">""",
            "https://example.com/",
        ),
    )
    eq(
        "data: 이미지는 버림",
        "",
        MetadataHeuristics.extractImageUrl("""<meta property="og:image" content="data:image/png;base64,AAA">""", "https://example.com/"),
    )
    eq(
        "svg 는 버림(BitmapFactory 가 못 읽음)",
        "",
        MetadataHeuristics.extractImageUrl("""<meta property="og:image" content="https://example.com/logo.svg">""", "https://example.com/"),
    )
    eq(
        "data: 다음 후보로 넘어감",
        "https://cdn.example.com/ok.jpg",
        MetadataHeuristics.extractImageUrl(
            """<meta property="og:image" content="data:image/gif;base64,AAA"><meta name="twitter:image" content="https://cdn.example.com/ok.jpg">""",
            "https://example.com/",
        ),
    )
    eq("이미지 없음", "", MetadataHeuristics.extractImageUrl("<html><head><title>t</title></head></html>", "https://example.com/"))
    eq("빈 HTML", "", MetadataHeuristics.extractImageUrl("", "https://example.com/"))

    // 유튜브 썸네일
    eq(
        "유튜브 watch 썸네일",
        "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        MetadataHeuristics.youtubeThumbnail("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
    )
    eq(
        "youtu.be 썸네일",
        "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        MetadataHeuristics.youtubeThumbnail("https://youtu.be/dQw4w9WgXcQ?si=x"),
    )
    eq("유튜브 아님", "", MetadataHeuristics.youtubeThumbnail("https://example.com/watch?v=dQw4w9WgXcQ"))

    // oEmbed thumbnail_url
    val ytThumbOEmbed = MetadataHeuristics.parseOEmbed(
        """{"title":"영상 제목","thumbnail_url":"https://i.ytimg.com/vi/abc/hqdefault.jpg"}""",
        MetadataHeuristics.OEmbedKind.YOUTUBE,
    )
    eq("oEmbed 제목", "영상 제목", ytThumbOEmbed?.title)
    eq("oEmbed 썸네일", "https://i.ytimg.com/vi/abc/hqdefault.jpg", ytThumbOEmbed?.imageUrl)
    val xOEmbed = MetadataHeuristics.parseOEmbed(
        """{"html":"<blockquote><p>트윗 본문 &mdash; 누군가</p></blockquote>"}""",
        MetadataHeuristics.OEmbedKind.X,
    )
    eq("oEmbed X 본문", "트윗 본문", xOEmbed?.title)
    check("oEmbed X 이미지 없음", xOEmbed?.imageUrl == "")

    // ---------------------------------------------------------------- DB v7 (image_url)
    val missingImage = SchemaUpgrade.imageColumnStatements(listOf("id", "url", "title"))
    eq("v7: 컬럼이 없으면 두 문장", 2, missingImage.size)
    eq(
        "v7: image_url ALTER 문",
        "ALTER TABLE links ADD COLUMN image_url TEXT NOT NULL DEFAULT ''",
        missingImage.firstOrNull(),
    )
    eq(
        "v7: image_tried_at ALTER 문",
        "ALTER TABLE links ADD COLUMN image_tried_at INTEGER NOT NULL DEFAULT 0",
        missingImage.getOrNull(1),
    )
    check(
        "v7: 이미 있으면 아무것도 안 함",
        SchemaUpgrade.imageColumnStatements(listOf("id", "url", "image_url", "image_tried_at")).isEmpty(),
    )
    check(
        "v7: 대소문자만 달라도 있음으로 봄",
        SchemaUpgrade.imageColumnStatements(listOf("IMAGE_URL", "Image_Tried_At")).isEmpty(),
    )
    check(
        "v7: 일부만 있으면 없는 것만 더함",
        SchemaUpgrade.imageColumnStatements(listOf("id", "image_url")).singleOrNull()
            ?.startsWith("ALTER TABLE links ADD COLUMN image_tried_at") == true,
    )
    check(
        "v7: 두 번 적용해도 안전",
        SchemaUpgrade.imageColumnStatements(listOf("id", "image_url", "image_tried_at")).isEmpty(),
    )

    // 백업에 imageUrl 이 실려도 읽는다
    val imageBackup = """
        {"app":"LinkDeck","format":"linkdeck-backup","version":2,"count":1,"items":[
          {"url":"https://example.com/a","title":"A","imageUrl":"https://cdn.example.com/a.jpg"}
        ]}
    """
    eq("백업 imageUrl 파싱", "https://cdn.example.com/a.jpg", BackupJson.parse(imageBackup)?.firstOrNull()?.imageUrl)
    // ---------------------------------------------------------------- 재생목록 주소 → ID
    val plId = "PLabc123DEF456ghi789"
    eq("재생목록 주소", plId, YouTubePlaylist.playlistId("https://www.youtube.com/playlist?list=$plId"))
    eq(
        "watch 주소의 list",
        plId,
        YouTubePlaylist.playlistId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=$plId&index=3"),
    )
    eq(
        "모바일 watch 주소",
        plId,
        YouTubePlaylist.playlistId("https://m.youtube.com/watch?v=dQw4w9WgXcQ&list=$plId"),
    )
    eq(
        "music.youtube 앨범",
        "OLAK5uy_kAbCdEfGhIjKlMnOpQr",
        YouTubePlaylist.playlistId("https://music.youtube.com/playlist?list=OLAK5uy_kAbCdEfGhIjKlMnOpQr"),
    )
    eq(
        "youtu.be + list",
        plId,
        YouTubePlaylist.playlistId("https://youtu.be/dQw4w9WgXcQ?list=$plId&si=tracking"),
    )
    eq("ID 그대로", plId, YouTubePlaylist.playlistId("  $plId  "))
    eq("채널 업로드 목록(UU)", "UUabc123DEF456ghi789", YouTubePlaylist.playlistId("UUabc123DEF456ghi789"))
    eq(
        "HTML 로 온 &amp;list",
        plId,
        YouTubePlaylist.playlistId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&amp;list=$plId"),
    )
    eq(
        "문장 속 주소",
        plId,
        YouTubePlaylist.playlistId("이 재생목록 봐: https://www.youtube.com/playlist?list=$plId 좋아"),
    )
    eq("list 없으면 null", null, YouTubePlaylist.playlistId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    eq("재생목록 아닌 주소", null, YouTubePlaylist.playlistId("https://www.youtube.com/@channel"))
    eq("아무 글", null, YouTubePlaylist.playlistId("안녕하세요"))
    eq("빈 값", null, YouTubePlaylist.playlistId("   "))
    eq("짧은 ID", null, YouTubePlaylist.playlistId("PL12"))
    eq(
        "피드 주소",
        "https://www.youtube.com/feeds/videos.xml?playlist_id=$plId",
        YouTubePlaylist.feedUrl(plId),
    )
    eq(
        "재생목록 페이지 주소",
        "https://www.youtube.com/playlist?list=$plId",
        YouTubePlaylist.pageUrl(plId),
    )

    // ---------------------------------------------------------------- 재생목록 RSS 해석
    val feed = PlaylistRss.parse(PLAYLIST_FEED)
    check("RSS: 피드를 읽는다", feed != null)
    eq("RSS: 재생목록 제목", "관심 채널 모음", feed?.title)
    eq("RSS: 영상 수", 3, feed?.videos?.size)
    eq("RSS: 첫 영상 ID", "dQw4w9WgXcQ", feed?.videos?.get(0)?.videoId)
    eq("RSS: 한국어 제목", "반도체 & AI 전망 (2026년)", feed?.videos?.get(0)?.title)
    eq("RSS: 채널 이름", "테스트 채널", feed?.videos?.get(0)?.channel)
    eq("RSS: 발행 시각 원문", "2026-12-01T09:12:33+00:00", feed?.videos?.get(0)?.published)
    eq(
        "RSS: 썸네일",
        "https://i1.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        feed?.videos?.get(0)?.thumbnail,
    )
    eq(
        "RSS: 영상 주소",
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        feed?.videos?.get(0)?.url,
    )
    eq(
        "RSS: 썸네일 없으면 hqdefault",
        "https://img.youtube.com/vi/zzzzzzzzzzz/hqdefault.jpg",
        feed?.videos?.get(1)?.thumbnail,
    )
    eq("RSS: CDATA 제목", "두 번째 영상 #2", feed?.videos?.get(1)?.title)
    eq("RSS: media:title 이 아니라 entry title", "두 번째 영상 #2", feed?.videos?.get(1)?.title)
    eq("RSS: videoId 없는 entry 는 건너뜀", "abcdefgh123", feed?.videos?.get(2)?.videoId)
    eq("RSS: 순서 유지", 3, feed?.videos?.size)
    eq("RSS: HTML 은 피드가 아님", null, PlaylistRss.parse("<html><body>404</body></html>"))
    eq("RSS: 빈 본문", null, PlaylistRss.parse("  "))
    val emptyFeed = PlaylistRss.parse(EMPTY_PLAYLIST_FEED)
    eq("RSS: 영상 없는 재생목록 제목", "빈 재생목록", emptyFeed?.title)
    eq("RSS: 영상 없는 재생목록 개수", 0, emptyFeed?.videos?.size)

    // ---------------------------------------------------------------- 발행 시각 변환
    eq("시각: UTC → KST", "2026-12-01 18:12", PlaylistRss.stamp("2026-12-01T09:12:33+00:00", java.time.ZoneId.of("Asia/Seoul")))
    eq("시각: Z 표기", "2026-12-02 00:30", PlaylistRss.stamp("2026-12-01T15:30:00Z", java.time.ZoneId.of("Asia/Seoul")))
    eq("시각: 분 단위 버림", "2026-12-01 18:12", PlaylistRss.stamp("2026-12-01T09:12:59+00:00", java.time.ZoneId.of("Asia/Seoul")))
    eq("시각: 알 수 없음", "", PlaylistRss.stamp("어제", java.time.ZoneId.of("Asia/Seoul")))
    eq("시각: 빈 값", "", PlaylistRss.stamp(""))

    // ---------------------------------------------------------------- 중복 제거
    val dup = listOf(
        PlaylistVideo("aaaaaaa1111", "https://youtu.be/aaaaaaa1111", "첫 번째", "채널", "", ""),
        PlaylistVideo("bbbbbbb2222", "https://youtu.be/bbbbbbb2222", "다른 영상", "채널", "", ""),
        PlaylistVideo("aaaaaaa1111", "https://youtu.be/aaaaaaa1111", "같은 영상 다시", "채널", "", ""),
    )
    eq("중복: 같은 영상은 한 번만", 2, PlaylistRss.dedupe(dup).size)
    eq("중복: 먼저 나온 것 유지", "첫 번째", PlaylistRss.dedupe(dup).first().title)
    eq("중복: 순서 유지", listOf("aaaaaaa1111", "bbbbbbb2222"), PlaylistRss.dedupe(dup).map { it.videoId })
    eq("중복: 빈 목록", 0, PlaylistRss.dedupe(emptyList()).size)
    eq("중복: 하나뿐이면 그대로", 1, PlaylistRss.dedupe(dup.take(1)).size)

    // ---------------------------------------------------------------- 별점·깃발 (DB v8, 1.7.0)
    // 별점 규칙
    eq("별점 7 → 5", 5, LinkMarks.normalizeRating(7))
    eq("별점 -1 → 0", 0, LinkMarks.normalizeRating(-1))
    eq("별점 3 그대로", 3, LinkMarks.normalizeRating(3))
    eq("다른 별을 누르면 그 별", 2, LinkMarks.nextRating(4, 2))
    eq("같은 별을 다시 누르면 0", 0, LinkMarks.nextRating(4, 4))
    eq("0점에서 3점", 3, LinkMarks.nextRating(0, 3))
    eq("0점을 다시 눌러도 0", 0, LinkMarks.nextRating(0, 0))
    eq("즐겨찾기는 5점", 5, LinkMarks.ratingForFavorite(true, 0))
    eq("이미 매긴 별점은 유지", 3, LinkMarks.ratingForFavorite(true, 3))
    eq("즐겨찾기 아니면 0", 0, LinkMarks.ratingForFavorite(false, 0))
    eq("별점 배지", "★4", LinkMarks.badge(4))
    eq("별점 없으면 배지 없음", "", LinkMarks.badge(0))

    // 별점·깃발 조건
    check("별점 3은 ★3+ 통과", LinkMarks.matchesRating(3, 3))
    check("별점 2는 ★3+ 탈락", !LinkMarks.matchesRating(2, 3))
    check("별점 2는 ★3+ 제외 통과", LinkMarks.matchesRating(2, 3, excluded = true))
    check("별점 3은 ★3+ 제외 탈락", !LinkMarks.matchesRating(3, 3, excluded = true))
    check("별점 조건 없으면 모두 통과", LinkMarks.matchesRating(0, null))
    check("빨강 깃발 포함", LinkMarks.matchesFlag(LinkFlag.RED, setOf(LinkFlag.RED), emptySet()))
    check("파랑 깃발은 빨강 조건에서 탈락", !LinkMarks.matchesFlag(LinkFlag.BLUE, setOf(LinkFlag.RED), emptySet()))
    check("빨강 깃발 제외", !LinkMarks.matchesFlag(LinkFlag.RED, emptySet(), setOf(LinkFlag.RED)))
    check("깃발 조건 없으면 모두 통과", LinkMarks.matchesFlag(LinkFlag.NONE, emptySet(), emptySet()))

    // 깃발 값
    eq("깃발 none", LinkFlag.NONE, LinkFlag.fromKey("none"))
    eq("깃발 대소문자 무시", LinkFlag.RED, LinkFlag.fromKey("RED"))
    eq("모르는 깃발은 없음", LinkFlag.NONE, LinkFlag.fromKey("purple"))
    eq("빈 깃발은 없음", LinkFlag.NONE, LinkFlag.fromKey(null))
    eq("하양 깃발 키", "white", LinkFlag.WHITE.key)
    check("없음은 안 꽂힘", !LinkFlag.NONE.isSet)
    check("하양은 꽂힘", LinkFlag.WHITE.isSet)

    // 필터 · 정렬
    val ratedLink = markLink("ld-r4", rating = 4)
    val unratedLink = markLink("ld-r0", rating = 0)
    val redLink = markLink("ld-red", flag = LinkFlag.RED)
    check("별점 탭은 별점 있는 링크만", LinkMarks.matchesFilter(LinkFilter.Stars, ratedLink))
    check("별점 탭은 0점 탈락", !LinkMarks.matchesFilter(LinkFilter.Stars, unratedLink))
    check("깃발 탭은 깃발 있는 링크만", LinkMarks.matchesFilter(LinkFilter.Flagged, redLink))
    check("깃발 탭은 깃발 없음 탈락", !LinkMarks.matchesFilter(LinkFilter.Flagged, unratedLink))
    check("전체 탭은 모두", LinkMarks.matchesFilter(LinkFilter.All, unratedLink))
    eq("별점 탭 키", "rating", LinkFilter.Stars.key)
    eq("깃발 탭 키", "flag", LinkFilter.Flagged.key)

    eq("정렬 기본값", LinkSort.NEWEST, LinkSort.fromKey(null))
    eq("정렬 저장값 읽기", LinkSort.RATING_DESC, LinkSort.fromKey("rating"))
    eq("최신순 ORDER BY", "timestamp DESC, id DESC", LinkMarks.sortClause(LinkSort.NEWEST))
    eq("오래된순 ORDER BY", "timestamp ASC, id ASC", LinkMarks.sortClause(LinkSort.OLDEST))
    eq("별점순 ORDER BY", "rating DESC, timestamp DESC, id DESC", LinkMarks.sortClause(LinkSort.RATING_DESC))

    val sortable = listOf(
        markLink("ld-a", rating = 2, timestamp = "2026-12-01 10:00"),
        markLink("ld-b", rating = 5, timestamp = "2026-11-20 09:00"),
        markLink("ld-c", rating = 5, timestamp = "2026-12-05 12:00"),
        markLink("ld-d", rating = 0, timestamp = "2026-12-03 08:00"),
    )
    eq(
        "최신순 정렬",
        listOf("ld-c", "ld-d", "ld-a", "ld-b"),
        sortable.sortedWith(LinkMarks.comparator(LinkSort.NEWEST)).map { it.id },
    )
    eq(
        "오래된순 정렬",
        listOf("ld-b", "ld-a", "ld-d", "ld-c"),
        sortable.sortedWith(LinkMarks.comparator(LinkSort.OLDEST)).map { it.id },
    )
    eq(
        "별점 높은 순(같으면 최신)",
        listOf("ld-c", "ld-b", "ld-a", "ld-d"),
        sortable.sortedWith(LinkMarks.comparator(LinkSort.RATING_DESC)).map { it.id },
    )
    check("예전 즐겨찾기 링크는 별점으로 읽힌다", markLink("ld-fav", rating = 5).isFavorite)
    check("0점 링크는 즐겨찾기 아님", !unratedLink.isFavorite)

    // DB v8 문장
    val v8 = SchemaUpgrade.ratingFlagStatements(listOf("id", "url", "is_favorite"))
    eq("v8: 컬럼 두 개 + 즐겨찾기 이전", 3, v8.size)
    eq(
        "v8: rating ALTER 문",
        "ALTER TABLE links ADD COLUMN rating INTEGER NOT NULL DEFAULT 0",
        v8.getOrNull(0),
    )
    eq(
        "v8: flag ALTER 문",
        "ALTER TABLE links ADD COLUMN flag TEXT NOT NULL DEFAULT 'none'",
        v8.getOrNull(1),
    )
    check("v8: 즐겨찾기 → 5점 UPDATE", v8.getOrNull(2)?.contains("SET rating = 5") == true)
    check("v8: UPDATE 는 is_favorite = 1", v8.getOrNull(2)?.contains("WHERE is_favorite = 1") == true)
    check("v8: 이미 별점 있는 행은 그대로", v8.getOrNull(2)?.contains("rating = 0") == true)
    val v8Again = SchemaUpgrade.ratingFlagStatements(listOf("id", "url", "rating", "flag"))
    eq("v8: 이미 있으면 UPDATE 하나만", 1, v8Again.size)
    check("v8: 두 번 실행해도 ALTER 없음", v8Again.none { it.startsWith("ALTER") })
    check(
        "v8: 대소문자만 달라도 있음으로 봄",
        SchemaUpgrade.ratingFlagStatements(listOf("RATING", "FLAG")).none { it.startsWith("ALTER") },
    )
    check(
        "v8: 일부만 있으면 없는 것만 더함",
        SchemaUpgrade.ratingFlagStatements(listOf("rating"))
            .any { it.startsWith("ALTER TABLE links ADD COLUMN flag") },
    )

    // JSON 백업의 별점·깃발
    val markBackup = """
        {"app":"LinkDeck","format":"linkdeck-backup","version":3,"count":3,"items":[
          {"url":"https://example.com/rated","title":"별점","rating":4,"flag":"blue"},
          {"url":"https://example.com/old","title":"예전 즐겨찾기","isFavorite":true},
          {"url":"https://example.com/plain","title":"그냥"}
        ]}
    """
    val markRestored = BackupJson.parse(markBackup)
    eq("백업 rating", 4, markRestored?.getOrNull(0)?.rating)
    eq("백업 flag", LinkFlag.BLUE, markRestored?.getOrNull(0)?.flag)
    eq("예전 즐겨찾기 → 5점", 5, markRestored?.getOrNull(1)?.rating)
    check("예전 즐겨찾기 isFavorite 유지", markRestored?.getOrNull(1)?.isFavorite == true)
    eq("별점 없는 항목은 0", 0, markRestored?.getOrNull(2)?.rating)
    eq("깃발 없는 항목은 none", LinkFlag.NONE, markRestored?.getOrNull(2)?.flag)
    val outOfRange = """
        {"app":"LinkDeck","format":"linkdeck-backup","version":3,"items":[
          {"url":"https://example.com/x","rating":9,"flag":"purple"}
        ]}
    """
    eq("백업 별점은 0~5 로 다듬음", 5, BackupJson.parse(outOfRange)?.firstOrNull()?.rating)
    eq("백업 모르는 깃발은 없음", LinkFlag.NONE, BackupJson.parse(outOfRange)?.firstOrNull()?.flag)

    val exportedMark = BackupFormat.toJson(
        listOf(markLink("ld-export", rating = 4, flag = LinkFlag.RED).copy(title = "내보내기")),
    )
    check("백업 JSON 에 rating", exportedMark.contains("\"rating\": 4"))
    check("백업 JSON 에 flag", exportedMark.contains("\"flag\": \"red\""))
    check("백업 JSON 에 isFavorite 유지", exportedMark.contains("\"isFavorite\": true"))
    val exportedAgain = BackupJson.parse(exportedMark)?.firstOrNull()
    eq("백업 왕복 rating", 4, exportedAgain?.rating)
    eq("백업 왕복 flag", LinkFlag.RED, exportedAgain?.flag)

    // 검색 연산자 star: / flag:
    val starThree = SearchQuery.parse("star:3+").toSql()
    check("star:3+ SQL", starThree?.where?.contains("rating >= ?") == true && starThree?.args == listOf("3"))
    val starFive = SearchQuery.parse("star:5").toSql()
    check("star:5 SQL", starFive?.where?.contains("rating = ?") == true && starFive?.args == listOf("5"))
    val starNone = SearchQuery.parse("star:none").toSql()
    check("star:none SQL", starNone?.where?.contains("rating = ?") == true && starNone?.args == listOf("0"))
    val notStarThree = SearchQuery.parse("-star:3+").toSql()
    check(
        "-star:3+ SQL",
        notStarThree?.where?.contains("rating < ?") == true && notStarThree?.args == listOf("3"),
    )
    val notStarFive = SearchQuery.parse("-star:5").toSql()
    check(
        "-star:5 SQL",
        notStarFive?.where?.contains("rating <> ?") == true && notStarFive?.args == listOf("5"),
    )
    val flagRed = SearchQuery.parse("flag:red").toSql()
    check("flag:red SQL", flagRed?.where?.contains("flag IN (?)") == true && flagRed?.args == listOf("red"))
    val flagNone = SearchQuery.parse("flag:none").toSql()
    check("flag:none SQL", flagNone?.where?.contains("flag IN (?)") == true && flagNone?.args == listOf("none"))
    val notFlagRed = SearchQuery.parse("-flag:red").toSql()
    check(
        "-flag:red SQL",
        notFlagRed?.where?.contains("flag NOT IN (?)") == true && notFlagRed?.args == listOf("red"),
    )
    val koreanFlag = SearchQuery.parse("flag:파랑").toSql()
    check("한국어 깃발 이름", koreanFlag?.args == listOf("blue"))
    val mixedOperators = SearchQuery.parse("에이전트 star:4+ flag:blue").toSql()
    check(
        "검색어 + 별점 + 깃발 함께",
        mixedOperators != null &&
            mixedOperators.where.contains("rating >= ?") &&
            mixedOperators.where.contains("flag IN (?)") &&
            mixedOperators.args.containsAll(listOf("4", "blue")),
    )
    check("별점 연산자가 검색어로 새지 않음", SearchQuery.parse("star:3+").groups.all { it.terms.isEmpty() })
    check("깃발 연산자가 검색어로 새지 않음", SearchQuery.parse("flag:red").groups.all { it.terms.isEmpty() })
    check("is:star 는 별점 조건", SearchQuery.parse("is:star").toSql()?.where?.contains("rating > 0") == true)
    check("is:star 아닌 것은 별점 없음", SearchQuery.parse("-is:star").toSql()?.where?.contains("rating = 0") == true)
    check("별점 연산자 없는 검색은 그대로", SearchQuery.parse("고양이").toSql()?.args?.get(0) == "%고양이%")

    // ---------------------------------------------------------------- DB v9 (playlist_id) · 유튜브 탭 (1.8.0)
    // v9 마이그레이션: 없는 컬럼만 ALTER, 두 번 돌려도 같은 결과
    val v9Fresh = SchemaUpgrade.playlistStatements(listOf("id", "url", "title"))
    check(
        "DB v9 playlist_id 컬럼 추가",
        v9Fresh.any { it.contains("ALTER TABLE links ADD COLUMN playlist_id TEXT NOT NULL DEFAULT ''") },
        v9Fresh.toString(),
    )
    check(
        "DB v9 재생목록 인덱스",
        v9Fresh.any { it.startsWith("CREATE INDEX IF NOT EXISTS idx_links_playlist") },
        v9Fresh.toString(),
    )
    eq("DB v9 새 DB 는 ALTER 1 + 인덱스 1", 2, v9Fresh.size)
    val v9Again = SchemaUpgrade.playlistStatements(listOf("id", "url", "title", "playlist_id"))
    check("DB v9 이미 있는 컬럼은 ALTER 생략", v9Again.none { it.startsWith("ALTER TABLE") }, v9Again.toString())
    eq("DB v9 두 번째 실행은 인덱스만", 1, v9Again.size)
    check(
        "DB v9 인덱스는 IF NOT EXISTS",
        v9Again.all { !it.startsWith("CREATE INDEX") || it.contains("IF NOT EXISTS") },
    )
    check(
        "DB v9 컬럼 이름 대소문자 무시",
        SchemaUpgrade.playlistStatements(listOf("PLAYLIST_ID")).none { it.startsWith("ALTER TABLE") },
    )
    val shortenerSql = SchemaUpgrade.canonicalUrlStatements()
    check(
        "DB v9 짧은 주소 링크 다시 수집",
        shortenerSql.size == 1 && shortenerSql[0].contains("UPDATE links SET fetched_at = 0") &&
            shortenerSql[0].contains("'share.google'") && shortenerSql[0].contains("'t.co'") &&
            shortenerSql[0].contains("'naver.me'"),
        shortenerSql.toString(),
    )
    check("짧은 주소 판별 share.google", UrlCanonical.isShortener("https://share.google/abc"))
    check("짧은 주소 판별 t.co", UrlCanonical.isShortener("https://t.co/abc"))
    check("짧은 주소 판별 naver.me", UrlCanonical.isShortener("https://naver.me/abc"))
    check("일반 블로그는 짧은 주소 아님", !UrlCanonical.isShortener("https://blog.example.com/post"))

    // 유튜브 재생목록별 필터
    val playlistLinks = listOf(
        playlistTestLink("yt-a", "https://www.youtube.com/watch?v=aaaaaaaaaaa", "PLalpha"),
        playlistTestLink("yt-b", "https://youtu.be/bbbbbbbbbbb", "PLalpha"),
        playlistTestLink("yt-c", "https://www.youtube.com/watch?v=ccccccccccc", "PLbeta"),
        playlistTestLink("yt-none", "https://www.youtube.com/watch?v=ddddddddddd", ""),
        playlistTestLink("blog", "https://blog.example.com/post", "PLalpha"),
    )
    eq("재생목록 전체는 그대로", 5, PlaylistLibrary.filter(playlistLinks, null).size)
    eq("빈 재생목록 ID 는 전체", 5, PlaylistLibrary.filter(playlistLinks, "  ").size)
    eq(
        "PLalpha 만 추리기",
        listOf("yt-a", "yt-b", "blog"),
        PlaylistLibrary.filter(playlistLinks, "PLalpha").map { it.id },
    )
    eq("PLbeta 만 추리기", listOf("yt-c"), PlaylistLibrary.filter(playlistLinks, "PLbeta").map { it.id })
    eq("없는 재생목록은 빈 목록", 0, PlaylistLibrary.filter(playlistLinks, "PLnone").size)
    check("재생목록 일치 판정", PlaylistLibrary.matches(playlistLinks[0], "PLalpha"))
    check("재생목록 불일치 판정", !PlaylistLibrary.matches(playlistLinks[2], "PLalpha"))
    check("재생목록 미선택은 모두 일치", PlaylistLibrary.matches(playlistLinks[4], null))
    eq("재생목록별 개수", mapOf("PLalpha" to 3, "PLbeta" to 1), PlaylistLibrary.counts(playlistLinks))
    check(
        "재생목록 필터 절",
        PlaylistLibrary.filterClause("PLalpha")?.let { it.first == "playlist_id = ?" && it.second == listOf("PLalpha") } == true,
    )
    check("재생목록 미선택은 조건 없음", PlaylistLibrary.filterClause(null) == null)
    check("빈 재생목록 조건 없음", PlaylistLibrary.filterClause(" ") == null)
    check("유튜브 조건 SQL", PlaylistLibrary.youtubeClause().contains("youtube.com"))
    check(
        "유튜브 조건은 resolved_url 도 봄",
        PlaylistLibrary.youtubeClause().contains("resolved_url"),
    )
    check("비어 있는 playlist_id 만 채움", PlaylistLibrary.shouldBackfill("", "PLalpha"))
    check("이미 있는 playlist_id 는 유지", !PlaylistLibrary.shouldBackfill("PLbeta", "PLalpha"))
    check("들어오는 쪽이 비면 채우지 않음", !PlaylistLibrary.shouldBackfill("", ""))

    // 유튜브 탭 = 유튜브 링크만
    eq("유튜브 탭 키", "youtube", LinkFilter.YouTube.key)
    eq("유튜브 탭 이름", "유튜브", LinkFilter.YouTube.label)
    check("유튜브 탭은 재생목록 조건을 만족", LinkMarks.matchesFilter(LinkFilter.YouTube, playlistLinks[0]))
    check("유튜브 탭은 youtu.be 도 포함", LinkMarks.matchesFilter(LinkFilter.YouTube, playlistLinks[1]))
    check("유튜브 탭은 일반 블로그 제외", !LinkMarks.matchesFilter(LinkFilter.YouTube, playlistLinks[4]))

    // 백업 호환: 예전 백업에는 playlistId 가 없다
    eq("예전 백업 playlistId 없음", "", BackupJson.parse(BACKUP)?.getOrNull(0)?.playlistId)
    val playlistBackup = """
        {"app":"LinkDeck","format":"linkdeck-backup","version":4,"items":[
          {"url":"https://youtu.be/aaaaaaaaaaa","title":"영상","playlistId":"PLalpha"},
          {"url":"https://example.com/plain","title":"그냥"}
        ]}
    """
    val playlistRestored = BackupJson.parse(playlistBackup)
    eq("백업 playlistId 읽기", "PLalpha", playlistRestored?.getOrNull(0)?.playlistId)
    eq("백업 playlistId 없으면 빈 값", "", playlistRestored?.getOrNull(1)?.playlistId)
    val exportedPlaylist = BackupFormat.toJson(
        listOf(playlistTestLink("ld-pl", "https://youtu.be/aaaaaaaaaaa", "PLalpha").copy(title = "영상")),
    )
    check("백업 JSON 에 playlistId", exportedPlaylist.contains("\"playlistId\": \"PLalpha\""))
    eq("백업 왕복 playlistId", "PLalpha", BackupJson.parse(exportedPlaylist)?.firstOrNull()?.playlistId)
    check("백업 형식 판별 유지", BackupJson.looksLikeBackup(exportedPlaylist))
    eq("백업 버전 4", 4, BackupFormat.VERSION)

    // ---------------------------------------------------------------- 짧은 주소 → 진짜 주소 교체·병합 (1.8.0)
    // share.google 이 진짜 목적지로 풀리면 url 자체를 바꾼다
    eq(
        "share.google → 진짜 주소",
        "https://blog.example.com/post/1",
        UrlCanonical.replacement(
            "https://share.google/abc123XYZ",
            "https://blog.example.com/post/1?utm_source=share&si=1",
        ),
    )
    eq(
        "t.co → 진짜 주소",
        "https://x.com/jack/status/20",
        UrlCanonical.replacement("https://t.co/abc", "https://x.com/jack/status/20?s=20"),
    )
    eq(
        "bit.ly → 진짜 주소",
        "https://example.com/a",
        UrlCanonical.replacement("https://bit.ly/xyz", "https://example.com/a"),
    )
    eq(
        "naver.me → 진짜 주소",
        "https://blog.naver.com/blogid/123",
        UrlCanonical.replacement("https://naver.me/abc", "https://blog.naver.com/blogid/123"),
    )
    eq(
        "m.blog.naver.com 은 blog.naver.com 으로",
        "https://blog.naver.com/blogid/123",
        UrlCanonical.replacement("https://naver.me/abc", "https://m.blog.naver.com/blogid/123"),
    )
    check(
        "같은 주소면 그대로",
        UrlCanonical.replacement("https://example.com/a", "https://www.example.com/a/?utm_source=x") == null,
    )
    check(
        "아직 짧은 주소에 머물면 그대로",
        UrlCanonical.replacement("https://share.google/x", "https://share.google/x") == null,
    )
    check(
        "bit.ly 가 bit.ly 로 끝나면 그대로",
        UrlCanonical.replacement("https://bit.ly/a", "https://bit.ly/b") == null,
    )
    check("http 가 아니면 그대로", UrlCanonical.replacement("https://bit.ly/a", "javascript:alert(1)") == null)

    // 로그인·동의·차단 벽에서는 원래 주소 유지
    check("accounts.google.com 은 벽", UrlCanonical.isWall("https://accounts.google.com/v3/signin/identifier?continue=x"))
    check("nid.naver.com 은 벽", UrlCanonical.isWall("https://nid.naver.com/nidlogin.login"))
    check("구글 sorry 는 벽", UrlCanonical.isWall("https://www.google.com/sorry/index?continue=https://example.com"))
    check("consent 는 벽", UrlCanonical.isWall("https://consent.google.com/ml?continue=x"))
    check(
        "'Before you continue' 제목은 벽",
        UrlCanonical.isWall("https://example.com/redirect", "Before you continue to Google"),
    )
    check(
        "'Just a moment' 는 벽",
        UrlCanonical.isWall("https://example.com/x", "Just a moment..."),
    )
    check("로그인 아닌 일반 글은 벽 아님", !UrlCanonical.isWall("https://blog.example.com/login-tips"))
    check("유튜브 영상은 벽 아님", !UrlCanonical.isWall("https://www.youtube.com/watch?v=aaaaaaaaaaa", "영상 제목"))
    check(
        "로그인 벽으로 풀린 share.google 은 그대로",
        UrlCanonical.replacement(
            "https://share.google/abc",
            "https://accounts.google.com/v3/signin/identifier?continue=x",
        ) == null,
    )
    check(
        "nid.naver.com 으로 풀린 naver.me 는 그대로",
        UrlCanonical.replacement("https://naver.me/abc", "https://nid.naver.com/nidlogin.login") == null,
    )
    check(
        "제목이 'Before you continue' 면 그대로",
        UrlCanonical.replacement(
            "https://share.google/abc",
            "https://www.example.com/landing",
            "Before you continue",
        ) == null,
    )

    // 같은 주소가 이미 있으면 한 행으로 병합
    val surviving = markLink("keep", rating = 2, flag = LinkFlag.NONE, timestamp = "2026-12-01 09:00")
        .copy(
            url = "https://blog.example.com/post/1",
            title = "진짜 글",
            note = "내 메모",
            tags = listOf("개발"),
            isRead = false,
        )
    val shortRow = markLink("short", rating = 5, flag = LinkFlag.RED, timestamp = "2026-12-05 10:00")
        .copy(
            url = "https://share.google/abc",
            title = "",
            imageUrl = "https://img.example.com/1.jpg",
            aiSummary = "[핵심] 요약",
            summaryKind = "ai",
            note = "짧은 주소 메모",
            tags = listOf("공유", "개발"),
            isRead = true,
            playlistId = "PLalpha",
        )
    val mergedRow = UrlCanonical.merge(existing = surviving, incoming = shortRow)
    eq("병합: 높은 별점", 5, mergedRow.rating)
    eq("병합: 깃발 유지", LinkFlag.RED, mergedRow.flag)
    check("병합: 읽음 OR", mergedRow.isRead)
    check("병합: 제목 비지 않음", mergedRow.title == "진짜 글")
    check("병합: 썸네일 채움", mergedRow.imageUrl == "https://img.example.com/1.jpg")
    check("병합: 요약 채움", mergedRow.aiSummary == "[핵심] 요약" && mergedRow.summaryKind == "ai")
    eq("병합: 메모 둘 다", "내 메모\n짧은 주소 메모", mergedRow.note)
    eq("병합: 태그 합집합", listOf("개발", "공유"), mergedRow.tags)
    eq("병합: 먼저 저장한 시각", "2026-12-01 09:00", mergedRow.timestamp)
    eq("병합: 재생목록 ID", "PLalpha", mergedRow.playlistId)
    eq("병합: 살아남는 id", "keep", mergedRow.id)
    eq("병합: 진짜 주소 유지", "https://blog.example.com/post/1", mergedRow.url)

    // UNIQUE(url) 충돌을 흉내 내는 표에서 교체·병합을 적용
    val table = linkedMapOf(
        "keep" to surviving,
        "short" to shortRow,
        "other" to markLink("other").copy(url = "https://example.com/other"),
    )
    val survivorId = canonicalizeIn(table, "short", "https://blog.example.com/post/1?utm_source=share", "진짜 글")
    eq("충돌 병합: 살아남는 id", "keep", survivorId)
    eq("충돌 병합: 짧은 주소 행 삭제", 2, table.size)
    check("충돌 병합: share.google 사라짐", table.values.none { it.url.contains("share.google") })
    eq("충돌 병합: 별점 유지", 5, table.getValue("keep").rating)
    check("충돌 병합: isFavorite 동기", table.getValue("keep").isFavorite)
    val urls = table.values.map { it.url }
    eq("충돌 병합: URL 중복 없음", urls.size, urls.toSet().size)

    val single = linkedMapOf(
        "only" to markLink("only").copy(url = "https://t.co/abc", domain = "t.co", source = "기타"),
    )
    val newId = canonicalizeIn(single, "only", "https://x.com/jack/status/20?s=20")
    eq("단독 교체: id 유지", "only", newId)
    eq("단독 교체: url 바뀜", "https://x.com/jack/status/20", single.getValue("only").url)

    val wallTable = linkedMapOf(
        "wall" to markLink("wall").copy(url = "https://share.google/keepme"),
    )
    val wallResult = canonicalizeIn(
        wallTable,
        "wall",
        "https://accounts.google.com/v3/signin/identifier?continue=x",
    )
    check("벽이면 교체 안 함", wallResult == null)
    eq("벽이면 짧은 주소 유지", "https://share.google/keepme", wallTable.getValue("wall").url)

    // ---------------------------------------------------------------- X 본문 대체(fxtwitter) · 브라우저 재시도
    eq("X 상태 주소 해석", "jack", MetadataHeuristics.xStatus("https://x.com/jack/status/20")?.handle)
    eq("X 글 번호 해석", "20", MetadataHeuristics.xStatus("https://x.com/jack/status/20?s=20")?.id)
    eq("twitter.com 주소도", "jack", MetadataHeuristics.xStatus("https://twitter.com/jack/status/20")?.handle)
    eq("모바일 X 주소", "jack", MetadataHeuristics.xStatus("https://mobile.twitter.com/jack/status/20")?.handle)
    eq("i/web 상태 주소", "20", MetadataHeuristics.xStatus("https://x.com/i/web/status/20")?.id)
    check("프로필 주소는 상태 아님", MetadataHeuristics.xStatus("https://x.com/jack") == null)
    check("다른 사이트 상태 아님", MetadataHeuristics.xStatus("https://example.com/jack/status/20") == null)
    eq(
        "fxtwitter 주소",
        "https://api.fxtwitter.com/jack/status/20",
        MetadataHeuristics.fxTwitterEndpoint("https://x.com/jack/status/20"),
    )
    check("상태 주소가 아니면 fxtwitter 없음", MetadataHeuristics.fxTwitterEndpoint("https://x.com/jack") == null)

    val fxJson =
        """{"code":200,"message":"OK","tweet":{"text":"just setting up my twttr","author":{"name":"jack","screen_name":"jack"},"media":{"photos":[{"url":"https://pbs.twimg.com/media/abc.jpg"}]}}}"""
    val fx = MetadataHeuristics.parseFxTwitter(fxJson)
    eq("fxtwitter 제목", "@jack: just setting up my twttr", fx?.title)
    eq("fxtwitter 본문", "just setting up my twttr", fx?.description)
    eq("fxtwitter 사진", "https://pbs.twimg.com/media/abc.jpg", fx?.imageUrl)
    val fxVideo =
        """{"tweet":{"text":"영상 트윗","author":{"screen_name":"someone"},"media":{"videos":[{"thumbnail_url":"https://pbs.twimg.com/video/thumb.jpg"}]}}}"""
    eq(
        "fxtwitter 영상 썸네일",
        "https://pbs.twimg.com/video/thumb.jpg",
        MetadataHeuristics.parseFxTwitter(fxVideo)?.imageUrl,
    )
    eq(
        "fxtwitter 글쓴이 없으면 본문만",
        "본문만",
        MetadataHeuristics.parseFxTwitter("""{"tweet":{"text":"본문만"}}""")?.title,
    )
    check("fxtwitter 본문이 비면 null", MetadataHeuristics.parseFxTwitter("""{"tweet":{"text":""}}""") == null)
    check("fxtwitter tweet 이 없으면 null", MetadataHeuristics.parseFxTwitter("""{"code":404}""") == null)
    check("fxtwitter 아닌 응답", MetadataHeuristics.parseFxTwitter("<html>404</html>") == null)

    // 유튜브 썸네일은 네트워크 없이 주소만으로
    eq(
        "유튜브 오프라인 썸네일",
        "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        MetadataHeuristics.offlineThumbnail("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
    )
    eq(
        "youtu.be 오프라인 썸네일",
        "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        MetadataHeuristics.offlineThumbnail("https://youtu.be/dQw4w9WgXcQ"),
    )
    eq(
        "최종 주소로도 썸네일",
        "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        MetadataHeuristics.offlineThumbnail("https://example.com/a", "https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
    )
    eq("유튜브 아니면 오프라인 썸네일 없음", "", MetadataHeuristics.offlineThumbnail("https://example.com/a"))

    // 브라우저(WebView)로 다시 열지 판단
    check(
        "share.google 은 브라우저",
        MetadataHeuristics.needsBrowser("https://share.google/abc", "https://share.google/abc", ""),
    )
    check(
        "search.app 은 브라우저",
        MetadataHeuristics.needsBrowser("https://search.app/abc", "https://search.app/abc", ""),
    )
    check("짧은 주소에 머문 경우", MetadataHeuristics.needsBrowser("https://bit.ly/x", "https://bit.ly/x", "제목"))
    check(
        "인스타그램 제목 없음",
        MetadataHeuristics.needsBrowser("https://www.instagram.com/p/ABC", "https://www.instagram.com/p/ABC", ""),
    )
    check(
        "X 제목 없음",
        MetadataHeuristics.needsBrowser("https://x.com/jack/status/20", "https://x.com/jack/status/20", ""),
    )
    check(
        "일반 사이트 제목 있으면 안 엶",
        !MetadataHeuristics.needsBrowser("https://example.com/a", "https://example.com/a", "고양이"),
    )
    check(
        "일반 사이트 제목 없어도 안 엶",
        !MetadataHeuristics.needsBrowser("https://example.com/a", "https://example.com/a", ""),
    )
    check("브라우저 전용 호스트", MetadataHeuristics.isBrowserOnlyHost("www.threads.net"))
    check("일반 호스트는 아님", !MetadataHeuristics.isBrowserOnlyHost("example.com"))

    // ---------------------------------------------------------------- 1.8.1 전체 검토
    runFullReviewTests()

    // ---------------------------------------------------------------- 1.8.2 Threads
    runThreadsTests()

    // ---------------------------------------------------------------- 1.8.3 수집 오류 신고
    runErrorReportTests()

    // ---------------------------------------------------------------- 1.8.4 붙여넣기로 링크 추가
    runPasteLinksTests()

    // ---------------------------------------------------------------- 1.8.6 썸네일 캐시 키
    runThumbnailKeyTests()

    // ---------------------------------------------------------------- 1.8.7 Instagram
    runInstagramTests()

    // ---------------------------------------------------------------- 1.8.8 로그인 벽·차단/오류 화면
    runLoginWallTests()

    println()
    println("결과: 통과 $passed · 실패 $failed")
    if (failed > 0) kotlin.system.exitProcess(1)
}

/**
 * LinkDatabase.migrateUrls 와 같은 순서(중복 행 삭제 → 주소가 바뀌는 행을 임시 주소로 → 최종 값)로
 * 계획을 적용해 본다. `url` 에 UNIQUE 제약이 걸려 있는 것처럼, 마지막에 같은 주소가 둘이면 실패로 잡는다.
 */
private fun applyMigration(rows: List<UrlMigration.Row>, plan: UrlMigration.Plan): List<UrlMigration.Row> {
    val table = rows.associateBy { it.id }.toMutableMap()

    for (change in plan.changes) {
        for (id in change.deleteIds) table.remove(id)
    }
    for (change in plan.changes) {
        if (change.url == change.fromUrl) continue
        val row = table.getValue(change.id)
        table[change.id] = row.copy(url = "__migrating__${change.id}")
    }
    for (change in plan.changes) {
        val row = table.getValue(change.id)
        table[change.id] = row.copy(
            url = change.url,
            resolvedUrl = change.resolvedUrl,
            domain = change.domain,
            category = change.category,
            title = change.title,
            description = change.description,
            note = change.note,
            tags = change.tags,
            isFavorite = change.isFavorite,
            isRead = change.isRead,
            aiSummary = change.aiSummary,
            aiAt = change.aiAt,
            summaryKind = change.summaryKind,
            fetchedAt = change.fetchedAt,
            timestamp = change.timestamp,
            date = change.date,
        )
    }
    val urls = table.values.map { it.url }
    check("적용 중 UNIQUE(url) 유지", urls.size == urls.toSet().size, urls.toString())
    return table.values.toList()
}

/** 별점·깃발 테스트에 쓰는 링크. */
private fun markLink(
    id: String,
    rating: Int = 0,
    flag: LinkFlag = LinkFlag.NONE,
    timestamp: String = "2026-12-01 10:00",
): Link = Link(
    id = id,
    url = "https://example.com/$id",
    date = timestamp.take(10),
    timestamp = timestamp,
    title = "링크 $id",
    source = "기타",
    category = "기타",
    domain = "example.com",
    rating = rating,
    flag = flag,
)

/** 재생목록별 보기 테스트에 쓰는 링크. */
private fun playlistTestLink(id: String, url: String, playlistId: String): Link = Link(
    id = id,
    url = url,
    date = "2026-12-09",
    timestamp = "2026-12-09 10:00",
    title = "링크 $id",
    source = "YouTube",
    category = "영상",
    domain = UrlUtils.domainOf(url),
    playlistId = playlistId,
)

/**
 * `url` 교체·병합을 표(맵)에서 흉내 낸다. `LinkDatabase.adoptCanonicalUrl` 과 같은 순서이며,
 * 마지막에 같은 URL 이 둘이면(UNIQUE 위반) 실패로 잡는다.
 * @return 살아남은 행의 id, 바꾸지 않았으면 null
 */
private fun canonicalizeIn(
    rows: MutableMap<String, Link>,
    id: String,
    finalUrl: String,
    title: String = "",
): String? {
    val current = rows[id] ?: return null
    val target = UrlCanonical.replacement(current.url, finalUrl, title) ?: return null
    val existing = rows.values.firstOrNull { it.id != id && it.url == target }
    if (existing == null) {
        rows[id] = current.copy(
            url = target,
            domain = UrlUtils.domainOf(target),
            source = UrlUtils.sourceFromUrl(target),
            resolvedUrl = "",
        )
    } else {
        rows[existing.id] = UrlCanonical.merge(existing, current)
        rows.remove(id)
    }
    val urls = rows.values.map { it.url }
    check("교체·병합 후 UNIQUE(url) 유지", urls.size == urls.toSet().size, urls.toString())
    return existing?.id ?: id
}

// ---------------------------------------------------------------- 1.8.1 전체 검토

/** 전체 검토 테스트용 링크. 기본값은 '이미 다 채운 링크'. */
private fun reviewLink(
    id: String,
    url: String = "https://example.com/$id",
    title: String = "제목 $id",
    imageUrl: String = "https://example.com/$id.jpg",
    fetchedAt: Long = 1L,
    imageTriedAt: Long = 0L,
    timestamp: String = "2026-12-01 10:00",
): Link = Link(
    id = id,
    url = url,
    date = timestamp.take(10),
    timestamp = timestamp,
    title = title,
    source = "기타",
    category = "기타",
    domain = UrlUtils.domainOf(url),
    imageUrl = imageUrl,
    imageTriedAt = imageTriedAt,
    fetchedAt = fetchedAt,
)

private fun runFullReviewTests() {
    // 40건 상한 없이 보관함 전체를 후보로 잡는다
    val fresh = (1..125).map { reviewLink("n$it", fetchedAt = 0, title = "", imageUrl = "") }
    val done = (1..300).map { reviewLink("d$it") }
    val selected = FullReview.selectForReview(fresh + done)
    eq("전체 후보: 40건 상한이 없음", 125, selected.size)
    check("전체 후보: 40건보다 많다", selected.size > 40, "selected=${selected.size}")
    check("전체 후보: 이미 채운 링크는 빠진다", selected.none { it.id.startsWith("d") })

    // 한 회차의 묶음: 540건 → 14묶음(마지막 20건), 모든 id 가 정확히 한 번
    val ids = (1..540).map { "id$it" }
    val batches = FullReview.batches(ids, 40)
    eq("묶음 수(540건 / 40)", 14, batches.size)
    eq("마지막 묶음 크기", 20, batches.last().size)
    eq("모든 id 확인", ids.size, batches.flatten().size)
    eq("중복 없이 한 번씩", ids.size, batches.flatten().toSet().size)
    eq("원래 순서 유지", ids, batches.flatten())
    eq("빈 목록", 0, FullReview.batches(emptyList<String>(), 40).size)
    eq("묶음 크기 0 도 안전", 3, FullReview.batches(ids.take(3), 0).size)

    // 무한 반복 없음: 모두 풀리지 않는 링크여도 묶음 수만큼만 돌고 끝난다
    val failing = ids.take(41)
    val planned = FullReview.batches(failing, 40)
    eq("모두 실패해도 반복 없이 2회로 끝", 2, planned.size)
    val attempts = mutableMapOf<String, Int>()
    var iterations = 0
    for (batch in planned) {
        iterations++
        for (id in batch) attempts[id] = (attempts[id] ?: 0) + 1
    }
    eq("모두 실패해도 41건 모두 한 번씩", 41, attempts.size)
    check("같은 링크를 두 번 확인하지 않음", attempts.values.all { it == 1 }, attempts.toString())
    check("회차가 묶음 수를 넘지 않음", iterations == planned.size)

    // 실패 표시와 재시도
    val failed = reviewLink("f1", title = "", imageUrl = "", fetchedAt = 5_000L, imageTriedAt = 5_000L)
    check("실패 표시가 있으면 자동 검토에서 빠짐", !FullReview.needsWork(failed))
    check("실패 표시가 있어도 수동 검토에는 들어옴", FullReview.needsWork(failed, includeFailed = true))
    check("실패 링크도 남은 미수집으로 셈", FullReview.isIncomplete(failed))
    val afterReset = failed.copy(fetchedAt = 0L, imageTriedAt = 0L)
    check("되돌린 뒤에는 자동 검토에 다시 들어옴", FullReview.needsWork(afterReset))
    check("수동 되돌림 대상(빈 제목)", FullReview.isIncomplete(afterReset))

    val imageOnly = reviewLink("i1", imageUrl = "", fetchedAt = 7_000L)
    check("썸네일만 빈 링크는 자동 검토 대상", FullReview.needsWork(imageOnly))
    check(
        "썸네일 시도 표시가 있으면 자동 검토에서 빠짐",
        !FullReview.needsWork(imageOnly.copy(imageTriedAt = 9_000L)),
    )
    check(
        "썸네일 시도 표시가 있어도 수동에는 들어옴",
        FullReview.needsWork(imageOnly.copy(imageTriedAt = 9_000L), includeFailed = true),
    )

    // 짧은 주소(리다이렉트 껍데기)
    for ((host, url) in listOf(
        "share.google" to "https://share.google/abc",
        "search.app" to "https://search.app/abc",
        "t.co" to "https://t.co/abc",
        "naver.me" to "https://naver.me/abc",
        "bit.ly" to "https://bit.ly/abc",
    )) {
        check("짧은 주소 판정: $host", FullReview.isWrapper(url))
    }
    check("일반 주소는 짧은 주소가 아님", !FullReview.isWrapper("https://example.com/abc"))
    val wrapper = reviewLink("w1", url = "https://share.google/abc")
    check("짧은 주소는 자동 검토 대상", FullReview.needsWork(wrapper))
    check(
        "짧은 주소를 풀지 못한 뒤에는 자동 검토에서 빠짐",
        !FullReview.needsWork(wrapper.copy(imageTriedAt = 9_000L)),
    )
    check(
        "짧은 주소를 풀지 못해도 수동에는 들어옴",
        FullReview.needsWork(wrapper.copy(imageTriedAt = 9_000L), includeFailed = true),
    )
    check("짧은 주소는 남은 미수집으로 셈", FullReview.isIncomplete(wrapper))

    // 제목 판정
    check("빈 제목", !FullReview.hasRealTitle(reviewLink("t1", title = "")))
    check("껍데기 제목(Instagram)", !FullReview.hasRealTitle(reviewLink("t2", title = "Instagram")))
    check("도메인 그 자체 제목", !FullReview.hasRealTitle(reviewLink("t3", title = "example.com")))
    check("주소가 들어간 제목", !FullReview.hasRealTitle(reviewLink("t4", title = "https://example.com/x")))
    check("진짜 제목", FullReview.hasRealTitle(reviewLink("t5", title = "고양이 사료 고르는 법")))
    val placeholder = reviewLink("t6", title = "Instagram")
    check("껍데기 제목도 자동 검토 대상", FullReview.needsWork(placeholder))
    check(
        "껍데기 제목도 시도 표시 뒤에는 자동 검토에서 빠짐",
        !FullReview.needsWork(placeholder.copy(imageTriedAt = 9_000L)),
    )

    // 순서: 제목이 빈 링크 먼저, 그다음 최신순
    val ordered = FullReview.selectForReview(
        listOf(
            reviewLink("a", fetchedAt = 0, title = "제목 a", timestamp = "2026-12-01 10:00"),
            reviewLink("b", fetchedAt = 0, title = "", imageUrl = "", timestamp = "2026-11-01 10:00"),
            reviewLink("c", fetchedAt = 0, title = "제목 c", timestamp = "2026-12-05 10:00"),
        ),
    )
    eq("제목 없는 링크 먼저", listOf("b", "c", "a"), ordered.map { it.id })

    // DB 조회 조건
    val auto = FullReview.whereSql(includeFailed = false)
    val manual = FullReview.whereSql(includeFailed = true)
    for (host in listOf("share.google", "search.app", "t.co", "naver.me", "bit.ly")) {
        check("자동 WHERE 에 $host", auto.contains("://$host"))
        check("수동 WHERE 에 $host", manual.contains("://$host"))
    }
    check("자동 WHERE 는 안 받은 링크를 잡는다", auto.contains("fetched_at = 0"))
    check(
        "자동 WHERE 는 실패 표시를 뺀다",
        auto.contains("image_tried_at = 0") && !auto.contains("image_tried_at <> 0"),
    )
    check(
        "수동 WHERE 는 빈 제목·빈 썸네일을 잡는다",
        manual.contains("TRIM(title) = ''") && manual.contains("TRIM(image_url) = ''"),
    )
    check("수동 WHERE 는 껍데기 제목을 잡는다", manual.contains("LOWER(TRIM(title)) = 'instagram'"))
    check("수동 WHERE 는 도메인 그 자체 제목을 잡는다", manual.contains("LOWER(TRIM(title)) = LOWER(domain)"))
    check("수동 WHERE 에는 실패 표시 조건이 없다", !manual.contains("image_tried_at"))

    // 남은 미수집 수
    eq(
        "남은 미수집 계산",
        2,
        listOf(fresh.first(), reviewLink("ok"), imageOnly).count { FullReview.isIncomplete(it) },
    )

    // 안내 문구
    eq("진행 문구", "전체 검토 중 125 / 540", FullReview.progressText(125, 540))
    eq(
        "완료 문구",
        "전체 검토 완료: 117건 보완 완료 (남은 미수집 8건)",
        FullReview.doneMessage(117, 8),
    )
}

// ================================================================ 1.8.2 Threads

/**
 * Meta 링크 미리보기 크롤러(`facebookexternalhit/1.1`)에게 threads.com 이 돌려주는 head 를
 * 실제 응답(2026-12-10 확인)에서 옮겨 적은 것. `<title>` 에 글 전체 본문이 여러 줄로 들어 있고,
 * `og:description` 은 첫 문단만, 본문의 `\n` 은 백슬래시+n 두 글자로 온다.
 */
private const val THREADS_HIT_HTML = """<!doctype html><html style="height:100%" lang="en"> <head>  <meta charset="utf-8">
<title>드디어 Nous Research의 AI 에이전트 Hermes Agent가 베타를 종료하고 정식 1.0 버전을 공개했습니다.

로컬 PC, 원격 서버, 클라우드에서 실행되는 에이전트를 하나의 환경에서 관리하고 그룹 채팅을 통해 협업할 수 있는데요.

원격 에이전트에 데스크톱 접근 권한을 부여하거나 로컬 에이전트를 클라우드로 이전하는 것도 가능합니다.

무료로 설치할 수 있으며, 24시간 작동하는 클라우드 에이전트는 유료로 제공됩니다.</title>
<meta property="og:title" content="CHOI (&#064;choi.openai) on Threads" />
<meta property="og:description" content="&#xb4dc;&#xb514;&#xc5b4; Nous Research&#xc758; AI &#xc5d0;&#xc774;&#xc804;&#xd2b8; Hermes Agent&#xac00; &#xbca0;&#xd0c0;&#xb97c; &#xc885;&#xb8cc;&#xd558;&#xace0; &#xc815;&#xc2dd; 1.0 &#xbc84;&#xc804;&#xc744; &#xacf5;&#xac1c;&#xd588;&#xc2b5;&#xb2c8;&#xb2e4;.\n\n" />
<meta property="og:image" content="https://scontent-sea5-1.xx.fbcdn.net/v/t39.92108-6/932393099_1879333419983131_2936328708227327370_n.jpg?stp=dst-jpg&amp;s=10" />
  </head> <body></body></html>"""

/** 일반 브라우저 UA 에게 오는 껍데기. 제목만 `Threads` 이고 og 태그가 없다. */
private const val THREADS_SHELL_HTML = """<html><head><title>Threads</title></head><body></body></html>"""

/** share.google 이 크롤러 UA 에게 직접 보여 주는 Google 공유 카드. 제목 앞에 `Threads - ` 가 붙는다. */
private const val THREADS_GOOGLE_CARD_HTML = """<html><head><title>Threads - 드디어 Nous Research의 AI 에이전트 Hermes Agent가 베타를 종료하고 정식 1.0...</title>
<meta content="website" property="og:type">
<meta content="Google" property="og:site_name">
<meta content="Threads - 드디어 Nous Research의 AI 에이전트 Hermes Agent가 베타를 종료하고 정식 1.0..." property="og:title">
<meta content="https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRiJK_bCaduZ0_8ejZA6Rlk0AUNBdz6v_Xqqoy6tSIFdQ&amp;s=10" property="og:image">
</head><body></body></html>"""

private fun reportLink(
    id: String,
    url: String = "https://example.com/$id",
    title: String = "제목 $id",
    imageUrl: String = "https://example.com/$id.jpg",
    resolvedUrl: String = "",
    note: String = "",
    aiSummary: String = "",
    fetchedAt: Long = 1_767_000_000_000L,
    imageTriedAt: Long = 0L,
): Link = Link(
    id = id,
    url = url,
    date = "2026-12-09",
    timestamp = "2026-12-09 22:00",
    title = title,
    source = "기타",
    category = "기타",
    domain = UrlUtils.domainOf(url),
    note = note,
    aiSummary = aiSummary,
    imageUrl = imageUrl,
    imageTriedAt = imageTriedAt,
    fetchedAt = fetchedAt,
    resolvedUrl = resolvedUrl,
)

private fun runErrorReportTests() {
    val normal = reportLink("normal", title = "고양이 키우는 법", url = "https://example.com/cats")
    val normalText = ErrorReport.build(normal, "1.8.3")
    eq("신고문 첫 줄", ErrorReport.HEADER, normalText.lines().first())
    eq("신고 제목", "[LinkDeck] 수집 오류 신고", ErrorReport.SUBJECT)
    eq("공유창 제목", "피클로 오류 신고 보내기", ErrorReport.CHOOSER_TITLE)
    check("앱 버전 표기", normalText.contains("- 앱 버전: 1.8.3"), normalText)
    check("주소 표기", normalText.contains("- 주소: https://example.com/cats"), normalText)
    check("제목 표기", normalText.contains("- 현재 제목: 고양이 키우는 법"), normalText)
    check("도메인 표기", normalText.contains("- 도메인: example.com"), normalText)
    eq("정상 링크 상태", "수집됨 (문제 없음)", ErrorReport.status(normal))
    check("정상 링크는 썸네일 있음", normalText.contains("- 썸네일: 있음"), normalText)
    check("줄마다 '- ' 로 시작", normalText.lines().drop(1).all { it.startsWith("- ") }, normalText)
    check("수집 시각 표기", Regex("- 수집: \\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").containsMatchIn(normalText), normalText)

    // 제목 미수집
    val noTitle = reportLink("no-title", title = "", imageUrl = "")
    check("제목 없음은 (없음)", ErrorReport.build(noTitle, "1.8.3").contains("- 현재 제목: (없음)"))
    check("제목 미수집 진단", ErrorReport.status(noTitle).contains("제목 미수집"), ErrorReport.status(noTitle))
    check("썸네일 없음 진단", ErrorReport.status(noTitle).contains("썸네일 없음"), ErrorReport.status(noTitle))

    // 껍데기 제목(로그인·리다이렉트 페이지가 준 제목)
    val shell = reportLink("shell", title = "Threads")
    check("껍데기 제목 진단", ErrorReport.status(shell).contains("껍데기 제목"), ErrorReport.status(shell))
    check("껍데기 제목은 제목 미수집이 아님", !ErrorReport.status(shell).contains("제목 미수집"), ErrorReport.status(shell))
    val domainTitle = reportLink("domain-title", title = "example.com", url = "https://example.com/a")
    check("도메인만 제목 진단", ErrorReport.status(domainTitle).contains("도메인만 제목으로 남음"), ErrorReport.status(domainTitle))
    val urlTitle = reportLink("url-title", title = "https://example.com/a", url = "https://example.com/a")
    check("주소가 제목 진단", ErrorReport.status(urlTitle).contains("주소가 제목으로 남음"), ErrorReport.status(urlTitle))

    // 썸네일만 없음
    val noImage = reportLink("no-image", imageUrl = "")
    check("썸네일만 없음 진단", ErrorReport.status(noImage) == "썸네일 없음", ErrorReport.status(noImage))

    // 단축 주소가 풀리지 않은 경우
    val shortUrl = reportLink("short", url = "https://share.google/Yg6DgrBUOQAnccj1k", title = "", imageUrl = "")
    check("단축 주소 미해결 진단", ErrorReport.status(shortUrl).contains("단축 주소 미해결"), ErrorReport.status(shortUrl))
    check(
        "세 가지가 · 로 이어짐",
        ErrorReport.status(shortUrl) == "제목 미수집 · 썸네일 없음 · 단축 주소 미해결",
        ErrorReport.status(shortUrl),
    )

    // 단축 주소라도 진짜 주소를 찾은 링크는 문제로 보지 않는다
    val resolvedShort = reportLink(
        "short-resolved",
        url = "https://share.google/Yg6DgrBUOQAnccj1k",
        resolvedUrl = "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
        title = "드디어 공개된 글",
    )
    check("풀린 단축 주소는 미해결 아님", !ErrorReport.status(resolvedShort).contains("단축 주소 미해결"), ErrorReport.status(resolvedShort))
    val resolvedText = ErrorReport.build(resolvedShort, "1.8.3")
    check(
        "최종 주소 줄",
        resolvedText.contains("- 최종 주소: https://www.threads.com/@choi.openai/post/Dgtx35VEdhc"),
        resolvedText,
    )
    check("같은 주소면 최종 주소 줄 없음", !normalText.contains("- 최종 주소:"), normalText)

    // 아직 수집을 시도하지 않은 링크
    val never = reportLink("never", fetchedAt = 0L)
    check("수집 안 함 표기", ErrorReport.build(never, "1.8.3").contains("- 수집: 아직 시도 안 함"))
    val failedImage = reportLink("tried", imageUrl = "", imageTriedAt = 1_767_000_500_000L)
    check(
        "썸네일 재시도 실패 기록 표기",
        ErrorReport.build(failedImage, "1.8.3").contains("썸네일 재시도 실패 기록 있음"),
        ErrorReport.build(failedImage, "1.8.3"),
    )

    // ------------------------------------------------ 비밀값은 신고문에 남기지 않는다
    val secretUrl = reportLink(
        "secret",
        url = "https://example.com/a?api_key=SECRET123&page=2&access_token=tok-999",
        note = "메모: sk-live-ABCDEF",
        aiSummary = "AIzaSyFAKEKEY",
    )
    val secretText = ErrorReport.build(secretUrl, "1.8.3")
    check("api_key 값 가림", !secretText.contains("SECRET123"), secretText)
    check("access_token 값 가림", !secretText.contains("tok-999"), secretText)
    check("가린 자리 표시", secretText.contains("api_key=***") && secretText.contains("access_token=***"), secretText)
    check("나머지 파라미터 유지", secretText.contains("page=2"), secretText)
    check("메모는 넣지 않음", !secretText.contains("sk-live-ABCDEF"), secretText)
    check("AI 요약은 넣지 않음", !secretText.contains("AIzaSyFAKEKEY"), secretText)
    check("메모 머리말도 없음", !secretText.contains("메모"), secretText)
    eq("계정 정보 지움", "https://example.com/x", ErrorReport.redactUrl("https://user:pw@example.com/x"))
    eq("조각 유지", "https://example.com/a?token=***#top", ErrorReport.redactUrl("https://example.com/a?token=abc#top"))
    eq("빈 주소", "", ErrorReport.redactUrl("  "))
    check("가릴 것 없는 주소는 그대로", "https://example.com/a?page=2".let { ErrorReport.redactUrl(it) == it })

    // 앱 버전을 모르면 '?'
    check("버전 없음 표기", ErrorReport.build(normal, "  ").contains("- 앱 버전: ?"))

    // 아주 긴 제목은 자른다
    val longTitle = reportLink("long", title = "가".repeat(400))
    val longText = ErrorReport.titleText(longTitle)
    check("긴 제목 자르기", longText.length <= 201 && longText.endsWith("…"), "len=${longText.length}")
}

private fun runThreadsTests() {
    // ------------------------------------------------ Threads 호스트 · 글 주소
    check("Threads 호스트 threads.com", MetadataHeuristics.isThreadsHost("threads.com"))
    check("Threads 호스트 www.threads.net", MetadataHeuristics.isThreadsHost("www.threads.net"))
    check("Threads 호스트 아님", !MetadataHeuristics.isThreadsHost("example.com"))

    val post = MetadataHeuristics.threadsPost("https://www.threads.com/@choi.openai/post/Dgtx35VEdhc")
    eq("Threads 글쓴이", "choi.openai", post?.handle)
    eq("Threads 글 번호", "Dgtx35VEdhc", post?.id)
    check(
        "Threads 글쓴이 없는 주소는 글 아님",
        MetadataHeuristics.threadsPost("https://www.threads.com/post/Dgtx35VEdhc") == null,
    )
    check(
        "Threads 프로필은 글 아님",
        MetadataHeuristics.threadsPost("https://www.threads.com/@choi.openai") == null,
    )
    check(
        "다른 사이트는 글 아님",
        MetadataHeuristics.threadsPost("https://www.instagram.com/p/Dgtx35VEdhc") == null,
    )

    // ------------------------------------------------ 리다이렉트가 붙인 shem 제거 · 짧은 글 주소
    val shared = "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc/video-%EB%93%9C%EB%94%94%EC%96%B4-hermes-agent/?shem=dsdf,sharefoc,agadiscoversdl"
    eq(
        "shem 추적 파라미터 제거",
        "https://threads.com/@choi.openai/post/Dgtx35VEdhc/video-%EB%93%9C%EB%94%94%EC%96%B4-hermes-agent",
        UrlUtils.normalize(shared),
    )
    eq(
        "Threads 글 주소는 짧게",
        "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
        MetadataHeuristics.threadsCanonicalUrl(
            "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc/video-%EB%93%9C%EB%94%94%EC%96%B4/?shem=dsdf,sharefoc",
        ),
    )
    eq(
        "threads.net 도 threads.com 으로",
        "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
        MetadataHeuristics.threadsCanonicalUrl("https://www.threads.net/@choi.openai/post/Dgtx35VEdhc"),
    )
    eq(
        "프로필 주소는 그대로 두도록 빈 값",
        "",
        MetadataHeuristics.threadsCanonicalUrl("https://www.threads.com/@choi.openai"),
    )
    check(
        "꼬리표를 뗀 짧은 주소가 url 을 대신한다",
        UrlCanonical.replacement(
            "https://share.google/Yg6DgrBUOQAnccj1k",
            MetadataHeuristics.threadsCanonicalUrl(
                "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc/video-%EB%93%9C%EB%94%94%EC%96%B4/?shem=dsdf",
            ),
            "드디어 Nous Research의 AI 에이전트 Hermes Agent가 베타를 종료하고 정식 1.0 버전을 공개했습니다.",
        ) == "https://threads.com/@choi.openai/post/Dgtx35VEdhc",
    )

    // ------------------------------------------------ 크롤러 UA 로 받은 HTML 해석
    val hit = MetadataHeuristics.parseThreadsHtml(
        THREADS_HIT_HTML,
        "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
    )
    check("크롤러 응답 해석됨", hit != null)
    eq(
        "제목은 첫 문장",
        "드디어 Nous Research의 AI 에이전트 Hermes Agent가 베타를 종료하고 정식 1.0 버전을 공개했습니다.",
        hit?.title,
    )
    eq("글쓴이", "CHOI (@choi.openai)", hit?.author)
    check(
        "설명은 글쓴이 · 본문 전체",
        hit?.description.orEmpty().startsWith("CHOI (@choi.openai) · 드디어 ") &&
            hit?.description.orEmpty().contains("24시간 작동하는 클라우드 에이전트는 유료로 제공됩니다."),
        hit?.description.orEmpty(),
    )
    eq(
        "og:image 엔티티 풀기",
        "https://scontent-sea5-1.xx.fbcdn.net/v/t39.92108-6/932393099_1879333419983131_2936328708227327370_n.jpg?stp=dst-jpg&s=10",
        hit?.imageUrl,
    )
    check("백슬래시 n 은 공백으로", !hit?.description.orEmpty().contains("\\n"), hit?.description.orEmpty())

    // 껍데기(일반 UA) 만으로는 아무것도 만들지 않는다 — 그 제목을 저장하면 안 된다.
    check(
        "껍데기 HTML 은 null",
        MetadataHeuristics.parseThreadsHtml(THREADS_SHELL_HTML, "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc") == null,
    )
    check("빈 HTML 은 null", MetadataHeuristics.parseThreadsHtml("", "https://www.threads.com/x/post/abcd") == null)

    // Google 공유 카드: 앞의 `Threads - ` 를 떼고, og:title(제목)을 글쓴이로 쓰지 않는다.
    val card = MetadataHeuristics.parseThreadsHtml(
        THREADS_GOOGLE_CARD_HTML,
        "https://share.google/?link=https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
    )
    check("공유 카드 해석됨", card != null)
    check("공유 카드 제목의 꼬리표 제거", card?.title.orEmpty().startsWith("드디어"), card?.title.orEmpty())
    eq("공유 카드에는 글쓴이 없음", "", card?.author)
    eq("공유 카드 설명은 본문 그대로", card?.title, card?.description)
    check("공유 카드 썸네일", card?.imageUrl.orEmpty().contains("encrypted-tbn0.gstatic.com"), card?.imageUrl.orEmpty())

    // 설명만 있는 응답(제목 태그 없음)도 읽는다.
    val descriptionOnly = MetadataHeuristics.parseThreadsHtml(
        """<html><head><meta property="og:description" content="짧은 글" /></head></html>""",
        "https://www.threads.com/@a/post/abcd1234",
    )
    eq("설명만 있어도 제목", "짧은 글", descriptionOnly?.title)

    // 아주 긴 글: 첫 문장이 없으면 140자에서 띄어쓰기로 자른다.
    val longText = (1..40).joinToString(" ") { "단어$it" }
    val longHtml = """<html><head><title>$longText</title></head></html>"""
    val longParsed = MetadataHeuristics.parseThreadsHtml(longHtml, "https://www.threads.com/@a/post/abcd1234")
    check(
        "긴 글 제목은 140자 이하",
        longParsed != null && longParsed.title.length <= 141 && longParsed.title.endsWith("…"),
        longParsed?.title.orEmpty(),
    )

    // ------------------------------------------------ 기존 Threads 행이 검토 대상에 들어오는지
    val placeholderThreads = reviewLink(
        "threads1",
        url = "https://threads.com/@choi.openai/post/Dgtx35VEdhc",
        title = "Threads",
        imageUrl = "",
        fetchedAt = 5_000L,
        imageTriedAt = 5_000L,
    )
    check("Threads 껍데기 제목은 진짜 제목 아님", !FullReview.hasRealTitle(placeholderThreads))
    check("Threads 껍데기 제목은 수동 검토 대상", FullReview.needsWork(placeholderThreads, includeFailed = true))
    check("Threads 썸네일 없음은 남은 미수집", FullReview.isIncomplete(placeholderThreads))
    check(
        "수동 WHERE 가 Threads 껍데기 제목을 잡는다",
        FullReview.whereSql(includeFailed = true).contains("LOWER(TRIM(title)) = 'threads'"),
    )
    val fromShareGoogle = reviewLink(
        "threads2",
        url = "https://share.google/Yg6DgrBUOQAnccj1k",
        title = "",
        imageUrl = "",
        fetchedAt = 0L,
    )
    check("share.google 로 남은 Threads 링크도 검토 대상", FullReview.needsWork(fromShareGoogle, includeFailed = true))

    // ------------------------------------------------ DB v10: 기존 Threads 행 다시 수집
    val threadsSql = SchemaUpgrade.threadsStatements()
    check(
        "DB v10 Threads 행 다시 수집",
        threadsSql.size == 1 &&
            threadsSql[0].startsWith("UPDATE links SET fetched_at = 0, image_tried_at = 0") &&
            threadsSql[0].contains("'threads.com'") && threadsSql[0].contains("'threads.net'") &&
            threadsSql[0].contains("TRIM(image_url) = ''"),
        threadsSql.toString(),
    )

    // ------------------------------------------------ 1.8.4 `/share/...` 공유 주소
    check("공유 주소 threads.com/share", MetadataHeuristics.isThreadsShareUrl("https://threads.com/share/BABix4Ssz9"))
    check(
        "공유 주소 www.threads.net/share",
        MetadataHeuristics.isThreadsShareUrl("https://www.threads.net/share/BABix4Ssz9"),
    )
    check(
        "공유 주소에 추적 파라미터가 붙어도 알아봄",
        MetadataHeuristics.isThreadsShareUrl("https://www.threads.com/share/BABix4Ssz9?xmt=AQG0abc"),
    )
    check(
        "글 주소는 공유 주소 아님",
        !MetadataHeuristics.isThreadsShareUrl("https://www.threads.com/@choi.openai/post/Dgtx35VEdhc"),
    )
    check(
        "프로필은 공유 주소 아님",
        !MetadataHeuristics.isThreadsShareUrl("https://www.threads.com/@choi.openai"),
    )
    check("글쓴이·글번호 없는 share 는 아님", !MetadataHeuristics.isThreadsShareUrl("https://www.threads.com/share"))
    check("다른 사이트 share 는 아님", !MetadataHeuristics.isThreadsShareUrl("https://example.com/share/BABix4Ssz9"))
    eq(
        "공유 주소는 짧은 글 주소가 없음",
        "",
        MetadataHeuristics.threadsCanonicalUrl("https://threads.com/share/BABix4Ssz9"),
    )
    check("공유 주소는 아직 풀리지 않은 주소", FullReview.isUnresolvedShare("https://threads.com/share/BABix4Ssz9"))
    check(
        "글 주소는 풀린 주소",
        !FullReview.isUnresolvedShare("https://www.threads.com/@choi.openai/post/Dgtx35VEdhc"),
    )

    // 공유 주소로 남은 행이 검토 대상에 들어오는지 / 다 채운 행은 빠지는지
    val shareEmpty = reviewLink(
        "share-empty",
        url = "https://threads.com/share/BABix4Ssz9",
        title = "",
        imageUrl = "",
        fetchedAt = 5_000L,
        imageTriedAt = 5_000L,
    )
    check("공유 주소 미수집은 수동 검토 대상", FullReview.needsWork(shareEmpty, includeFailed = true))
    check("공유 주소 미수집은 자동 검토 대상", FullReview.needsWork(shareEmpty.copy(imageTriedAt = 0L)))
    check("공유 주소 미수집은 남은 미수집", FullReview.isIncomplete(shareEmpty))
    check(
        "자동 WHERE 가 공유 주소를 잡는다",
        FullReview.whereSql(includeFailed = false).contains("%://www.threads.com/share/%"),
        FullReview.whereSql(includeFailed = false),
    )
    check(
        "수동 WHERE 도 공유 주소를 잡는다",
        FullReview.whereSql(includeFailed = true).contains("%://www.threads.net/share/%"),
        FullReview.whereSql(includeFailed = true),
    )
    // 크롤러가 리다이렉트를 못 따라가 제목·썸네일만 받은 행: 앱을 열 때마다 다시 열지 않는다.
    val shareFilled = reviewLink(
        "share-filled",
        url = "https://threads.com/share/BABix4Ssz9",
        title = "클로드 코드 안티패턴 정리",
        imageUrl = "https://scontent.example/1.jpg",
        fetchedAt = 5_000L,
    )
    check("제목·썸네일을 받은 공유 주소는 자동 검토에서 빠짐", !FullReview.needsWork(shareFilled))
    check("제목·썸네일을 받은 공유 주소는 수동 검토에도 안 들어감", !FullReview.needsWork(shareFilled, includeFailed = true))
    check("제목·썸네일을 받은 공유 주소는 남은 미수집 아님", !FullReview.isIncomplete(shareFilled))

    // 공유 주소가 글 주소로 바뀌면(리다이렉트) url 자체를 짧은 글 주소로 쓴다.
    eq(
        "공유 주소가 글 주소로 바뀜",
        "https://threads.com/@choi.openai/post/Dgtx35VEdhc",
        UrlCanonical.replacement(
            "https://threads.com/share/BABix4Ssz9",
            "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
            "클로드 코드 안티패턴 정리",
        ),
    )
    check(
        "공유 주소가 그대로 끝나면 url 을 바꾸지 않음",
        UrlCanonical.replacement("https://threads.com/share/BABix4Ssz9", "https://threads.com/share/BABix4Ssz9") == null,
    )

    // 신고문: 풀리지 않은 공유 주소는 '단축 주소 미해결'로 짚어 준다.
    val shareReport = reportLink("share-report", url = "https://threads.com/share/BABix4Ssz9", title = "", imageUrl = "")
    check(
        "공유 주소는 단축 주소 미해결",
        ErrorReport.status(shareReport).contains("단축 주소 미해결"),
        ErrorReport.status(shareReport),
    )
    val resolvedShareReport = reportLink(
        "share-report-resolved",
        url = "https://threads.com/share/BABix4Ssz9",
        resolvedUrl = "https://www.threads.com/@choi.openai/post/Dgtx35VEdhc",
        title = "클로드 코드 안티패턴 정리",
    )
    check(
        "글 주소로 풀린 공유 주소는 미해결 아님",
        !ErrorReport.status(resolvedShareReport).contains("단축 주소 미해결"),
        ErrorReport.status(resolvedShareReport),
    )

    // ------------------------------------------------ DB v11: 공유 주소 행 다시 수집
    val shareSql = SchemaUpgrade.threadsShareStatements()
    check(
        "DB v11 공유 주소 다시 수집",
        shareSql.size == 1 &&
            shareSql[0].startsWith("UPDATE links SET fetched_at = 0, image_tried_at = 0") &&
            shareSql[0].contains("%://threads.com/share/%") &&
            shareSql[0].contains("%://www.threads.net/share/%") &&
            shareSql[0].contains("LOWER(TRIM(title)) = 'threads'") &&
            shareSql[0].contains("TRIM(image_url) = ''"),
        shareSql.toString(),
    )
}

// ================================================================ 1.8.4 붙여넣기로 링크 추가

private fun runPasteLinksTests() {
    check("주소 하나", PasteLinks.hasUrl("https://example.com/a"))
    check("글 안의 주소", PasteLinks.hasUrl("이거 봐 https://example.com/a 좋더라"))
    check("주소 없음", !PasteLinks.hasUrl("링크가 없는 그냥 메모"))
    check("빈 글", !PasteLinks.hasUrl("   "))

    eq("한 줄 주소", listOf("https://example.com/a"), PasteLinks.urls("https://example.com/a"))
    eq(
        "여러 줄 주소 둘",
        listOf("https://example.com/a", "https://example.com/b"),
        PasteLinks.urls("https://example.com/a\nhttps://example.com/b"),
    )
    eq(
        "같은 주소는 한 번",
        listOf("https://example.com/a"),
        PasteLinks.urls("https://example.com/a\nhttps://example.com/a/"),
    )
    eq(
        "www·추적 파라미터 정리",
        listOf("https://example.com/a"),
        PasteLinks.urls("https://www.example.com/a?utm_source=kakao"),
    )
    eq("문장 끝 마침표", listOf("https://example.com/a"), PasteLinks.urls("여기 https://example.com/a. 그리고"))
    eq("따옴표", listOf("https://example.com/a"), PasteLinks.urls("\"https://example.com/a\""))
    eq("http 도 받음", listOf("http://example.com/a"), PasteLinks.urls("http://example.com/a"))
    eq("주소 없으면 빈 목록", emptyList<String>(), PasteLinks.urls("그냥 글"))

    eq("개수 안내 1", "링크 1개", PasteLinks.countLabel("https://example.com/a"))
    eq("개수 안내 2", "링크 2개", PasteLinks.countLabel("https://example.com/a https://example.com/b"))
    eq("개수 안내 없음", "", PasteLinks.countLabel("글"))
    eq("추가 단추 1", "추가", PasteLinks.addLabel("https://example.com/a"))
    eq("추가 단추 2", "링크 2개 추가", PasteLinks.addLabel("https://example.com/a https://example.com/b"))
}

// ================================================================ 1.8.6 썸네일 캐시 키·불러오기 판단

/**
 * 게시물을 옮길 때 이전 게시물 그림이 남던 1.8.6 버그의 나머지 절반.
 * 그림은 주소로만 찾으므로, 주소가 다르면 캐시 이름도 달라야 한다.
 */
private fun runThumbnailKeyTests() {
    val a = "https://example.com/a.png"
    val b = "https://example.com/b.png"

    eq("같은 주소는 같은 캐시 이름", ThumbnailKey.cacheFileName(a), ThumbnailKey.cacheFileName(a))
    check("다른 주소는 다른 캐시 이름", ThumbnailKey.cacheFileName(a) != ThumbnailKey.cacheFileName(b))
    check(
        "주소 한 글자 차이도 다른 캐시 이름",
        ThumbnailKey.cacheFileName("https://example.com/img/1.png") !=
            ThumbnailKey.cacheFileName("https://example.com/img/2.png"),
    )
    check(
        "추적 값이 붙은 주소도 다른 캐시 이름",
        ThumbnailKey.cacheFileName(a) != ThumbnailKey.cacheFileName("$a?s=1"),
    )

    val name = ThumbnailKey.cacheFileName(a)
    eq("캐시 이름 길이(32자 hex + .img)", 36, name.length)
    check(
        "캐시 이름은 hex 32자와 .img",
        name.endsWith(".img") && name.dropLast(4).all { it in "0123456789abcdef" },
    )
    eq("빈 주소도 이름을 만든다", 36, ThumbnailKey.cacheFileName("").length)
    eq(
        "64개 주소의 이름이 겹치지 않음",
        64,
        (1..64).map { ThumbnailKey.cacheFileName("https://example.com/img/$it.png") }.toSet().size,
    )

    check("빈 주소는 불러오지 않음", !ThumbnailKey.shouldLoad("", null))
    check("공백 주소는 불러오지 않음", !ThumbnailKey.shouldLoad("   ", null))
    check("그림이 없으면 불러옴", ThumbnailKey.shouldLoad(a, null))
    check("그림이 있으면 다시 안 불러옴", !ThumbnailKey.shouldLoad(a, "이미 그린 그림"))
}

// ================================================================ 1.8.7 Instagram

/**
 * Meta 크롤러 UA(`facebookexternalhit/1.1`)에게 인스타그램이 돌려준 head 의 핵심 태그.
 *
 * 2026-12-12 에 `https://www.instagram.com/share/BAkJ3NgEym` 이
 * `http://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/` 로 풀린 실제 응답에서 옮겼다.
 * 인스타그램은 한글을 `&#xc870;` 같은 16진수 엔티티로 보낸다.
 */
private const val INSTAGRAM_CRAWLER_HTML = """<html><head>
<title>Instagram</title>
<meta name="twitter:card" content="summary_large_image" />
<meta name="twitter:image" content="https://scontent-sea5-1.cdninstagram.com/v/t51.82787-15/957871961_n.jpg?stp=cmp1_dst-jpg&amp;_nc_cat=111&amp;_nc_sid=18de74" />
<meta name="twitter:title" content="&#xc870;&#xcf54;&#xb529; (&#064;youtubejocoding) &#x2022; Instagram &#xb9b4;&#xc2a4;" />
<meta property="og:site_name" content="Instagram" />
<meta property="og:title" content="Instagram&#xc758; &#xc870;&#xcf54;&#xb529;&#xb2d8; : &quot;&#xc564;&#xd2b8;&#xb85c;&#xd53d;&#xc774; &#xacf5;&#xac1c;&#xd55c; LLM &#xc131;&#xb2a5; &#xb192;&#xc5ec;&#xc8fc;&#xb294; &#xc624;&#xd508;&#xc18c;&#xc2a4;&quot;" />
<meta property="og:image" content="https://scontent-sea5-1.cdninstagram.com/v/t51.82787-15/957871961_n.jpg?stp=cmp1_dst-jpg&amp;_nc_cat=111&amp;_nc_sid=18de74" />
<meta property="og:url" content="https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/" />
<meta property="og:description" content="172 likes, 6 comments - youtubejocoding - December 11, 2026: &quot;&#xc564;&#xd2b8;&#xb85c;&#xd53d;&#xc774; &#xacf5;&#xac1c;&#xd55c; LLM &#xc131;&#xb2a5; &#xb192;&#xc5ec;&#xc8fc;&#xb294; &#xc624;&#xd508;&#xc18c;&#xc2a4;&quot;. " />
</head><body></body></html>"""

/** 같은 게시물을 영어 응답으로 받았을 때(`조코딩 on Instagram: "…"`). */
private const val INSTAGRAM_CRAWLER_HTML_EN = """<html><head>
<title>Instagram</title>
<meta name="twitter:title" content="&#xc870;&#xcf54;&#xb529; (&#064;youtubejocoding) &#x2022; Instagram reel" />
<meta property="og:title" content="&#xc870;&#xcf54;&#xb529; on Instagram: &quot;&#xc564;&#xd2b8;&#xb85c;&#xd53d;&#xc774; &#xacf5;&#xac1c;&#xd55c; LLM &#xc131;&#xb2a5; &#xb192;&#xc5ec;&#xc8fc;&#xb294; &#xc624;&#xd508;&#xc18c;&#xc2a4;&quot;" />
<meta property="og:image" content="https://scontent-sea5-1.cdninstagram.com/v/t51.82787-15/957871961_n.jpg?stp=cmp1_dst-jpg&amp;_nc_cat=111&amp;_nc_sid=18de74" />
<meta property="og:url" content="https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/" />
<meta property="og:description" content="172 likes, 6 comments - youtubejocoding on December 11, 2026: &quot;&#xc564;&#xd2b8;&#xb85c;&#xd53d;&#xc774; &#xacf5;&#xac1c;&#xd55c; LLM &#xc131;&#xb2a5; &#xb192;&#xc5ec;&#xc8fc;&#xb294; &#xc624;&#xd508;&#xc18c;&#xc2a4;&quot;. " />
</head><body></body></html>"""

/** 일반 브라우저 UA 에게 오는 껍데기. 제목만 `Instagram` 이고 og 태그가 없다. */
private const val INSTAGRAM_SHELL_HTML = """<html><head><title>Instagram</title></head><body></body></html>"""

/** 본문 없이 이미지만 오는 응답(사진 설명이 비었을 때). */
private const val INSTAGRAM_IMAGE_ONLY_HTML = """<html><head>
<title>Instagram</title>
<meta property="og:title" content="Instagram" />
<meta property="og:image" content="https://scontent-sea5-1.cdninstagram.com/v/t51/only.jpg" />
<meta property="og:url" content="https://www.instagram.com/youtubejocoding/p/DgzsFBqOtEP/" />
</head><body></body></html>"""

private fun runInstagramTests() {
    // ------------------------------------------------ 인스타그램 호스트·게시물 주소
    check("인스타그램 호스트", MetadataHeuristics.isInstagramHost("instagram.com"))
    check("인스타그램 호스트 www", MetadataHeuristics.isInstagramHost("www.instagram.com"))
    check("인스타그램 호스트 m", MetadataHeuristics.isInstagramHost("m.instagram.com"))
    check("l.instagram.com 은 인스타그램 페이지 아님", !MetadataHeuristics.isInstagramHost("l.instagram.com"))
    check("Threads 는 인스타그램 아님", !MetadataHeuristics.isInstagramHost("threads.com"))

    val reel = MetadataHeuristics.instagramPost("https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/")
    eq("릴스 글쓴이", "youtubejocoding", reel?.handle)
    eq("릴스 종류", "reel", reel?.kind)
    eq("릴스 코드", "DgzsFBqOtEP", reel?.code)
    val photo = MetadataHeuristics.instagramPost("https://instagram.com/p/DgzsFBqOtEP/?igsh=abc123")
    eq("사진 글 종류", "p", photo?.kind)
    eq("사진 글 코드(쿼리 제거)", "DgzsFBqOtEP", photo?.code)
    eq("글쓴이 없는 짧은 게시물 주소도 게시물", "DgzsFBqOtEP", MetadataHeuristics.instagramPost("https://www.instagram.com/reel/DgzsFBqOtEP/")?.code)
    check("프로필은 게시물 아님", MetadataHeuristics.instagramPost("https://www.instagram.com/youtubejocoding/") == null)
    check("탐색 탭은 게시물 아님", MetadataHeuristics.instagramPost("https://www.instagram.com/explore/tags/ai/") == null)
    check("릴스 오디오 목록은 게시물 아님", MetadataHeuristics.instagramPost("https://www.instagram.com/reels/audio/1234/") == null)
    check("공유 주소는 게시물 아님", MetadataHeuristics.instagramPost("https://www.instagram.com/share/BAkJ3NgEym") == null)

    check("공유 주소", MetadataHeuristics.isInstagramShareUrl("https://www.instagram.com/share/BAkJ3NgEym"))
    check("게시물 주소는 공유 주소 아님", !MetadataHeuristics.isInstagramShareUrl("https://www.instagram.com/reel/DgzsFBqOtEP/"))
    check("다른 사이트는 공유 주소 아님", !MetadataHeuristics.isInstagramShareUrl("https://www.threads.com/share/BAkJ3NgEym"))

    eq(
        "게시물 주소는 짧게",
        "https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/",
        MetadataHeuristics.instagramCanonicalUrl("https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/?igsh=abc"),
    )
    eq(
        "글쓴이 없는 주소도 같은 게시물",
        "https://www.instagram.com/reel/DgzsFBqOtEP/",
        MetadataHeuristics.instagramCanonicalUrl("https://instagram.com/reel/DgzsFBqOtEP/"),
    )
    eq("공유 주소의 정규 주소는 없음", "", MetadataHeuristics.instagramCanonicalUrl("https://www.instagram.com/share/BAkJ3NgEym"))

    // ------------------------------------------------ 크롤러 head 해석
    val ko = MetadataHeuristics.parseInstagramHtml(INSTAGRAM_CRAWLER_HTML, "https://www.instagram.com/reel/DgzsFBqOtEP/")
    eq("카드 제목은 본문(ko)", "앤트로픽이 공개한 LLM 성능 높여주는 오픈소스", ko?.title)
    eq("글쓴이 표기", "조코딩 (@youtubejocoding)", ko?.author)
    eq("설명에 글쓴이·좋아요·날짜", "조코딩 (@youtubejocoding) · 172 likes, 6 comments - December 11, 2026", ko?.description)
    eq("게시물 주소(og:url)", "https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/", ko?.canonicalUrl)
    check(
        "og:image 엔티티(&amp;) 풀기",
        ko?.imageUrl == "https://scontent-sea5-1.cdninstagram.com/v/t51.82787-15/957871961_n.jpg?stp=cmp1_dst-jpg&_nc_cat=111&_nc_sid=18de74",
    )
    eq("제목은 껍데기가 아님", false, MetadataHeuristics.isPlaceholderTitle(ko?.title.orEmpty(), "https://instagram.com"))

    val en = MetadataHeuristics.parseInstagramHtml(INSTAGRAM_CRAWLER_HTML_EN, "https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/")
    eq("영어 응답도 같은 제목", ko?.title, en?.title)
    eq("영어 응답도 같은 글쓴이", ko?.author, en?.author)
    eq("영어 응답 설명의 날짜 연결", "조코딩 (@youtubejocoding) · 172 likes, 6 comments · December 11, 2026", en?.description)

    check("껍데기 HTML 은 null", MetadataHeuristics.parseInstagramHtml(INSTAGRAM_SHELL_HTML, "https://www.instagram.com/share/BAkJ3NgEym") == null)
    check("빈 HTML 은 null", MetadataHeuristics.parseInstagramHtml("", "https://www.instagram.com/reel/DgzsFBqOtEP/") == null)

    val imageOnly = MetadataHeuristics.parseInstagramHtml(INSTAGRAM_IMAGE_ONLY_HTML, "https://www.instagram.com/youtubejocoding/p/DgzsFBqOtEP/")
    check("본문 없어도 이미지·주소는 남김", imageOnly != null)
    eq("본문 없으면 제목은 빈 값", "", imageOnly?.title.orEmpty())
    eq("본문 없으면 사진 글 주소", "https://www.instagram.com/youtubejocoding/p/DgzsFBqOtEP/", imageOnly?.canonicalUrl)

    // ------------------------------------------------ 저장 주소·출처
    eq(
        "og:url 을 정리한 주소",
        "https://instagram.com/youtubejocoding/reel/DgzsFBqOtEP",
        UrlUtils.normalize(ko?.canonicalUrl.orEmpty()),
    )
    eq(
        "공유 주소는 게시물 주소로 바뀜",
        "https://instagram.com/youtubejocoding/reel/DgzsFBqOtEP",
        UrlUtils.normalize(
            UrlCanonical.replacement(
                "https://instagram.com/share/BAkJ3NgEym",
                ko?.canonicalUrl.orEmpty(),
                ko?.title.orEmpty(),
            ).orEmpty(),
        ),
    )
    eq("출처 표기", "Instagram", UrlUtils.sourceFromUrl("https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/"))
    eq("분류는 커뮤니티·SNS", "커뮤니티·SNS", UrlUtils.categoryFor("Instagram", "instagram.com", "앤트로픽 릴스"))

    // ------------------------------------------------ DB v12 되돌리기
    val sql = SchemaUpgrade.instagramStatements("links").joinToString("\n")
    check("v12 는 인스타그램 행만 다시 수집", sql.contains("'instagram.com'") && sql.contains("'www.instagram.com'"))
    check("v12 는 제목·썸네일 실패를 되돌림", sql.contains("fetched_at = 0") && sql.contains("image_tried_at = 0"))
    check("v12 는 껍데기 제목도 잡음", sql.contains("'instagram'") && sql.contains("'인스타그램'"))
}

// ================================================================ 1.8.8 로그인 벽·차단/오류 화면

/**
 * 로그인 벽·차단/오류 화면을 **사이트별 예외가 아니라 공통 규칙**으로 다루는지 확인한다.
 *
 * 실제 사슬(2026-12-15 이 작업 환경에서 확인):
 *   `https://naver.me/FlBCOmXW`
 *     → 307 → `https://m.smartstore.naver.com/maybomnal/products/13736361827?NaPm=…`
 *     → 307 → `https://nid.naver.com/nidlogin.login?url=…`  (제목 `NAVER 로그인`)
 * 서버 회선에서는 스마트스토어 상품 페이지도 429/로그인으로 튕겨 제목을 확인하지 못했다.
 * 실기기(국내 회선)에서는 WebView 폴백이 상품명을 받는다.
 */
private const val WALL_SHORT_URL = "https://naver.me/FlBCOmXW"
private const val WALL_STORE_URL = "https://m.smartstore.naver.com/maybomnal/products/13736361827"
private const val WALL_LOGIN_URL = "https://nid.naver.com/nidlogin.login?url=" +
    "https%3A%2F%2Fm.smartstore.naver.com%2Fmaybomnal%2Fproducts%2F13736361827%3F" +
    "NaPm%3Dct%253Dmxngw4zd%257Cci%253DERa1d8c2b8"
private const val WALL_ERROR_TITLE = "[에러] 에러페이지 - 시스템오류"

private fun runLoginWallTests() {
    // ------------------------------------------------ 짧은 주소
    check("naver.me 는 리다이렉트 껍데기", MetadataHeuristics.isRedirectWrapper(WALL_SHORT_URL))
    check("naver.me 는 단축 주소", UrlCanonical.isShortener(WALL_SHORT_URL))
    check("naver.me 는 검토 대상 껍데기", FullReview.isWrapper(WALL_SHORT_URL))
    check("목적지 주소는 껍데기 아님", !MetadataHeuristics.isRedirectWrapper(WALL_STORE_URL))
    eq("naver.me 는 그대로 저장", "https://naver.me/FlBCOmXW", UrlUtils.normalize(WALL_SHORT_URL))

    // ------------------------------------------------ 벽 판정(주소)
    check("nid.naver.com 로그인 주소는 벽", MetadataHeuristics.isLoginWallUrl(WALL_LOGIN_URL))
    check("nidlogin 경로도 벽", MetadataHeuristics.isLoginWallUrl("https://nid.naver.com/nidlogin.login"))
    check(
        "구글 signin 은 벽",
        MetadataHeuristics.isLoginWallUrl("https://accounts.google.com/signin/v2/identifier?flowName=GlifWebSignIn"),
    )
    check("github /login 은 벽", MetadataHeuristics.isLoginWallUrl("https://github.com/login?return_to=%2Fissues"))
    check("/auth/ 경로는 벽", MetadataHeuristics.isLoginWallUrl("https://example.com/auth/callback?code=x"))
    check("스마트스토어 상품은 벽 아님", !MetadataHeuristics.isLoginWallUrl(WALL_STORE_URL))
    check("보통 글은 벽 아님", !MetadataHeuristics.isLoginWallUrl("https://example.com/posts/42"))
    check("네이버 블로그 글은 벽 아님", !MetadataHeuristics.isLoginWallUrl("https://blog.naver.com/someone/223456789"))
    check("UrlCanonical.isWall 도 같은 판정", UrlCanonical.isWall(WALL_LOGIN_URL) && !UrlCanonical.isWall(WALL_STORE_URL))

    // ------------------------------------------------ 벽 판정(제목)
    check("NAVER 로그인 은 껍데기 제목", MetadataHeuristics.isLoginWallTitle("NAVER 로그인"))
    check("네이버 로그인 은 껍데기 제목", MetadataHeuristics.isLoginWallTitle("네이버 로그인"))
    check("네이버 : 로그인 은 껍데기 제목", MetadataHeuristics.isLoginWallTitle("네이버 : 로그인"))
    check("로그인 은 껍데기 제목", MetadataHeuristics.isLoginWallTitle("로그인"))
    check("Sign in 은 껍데기 제목", MetadataHeuristics.isLoginWallTitle("Sign in"))
    check("인스타 로그인 껍데기", MetadataHeuristics.isLoginWallTitle("Instagram 로그인 • Instagram"))
    check("시스템오류 에러페이지는 껍데기", MetadataHeuristics.isLoginWallTitle(WALL_ERROR_TITLE))
    check("본문 제목은 벽 아님(쿠팡 로그인 오류)", !MetadataHeuristics.isLoginWallTitle("쿠팡 로그인 오류 해결법"))
    check("본문 제목은 벽 아님(로그인 없이 보기)", !MetadataHeuristics.isLoginWallTitle("로그인 없이 네이버 블로그 보기"))
    check("상품명은 벽 아님", !MetadataHeuristics.isLoginWallTitle("마이봄날 안전 도어가드 후기"))
    check("빈 제목은 벽 아님", !MetadataHeuristics.isLoginWallTitle(""))
    // 넓은 규칙(주소 교체·폴백)과 좁은 규칙(제목 지우기)을 나눠 둔다.
    check("captcha 든 기술 글 제목은 지우지 않음", !MetadataHeuristics.isLoginShellTitle("reCAPTCHA 적용기"))
    check("같은 제목도 주소 판단에는 넓게", MetadataHeuristics.isLoginWallTitle("reCAPTCHA 적용기"))
    check("404 제목은 주소 판단에서 벽", MetadataHeuristics.isLoginWallTitle("페이지를 찾을 수 없습니다"))
    check(
        "404 제목이면 주소도 안 바꿈",
        UrlCanonical.isWall("https://example.com/gone", "페이지를 찾을 수 없습니다"),
    )
    check("본문 제목은 껍데기 아님(좁은 규칙)", !MetadataHeuristics.isLoginShellTitle("쿠팡 로그인 오류 해결법"))

    check("제목 껍데기 판정에 벽 규칙 포함", MetadataHeuristics.isPlaceholderTitle("NAVER 로그인", WALL_LOGIN_URL))
    check("짧은 주소에 붙은 로그인 제목도 껍데기", MetadataHeuristics.isPlaceholderTitle("네이버 : 로그인", WALL_SHORT_URL))
    check("오류 페이지 제목도 껍데기", MetadataHeuristics.isPlaceholderTitle(WALL_ERROR_TITLE, WALL_STORE_URL))
    check("최종 주소가 로그인 화면이면 제목 무관", MetadataHeuristics.isPlaceholderTitle("마이봄날 안전 도어가드", WALL_LOGIN_URL))
    check("상품명은 껍데기 아님", !MetadataHeuristics.isPlaceholderTitle("마이봄날 안전 도어가드", WALL_STORE_URL))
    check(
        "로그인 낱말이 든 본문 제목은 껍데기 아님",
        !MetadataHeuristics.isPlaceholderTitle("쿠팡 로그인 오류 해결법", "https://example.com/a"),
    )
    eq("NAVER 로그인 은 제목으로 저장 안 함", false, MetadataHeuristics.shouldReplaceTitle("", 0L, "NAVER 로그인", WALL_LOGIN_URL))
    eq("진짜 상품명은 제목으로 저장", true, MetadataHeuristics.shouldReplaceTitle("", 0L, "마이봄날 안전 도어가드", WALL_STORE_URL))

    // ------------------------------------------------ 목적지 복원
    val restored = MetadataHeuristics.destinationUrl(WALL_LOGIN_URL)
    check("로그인 벽에서 목적지 복원", restored != null && restored.startsWith(WALL_STORE_URL))
    eq("복원한 목적지의 추적 파라미터 정리", WALL_STORE_URL, UrlUtils.normalize(restored.orEmpty()))
    eq(
        "continue 파라미터 복원",
        "https://mail.google.com/mail/u/0/",
        MetadataHeuristics.destinationUrl(
            "https://accounts.google.com/signin/oauth?continue=https%3A%2F%2Fmail.google.com%2Fmail%2Fu%2F0%2F",
        ),
    )
    eq(
        "redirect_url 파라미터 복원",
        "https://example.com/post/1",
        MetadataHeuristics.destinationUrl("https://example.com/login?redirect_url=https%3A%2F%2Fexample.com%2Fpost%2F1"),
    )
    eq(
        "두 번 인코딩된 목적지도 복원",
        "https://example.com/post/1",
        MetadataHeuristics.destinationUrl("https://nid.naver.com/nidlogin.login?url=https%253A%252F%252Fexample.com%252Fpost%252F1"),
    )
    check("벽이 아닌 주소의 url 쿼리는 무시", MetadataHeuristics.destinationUrl(WALL_STORE_URL) == null)
    check(
        "벽이 아닌 일반 페이지의 url 쿼리도 무시",
        MetadataHeuristics.destinationUrl("https://example.com/watch?url=https%3A%2F%2Fexample.com%2F2") == null,
    )
    check("목적지 없는 로그인 주소", MetadataHeuristics.destinationUrl("https://nid.naver.com/nidlogin.login") == null)
    check(
        "상대 경로 목적지는 복원 안 함",
        MetadataHeuristics.destinationUrl("https://nid.naver.com/nidlogin.login?url=%2Fmy%2Fpage") == null,
    )
    check(
        "목적지가 또 로그인 벽이면 복원 안 함",
        MetadataHeuristics.destinationUrl(
            "https://nid.naver.com/nidlogin.login?url=https%3A%2F%2Fnid.naver.com%2Fnidlogin.login%3Furl%3Dx",
        ) == null,
    )

    // ------------------------------------------------ 주소 교체
    check("로그인 주소로는 url 교체 안 함", UrlCanonical.replacement(WALL_SHORT_URL, WALL_LOGIN_URL, "") == null)
    check(
        "로그인 제목이면 url 교체 안 함",
        UrlCanonical.replacement(WALL_SHORT_URL, WALL_LOGIN_URL, "NAVER 로그인") == null,
    )
    eq("목적지를 복원하면 url 교체", WALL_STORE_URL, UrlCanonical.replacement(WALL_SHORT_URL, WALL_STORE_URL, ""))
    check(
        "목적지에 오류 페이지만 왔으면 url 교체 안 함",
        UrlCanonical.replacement(WALL_SHORT_URL, WALL_STORE_URL, WALL_ERROR_TITLE) == null,
    )

    // ------------------------------------------------ WebView 폴백
    check("짧은 주소는 브라우저 폴백", MetadataHeuristics.needsBrowser(WALL_SHORT_URL, WALL_LOGIN_URL, ""))
    check("스마트스토어 빈 제목은 브라우저 폴백", MetadataHeuristics.needsBrowser(WALL_STORE_URL, WALL_STORE_URL, ""))
    check(
        "스마트스토어 오류 페이지는 브라우저 폴백",
        MetadataHeuristics.needsBrowser(WALL_STORE_URL, WALL_STORE_URL, WALL_ERROR_TITLE),
    )
    check(
        "다른 사이트 로그인 화면도 브라우저 폴백",
        MetadataHeuristics.needsBrowser("https://example.com/login", "https://example.com/login", "로그인"),
    )
    check(
        "진짜 제목이 있는 보통 글은 폴백 안 함",
        !MetadataHeuristics.needsBrowser("https://example.com/post/1", "https://example.com/post/1", "논문 제목"),
    )

    // ------------------------------------------------ 기존 카드 재수집
    val broken = Link(
        id = "1",
        url = WALL_SHORT_URL,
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
    check("가짜 제목은 진짜 제목 아님", !FullReview.hasRealTitle(broken))
    check("가짜 제목 카드는 미완료", FullReview.isIncomplete(broken))
    check("실패 표시가 있으면 자동 검토에서는 빠짐", !FullReview.needsWork(broken, includeFailed = false))
    check("수동 검토에는 잡힘", FullReview.needsWork(broken, includeFailed = true))
    check("DB v13 이후에는 자동 검토에 잡힘", FullReview.needsWork(broken.copy(imageTriedAt = 0L, fetchedAt = 0L)))

    val auto = FullReview.whereSql(includeFailed = false)
    check("자동 검토 SQL 이 껍데기 제목을 고름", auto.contains("LOWER(TRIM(title)) = 'naver 로그인'"))
    check("자동 검토 SQL 도 실패 표시를 존중", auto.contains("image_tried_at = 0"))
    val manual = FullReview.whereSql(includeFailed = true)
    check("수동 검토 SQL 도 껍데기 제목을 고름", manual.contains("LOWER(TRIM(title)) = '[에러] 에러페이지 - 시스템오류'"))

    // ------------------------------------------------ DB v13
    val sql = SchemaUpgrade.wallTitleStatements("links").joinToString("\n")
    check("v13 은 제목·썸네일 실패를 되돌림", sql.contains("fetched_at = 0") && sql.contains("image_tried_at = 0"))
    check("v13 은 네이버 단축·로그인 행도 되돌림", sql.contains("'naver.me'") && sql.contains("'nid.naver.com'"))
    check("v13 은 껍데기 제목을 되돌림", sql.contains("LOWER(TRIM(title)) = 'naver 로그인'"))
    check("v13 은 에러페이지 제목도 되돌림", sql.contains("LOWER(TRIM(title)) = '[에러] 에러페이지 - 시스템오류'"))
}
