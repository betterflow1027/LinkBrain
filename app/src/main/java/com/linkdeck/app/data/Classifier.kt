package com.linkdeck.app.data

import android.net.Uri

/** 사용자가 직접 추가한 자동 분류 규칙. */
data class ClassifyRule(
    val id: String,
    val keyword: String,
    val category: String,
    val enabled: Boolean = true,
    val createdAt: Long = 0L,
)

/**
 * 온디바이스 자동 분류기.
 *
 * 1단계 — 도메인/경로 규칙: 어디에서 온 링크인지로 큰 갈래를 정한다.
 * 2단계 — 제목·설명 키워드 규칙: 무슨 내용인지로 갈래를 보정하고 세부 태그를 붙인다.
 * 마지막 — 사용자 규칙: 키워드가 걸리면 사용자가 고른 카테고리로 덮어쓴다.
 *
 * 네트워크를 쓰지 않는다. 단축 링크(resolvedUrl)를 따라간 뒤에는 최종 도메인으로 다시 분류한다.
 */
object Classifier {

    data class Result(val category: String, val tags: List<String>)

    val CATEGORIES = listOf(
        "AI·에이전트",
        "개발·오픈소스",
        "아티클·블로그",
        "영상",
        "커뮤니티·SNS",
        "뉴스",
        "금융·주식",
        "쇼핑",
        "여행",
        "건강·운동",
        "학습·강의",
        "디자인",
        "기타",
    )

