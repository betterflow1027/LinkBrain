package com.linkdeck.app.data

/**
 * 의존성 없는 최소 JSON 파서(org.json 은 안드로이드 전용이라 JVM 테스트에서 쓸 수 없다).
 * 객체는 `Map<String, Any?>`, 배열은 `List<Any?>`, 숫자는 `Double` 로 돌려준다.
 *
 * AI 응답 해석, 유튜브 `ytInitialPlayerResponse` 의 자막 목록, JSON 백업 복원에서 함께 쓴다.
 */
internal object MiniJson {

    fun parse(text: String): Any? = runCatching { Parser(text).parseValue() }.getOrNull()

    /** 객체에서 문자열 값 꺼내기. */
    fun str(map: Map<*, *>, key: String): String? = map[key] as? String

    /** 중첩 객체에서 값을 따라간다. `path("a","b")` 는 map["a"]["b"]. */
    fun at(root: Any?, vararg path: String): Any? {
        var cursor: Any? = root
        for (key in path) {
            val map = cursor as? Map<*, *> ?: return null
            cursor = map[key]
        }
        return cursor
    }

    /** 배열 안 항목을 Map 으로. */
    fun maps(value: Any?): List<Map<*, *>> =
        (value as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()

    /** `{` 위치에서 시작하는 객체를 문자열 경계를 지키며 잘라낸다. 마커 뒤 첫 객체를 찾을 때 쓴다. */
    fun objectAfter(text: String, marker: String): String? {
        val at = text.indexOf(marker)
        if (at < 0) return null
        val start = text.indexOf('{', at)
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        var i = start
        while (i < text.length) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return text.substring(start, i + 1)
                    }
                }
            }
            i++
        }
        return null
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun parseValue(): Any? {
            skipWhitespace()
            require(i < s.length) { "빈 JSON" }
            return when (val c = s[i]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) parseNumber() else error('"'.toString())
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') { i++; return map }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                map[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> { i++ }
                    '}' -> { i++; return map }
                    else -> error("객체 구분자 오류")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') { i++; return list }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> { i++ }
                    ']' -> { i++; return list }
                    else -> error("배열 구분자 오류")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(i < s.length) { "이스케이프 오류" }
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(i + 4 <= s.length) { "유니코드 이스케이프 오류" }
                                val hex = s.substring(i, i + 4)
                                i += 4
                                sb.append((hex.toIntOrNull(16) ?: 0).toChar())
                            }
                            else -> error("알 수 없는 이스케이프: $e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("문자열이 닫히지 않음")
        }

        private fun parseNumber(): Double {
            val start = i
            if (peek() == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' ||
                    s[i] == '+' || s[i] == '-')
            ) {
                i++
            }
            return s.substring(start, i).toDoubleOrNull() ?: error("숫자 오류")
        }

        private fun literal(word: String, value: Any?): Any? {
            require(s.startsWith(word, i)) { "리터럴 오류" }
            i += word.length
            return value
        }

        private fun skipWhitespace() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun peek(): Char = if (i < s.length) s[i] else '\u0000'

        private fun expect(c: Char) {
            require(peek() == c) { "'$c' 가 필요함" }
            i++
        }
    }
}
