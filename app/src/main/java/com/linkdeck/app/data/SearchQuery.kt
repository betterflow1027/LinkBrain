package com.linkdeck.app.data

/**
 * 검색어 연산자 파서.
 *
 * 지원하는 표기
 *  - `site:github.com` / `-site:github.com`   도메인 포함 / 제외
 *  - `cat:AI·에이전트` / `-cat:영상`          카테고리 포함 / 제외
 *  - `is:unread` `is:read` `is:star` `-is:star`
 *  - `star:3+` `star:5` `star:0` / `-star:3+`  별점 N 이상 / N / 없음 (제외는 반대)
 *  - `flag:red` `flag:blue` `flag:white` `flag:none` / `-flag:red`  깃발
 *  - `"정확한 문구"`                          문구 그대로 포함
 *  - `A OR B`                                 또는 (AND 는 나열)
 *  - `-단어`                                  제외
 *
 * OR 는 "그룹"을 나눈다. 그룹 안에서는 모두 AND, 그룹끼리는 OR 로 묶인다.
 */
data class SearchQuery(val groups: List<Group>) {

    data class Group(
        val terms: List<String> = emptyList(),
        val negations: List<String> = emptyList(),
        val sites: List<String> = emptyList(),
        val notSites: List<String> = emptyList(),
        val categories: List<String> = emptyList(),
        val notCategories: List<String> = emptyList(),
        val unread: Boolean? = null,
        val starred: Boolean? = null,
        /** `star:N+` → 별점 N 이상 */
        val minRating: Int? = null,
        /** `-star:N+` → 별점 N 미만 */
        val maxRating: Int? = null,
        /** `star:N` → 별점 N */
        val ratings: List<Int> = emptyList(),
        /** `-star:N` → 별점 N 이 아닌 것 */
        val notRatings: List<Int> = emptyList(),
        /** `flag:red` 등 → 이 깃발만 */
        val flags: List<LinkFlag> = emptyList(),
        /** `-flag:red` 등 → 이 깃발은 제외 */
        val notFlags: List<LinkFlag> = emptyList(),
    ) {
        val isEmpty: Boolean
            get() = terms.isEmpty() && negations.isEmpty() && sites.isEmpty() && notSites.isEmpty() &&
                categories.isEmpty() && notCategories.isEmpty() && unread == null && starred == null &&
                minRating == null && maxRating == null && ratings.isEmpty() && notRatings.isEmpty() &&
                flags.isEmpty() && notFlags.isEmpty()
    }

    val isEmpty: Boolean get() = groups.all { it.isEmpty }

    class Sql(val where: String, val args: List<String>)

    fun toSql(): Sql? {
        if (isEmpty) return null
        val parts = groups.filter { !it.isEmpty }.mapNotNull { groupSql(it) }
        if (parts.isEmpty()) return null
        return Sql(
            where = parts.joinToString(" OR ") { "(${it.where})" },
            args = parts.flatMap { it.args },
        )
    }