    fun classify(
        url: String,
        domain: String,
        title: String,
        description: String = "",
        source: String = "",
        rules: List<ClassifyRule> = emptyList(),
    ): Result {
        val host = (domain.ifBlank { UrlUtils.domainOf(url) }).lowercase().removePrefix("www.")
        val path = runCatching { Uri.parse(url).path.orEmpty() }.getOrDefault("").lowercase()
        val text = (title + " " + description).lowercase()
        val tags = LinkedHashSet<String>()
        var category: String? = null

        fun hostIs(vararg patterns: String) = patterns.any { host == it || host.endsWith(".$it") }

        // ---------------- 1단계: 도메인/경로
        when {
            hostIs("youtube.com", "youtu.be") -> {
                category = "영상"; tags += "YouTube"
                if (path.startsWith("/shorts")) tags += "Shorts"
                if (path.startsWith("/playlist")) tags += "재생목록"
            }
            hostIs("github.com", "gitlab.com", "github.blog", "gist.github.com") -> {
                category = "개발·오픈소스"; tags += "GitHub"
                if (path.contains("/blob/") || path.contains("/tree/")) tags += "코드"
                if (path.contains("/issues")) tags += "이슈"
            }
            hostIs("news.hada.io") -> { category = "개발·오픈소스"; tags += "GeekNews" }
            hostIs("wikidocs.net") -> { category = "개발·오픈소스"; tags += "WikiDocs" }
            hostIs("pytorch.kr") -> { category = "개발·오픈소스"; tags += "파이토치" }
            hostIs("stackoverflow.com", "stackexchange.com") -> { category = "개발·오픈소스"; tags += "Q&A" }
            hostIs("x.com", "twitter.com", "threads.com", "threads.net") -> {
                category = "커뮤니티·SNS"
            }
            hostIs("reddit.com", "redd.it") -> { category = "커뮤니티·SNS"; tags += "Reddit" }
            hostIs("dcinside.com", "arca.live", "clien.net", "ppomppu.co.kr", "theqoo.net", "ruliweb.com") ->
                { category = "커뮤니티·SNS" }
            hostIs("brunch.co.kr") -> { category = "아티클·블로그"; tags += "브런치" }
            hostIs("blog.naver.com") -> { category = "아티클·블로그"; tags += "네이버 블로그" }
            hostIs("tistory.com") -> { category = "아티클·블로그"; tags += "티스토리" }
            hostIs("medium.com", "velog.io", "substack.com", "notion.site", "gpters.org", "okky.kr") ->
                { category = "아티클·블로그" }
            hostIs("news.naver.com", "n.news.naver.com", "yna.co.kr", "hankyung.com", "mk.co.kr",
                "chosun.com", "joongang.co.kr", "donga.com", "hani.co.kr", "khan.co.kr", "sedaily.com") ->
                { category = "뉴스" }
            hostIs("finance.naver.com", "investing.com", "kr.investing.com", "finance.yahoo.com",
                "toss.im", "kbsec.com", "kiwoom.com", "naver.com") && path.contains("finance") ->
                { category = "금융·주식"; tags += "금융" }
            hostIs("coupang.com", "smartstore.naver.com", "shopping.naver.com", "11st.co.kr",
                "gmarket.co.kr", "aliexpress.com", "amazon.com", "amazon.co.kr", "musinsa.com") ->
                { category = "쇼핑" }
            hostIs("booking.com", "airbnb.com", "agoda.com", "yanolja.com", "trip.com",
                "hotels.com", "expedia.com", "koreanair.com") -> { category = "여행" }
            hostIs("udemy.com", "coursera.org", "inflearn.com", "class101.net", "fastcampus.co.kr") ->
                { category = "학습·강의" }
            hostIs("dribbble.com", "behance.net", "figma.com") -> { category = "디자인" }
        }

        // ---------------- 2단계: 제목·설명 키워드 + 세부 태그
        fun has(vararg keys: String) = keys.any { containsWord(text, it) }

        if (has("ai", "에이전트", "agent", "llm", "gpt", "claude", "클로드", "제미나이", "gemini",
                "프롬프트", "prompt", "인공지능", "머신러닝", "딥러닝", "openai", "anthropic",
                "임베딩", "파인튜닝", "rag")) {
            tags += "AI"
            if (has("llm", "gpt", "claude", "gemini", "제미나이", "모델")) tags += "LLM"
            if (has("에이전트", "agent", "mcp")) tags += "에이전트"
            if (has("rag", "임베딩", "벡터")) tags += "RAG"
            if (category == null || category == "아티클·블로그" || category == "기타") {
                category = "AI·에이전트"
            }
        }
        if (has("오픈소스", "깃허브", "github", "리팩터링", "라이브러리", "프레임워크", "api", "sdk")) {
            tags += "개발"
            if (category == null || category == "기타") category = "개발·오픈소스"
        }
        if (has("클라우드", "aws", "gcp", "azure", "kubernetes", "쿠버네티스", "docker", "도커", "서버리스")) {
            tags += "인프라"
        }
        if (has("보안", "취약점", "해킹", "랜섬웨어", "cve", "제로데이")) tags += "보안"
        if (has("데이터", "데이터베이스", "sql", "pandas", "빅데이터", "통계")) tags += "데이터"
        if (has("디자인", "ux", "ui", "figma", "타이포", "브랜딩")) tags += "디자인"
        if (has("주식", "증시", "코스피", "코스닥", "나스닥", "배당", "주가", "실적")) {
            tags += "주식"
            if (category == null || category == "기타") category = "금융·주식"
        }
        if (has("부동산", "아파트", "청약", "전세")) tags += "부동산"
        if (has("여행", "hotel", "호텔", "항공", "숙소", "travel")) {
            tags += "여행"
            if (category == null || category == "기타") category = "여행"
        }
        if (has("건강", "운동", "러닝", "식단", "다이어트", "헬스")) {
            tags += "건강"
            if (category == null || category == "기타") category = "건강·운동"
        }
        if (has("레시피", "요리", "베이킹")) tags += "요리"
        if (has("게임", "gaming", "스팀")) tags += "게임"
        if (has("강의", "튜토리얼", "tutorial", "입문", "가이드", "로드맵")) {
            tags += "학습"
            if (category == null || category == "기타") category = "학습·강의"
        }
        if (has("뉴스", "속보", "발표", "출시")) tags += "뉴스"

        when (source) {
            "YouTube" -> { if (category == null) category = "영상"; tags += "YouTube" }
            "X", "Threads", "Reddit" -> if (category == null) category = "커뮤니티·SNS"
            "GitHub", "WikiDocs", "파이토치 한국", "GeekNews" -> if (category == null) category = "개발·오픈소스"
            "브런치", "네이버 블로그", "티스토리" -> if (category == null) category = "아티클·블로그"
        }

        // ---------------- 3단계: 사용자 규칙 (가장 우선)
        val target = (title + " " + description + " " + host + " " + url).lowercase()
        for (rule in rules) {
            if (!rule.enabled) continue
            val key = rule.keyword.trim().lowercase()
            if (key.isNotEmpty() && target.contains(key)) {
                category = rule.category
                break
            }
        }

        return Result(
            category = category ?: "기타",
            tags = tags.take(6).toList(),
        )
    }

    /** ASCII 단어는 단어 경계로, 한글은 그대로 포함 여부로 본다. */
    private fun containsWord(text: String, word: String): Boolean {
        if (word.isEmpty()) return false
        val ascii = word.all { it.code < 128 }
        if (!ascii) return text.contains(word)
        val pattern = Regex("(?<![a-z0-9])" + Regex.escape(word) + "(?![a-z0-9])")
        return pattern.containsMatchIn(text)
    }
}
