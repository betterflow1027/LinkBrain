package com.linkdeck.app.data

/**
 * 클립보드·직접 입력으로 받은 글에서 넣을 링크만 뽑는 규칙 (1.8.4).
 *
 * 다른 앱에서 '공유하기'를 거치지 않고 `+` 창에 붙여넣은 글은 여러 모양이다.
 *  - 주소 하나만 복사한 경우
 *  - 메신저 대화·메모를 통째로 붙여넣은 경우(그 안에 링크가 여러 개)
 *  - 주소 뒤에 문장부호·따옴표가 붙은 경우(`https://a.com.` · `"https://a.com"`)
 *
 * 저장은 기존 가져오기 경로([LinkRepository.importText])가 그대로 맡고, 이 객체는
 * **넣을 링크가 있는지 · 몇 개인지**를 화면에서 바로 보여 주는 데 쓴다.
 * 주소 정리는 [UrlUtils.normalize] 한 곳만 쓴다 — 붙여넣기와 공유하기가 같은 주소로 합쳐지게.
 *
 * 안드로이드에 의존하지 않아 JVM 테스트(`tests/Harness.kt`)로 확인한다.
 */
object PasteLinks {

    /** 글 안의 http(s) 주소. 문장 끝 마침표·괄호는 [UrlUtils.normalize] 가 떼어 낸다. */
    private val URL_RE = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /**
     * 글 안의 주소를 정리([UrlUtils.normalize])해 처음 나온 순서대로 돌려준다.
     * 같은 글을 두 줄로 붙여넣어도 한 번만 남는다(추적 파라미터를 뗀 뒤 같은 주소인지 본다).
     */
    fun urls(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val out = LinkedHashSet<String>()
        for (match in URL_RE.findAll(text)) {
            val url = UrlUtils.normalize(match.value)
            if (url.isNotBlank()) out += url
        }
        return out.toList()
    }

    /** 붙여넣은 글에 넣을 만한 링크가 있는지. `+` 창의 [추가] 단추를 켤지 정할 때 쓴다. */
    fun hasUrl(text: String): Boolean = urls(text).isNotEmpty()

    /** 입력창 아래에 보여 줄 개수 안내. 링크가 없으면 빈 문자열. */
    fun countLabel(text: String): String {
        val count = urls(text).size
        return when {
            count <= 0 -> ""
            count == 1 -> "링크 1개"
            else -> "링크 ${count}개"
        }
    }

    /** [추가] 단추 글자. 여러 개면 몇 개를 넣는지 함께 보여 준다. */
    fun addLabel(text: String): String {
        val count = urls(text).size
        return if (count > 1) "링크 ${count}개 추가" else "추가"
    }
}