    private fun groupSql(group: Group): Sql? {
        val clauses = ArrayList<String>()
        val args = ArrayList<String>()

        for (term in group.terms) {
            clauses.add("($TEXT_MATCH)")
            repeat(TEXT_FIELDS) { _ -> args.add("%${likeEscape(term)}%") }
        }
        for (term in group.negations) {
            clauses.add("NOT ($TEXT_MATCH)")
            repeat(TEXT_FIELDS) { _ -> args.add("%${likeEscape(term)}%") }
        }
        for (site in group.sites) {
            val host = site.lowercase().removePrefix("www.")
            clauses.add("(domain = ? OR domain LIKE ?)")
            args.add(host)
            args.add("%.${likeEscape(host)}")
        }
        for (site in group.notSites) {
            val host = site.lowercase().removePrefix("www.")
            clauses.add("NOT (domain = ? OR domain LIKE ?)")
            args.add(host)
            args.add("%.${likeEscape(host)}")
        }
        for (category in group.categories) {
            clauses.add("category = ?")
            args.add(category)
        }
        for (category in group.notCategories) {
            clauses.add("category <> ?")
            args.add(category)
        }
        group.unread?.let { unread ->
            clauses.add(if (unread) "is_read = 0" else "is_read = 1")
        }
        group.starred?.let { starred ->
            clauses.add(if (starred) "rating > 0" else "rating = 0")
        }
        group.minRating?.let { min ->
            clauses.add("rating >= ?")
            args.add(LinkMarks.normalizeRating(min).toString())
        }
        group.maxRating?.let { max ->
            clauses.add("rating < ?")
            args.add(LinkMarks.normalizeRating(max).toString())
        }
        for (rating in group.ratings) {
            clauses.add("rating = ?")
            args.add(LinkMarks.normalizeRating(rating).toString())
        }
        for (rating in group.notRatings) {
            clauses.add("rating <> ?")
            args.add(LinkMarks.normalizeRating(rating).toString())
        }
        if (group.flags.isNotEmpty()) {
            clauses.add("flag IN (${group.flags.joinToString(",") { "?" }})")
            args.addAll(group.flags.map { it.key })
        }
        if (group.notFlags.isNotEmpty()) {
            clauses.add("flag NOT IN (${group.notFlags.joinToString(",") { "?" }})")
            args.addAll(group.notFlags.map { it.key })
        }
        if (clauses.isEmpty()) return null
        return Sql(clauses.joinToString(" AND "), args)
    }

