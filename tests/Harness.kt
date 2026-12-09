package com.linkdeck.app.data

/**
 * 유튜브 요약 순수 로직 JVM 테스트 하네스.
 *
 * 안드로이드에 의존하지 않는 파일만 컴파일해 검증한다:
 *   data/MiniJson.kt, data/YouTubeParsing.kt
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

    println()
    println("결과: 통과 $passed · 실패 $failed")
    if (failed > 0) kotlin.system.exitProcess(1)
}
