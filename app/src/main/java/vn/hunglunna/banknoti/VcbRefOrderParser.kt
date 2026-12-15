package vn.hunglunna.banknoti

/** Extract a checkout order token locally; never return the whole bank reference. */
object VcbRefOrderParser {
    private val marker = Regex("""(?i)(?<![\p{L}\p{N}])ref\b\s*[:=.]?\s*""")
    private val token = Regex("""DH[A-HJ-NP-Z]{10}(?=\.|\s|[;|]|$)""")
    fun extract(body: String): String? {
        val marks = marker.findAll(body).toList()
        val codes = marks.flatMapIndexed { i, m ->
            val start = m.range.last + 1
            val end = minOf(body.length, start + 512, marks.getOrNull(i + 1)?.range?.first ?: body.length)
            val ref = body.substring(start, end).substringBefore(';').substringBefore('|')
            // VCB reference can attach a prefix directly to the order code.
            token.findAll(ref).map { it.value }.toList()
        }.distinct()
        return codes.singleOrNull()?.takeIf(MemoPolicy::safe)
    }
}