    companion object {
        /** 검색 대상 컬럼 수 (TEXT_MATCH 의 ? 개수) */
        private const val TEXT_FIELDS = 9

        private const val TEXT_MATCH =
            "title LIKE ? ESCAPE '\\' OR description LIKE ? ESCAPE '\\' OR url LIKE ? ESCAPE '\\' " +
                "OR resolved_url LIKE ? ESCAPE '\\' OR domain LIKE ? ESCAPE '\\' OR tags LIKE ? ESCAPE '\\' " +
                "OR note LIKE ? ESCAPE '\\' OR source LIKE ? ESCAPE '\\' OR source_label LIKE ? ESCAPE '\\'"

        private sealed class Token {
            data class Word(val value: String, val negated: Boolean) : Token()
            data class Phrase(val value: String, val negated: Boolean) : Token()
        }

        fun likeEscape(value: String): String =
            value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

        fun parse(raw: String): SearchQuery {
            val tokens = tokenize(raw)
            val groups = ArrayList<Group>()
            var builder = Builder()
            for (token in tokens) {
                if (token is Token.Word && !token.negated && token.value.equals("OR", ignoreCase = true)) {
                    groups.add(builder.build())
                    builder = Builder()
                    continue
                }
                when (token) {
                    is Token.Word -> builder.acceptWord(token.value, token.negated)
                    is Token.Phrase -> builder.acceptPhrase(token.value, token.negated)
                }
            }
            groups.add(builder.build())
            return SearchQuery(groups.filter { !it.isEmpty })
        }

        private fun tokenize(raw: String): List<Token> {
            val tokens = ArrayList<Token>()
            var i = 0
            val n = raw.length
            while (i < n) {
                val c = raw[i]
                if (c.isWhitespace()) {
                    i++
                    continue
                }
                var negated = false
                if (c == '-' && i + 1 < n && !raw[i + 1].isWhitespace()) {
                    negated = true
                    i++
                }
                if (i < n && raw[i] == '"') {
                    val end = raw.indexOf('"', i + 1)
                    val text = if (end > i + 1) raw.substring(i + 1, end) else raw.substring(i + 1)
                    tokens.add(Token.Phrase(text.trim(), negated))
                    i = if (end >= 0) end + 1 else n
                    continue
                }
                val start = i
                while (i < n && !raw[i].isWhitespace()) i++
                val word = raw.substring(start, i).trim()
                if (word.isNotEmpty()) tokens.add(Token.Word(word, negated))
            }
            return tokens
        }

        private class Builder {
            private val terms = ArrayList<String>()
            private val negations = ArrayList<String>()
            private val sites = ArrayList<String>()
            private val notSites = ArrayList<String>()
            private val categories = ArrayList<String>()
            private val notCategories = ArrayList<String>()
            private var unread: Boolean? = null
            private var starred: Boolean? = null
            private var minRating: Int? = null
            private var maxRating: Int? = null
            private val ratings = ArrayList<Int>()
            private val notRatings = ArrayList<Int>()
            private val flags = ArrayList<LinkFlag>()
            private val notFlags = ArrayList<LinkFlag>()

            fun acceptPhrase(value: String, negated: Boolean) {
                if (value.isBlank()) return
                if (negated) negations.add(value) else terms.add(value)
            }

            fun acceptWord(value: String, negated: Boolean) {
                val low = value.lowercase()
                when {
                    low.startsWith("site:") -> {
                        val site = value.substringAfter(':').trim().removePrefix("www.")
                        if (site.isNotEmpty()) {
                            if (negated) notSites.add(site) else sites.add(site)
                        }
                    }
                    low.startsWith("cat:") -> {
                        val category = value.substringAfter(':').trim()
                        if (category.isNotEmpty()) {
                            if (negated) notCategories.add(category) else categories.add(category)
                        }
                    }
                    low.startsWith("is:") -> {
                        when (value.substringAfter(':').trim().lowercase()) {
                            "unread", "안읽음" -> unread = !negated
                            "read", "읽음" -> unread = negated
                            "star", "starred", "즐겨찾기" -> starred = !negated
                        }
                    }
                    low.startsWith("star:") -> acceptStar(value.substringAfter(':'), negated)
                    low.startsWith("flag:") -> acceptFlag(value.substringAfter(':'), negated)
                    else -> if (negated) negations.add(value) else terms.add(value)
                }
            }

            /** `star:3+` · `star:5` · `star:0` / `-star:...` */
            private fun acceptStar(raw: String, negated: Boolean) {
                val text = raw.trim().lowercase()
                when {
                    text in setOf("none", "없음", "0", "-", "없") -> {
                        if (negated) notRatings.add(0) else ratings.add(0)
                    }
                    text.endsWith("+") -> {
                        val n = text.dropLast(1).trim().toIntOrNull() ?: return
                        if (n <= 0) {
                            if (negated) notRatings.add(0) else ratings.add(0)
                        } else if (negated) {
                            maxRating = minOf(maxRating ?: LinkMarks.MAX_RATING + 1, n)
                        } else {
                            minRating = maxOf(minRating ?: 0, n)
                        }
                    }
                    else -> {
                        val n = text.toIntOrNull() ?: return
                        if (n !in LinkMarks.MIN_RATING..LinkMarks.MAX_RATING) return
                        if (negated) notRatings.add(n) else ratings.add(n)
                    }
                }
            }

            /** `flag:red` · `flag:none` / `-flag:red` (한국어 이름도 받는다) */
            private fun acceptFlag(raw: String, negated: Boolean) {
                val text = raw.trim().lowercase()
                val flag = when (text) {
                    "none", "없음", "깃발없음", "noflag" -> LinkFlag.NONE
                    "red", "빨강", "빨간", "빨간색", "붉은", "붉은색" -> LinkFlag.RED
                    "blue", "파랑", "파란", "파란색", "파랑색" -> LinkFlag.BLUE
                    "white", "하양", "하얀", "하얀색", "흰", "흰색" -> LinkFlag.WHITE
                    else -> null
                } ?: return
                if (negated) notFlags.add(flag) else flags.add(flag)
            }

            fun build(): Group = Group(
                terms = terms.toList(),
                negations = negations.toList(),
                sites = sites.toList(),
                notSites = notSites.toList(),
                categories = categories.toList(),
                notCategories = notCategories.toList(),
                unread = unread,
                starred = starred,
                minRating = minRating,
                maxRating = maxRating,
                ratings = ratings.distinct(),
                notRatings = notRatings.distinct(),
                flags = flags.distinct(),
                notFlags = notFlags.distinct(),
            )
        }
    }
}
