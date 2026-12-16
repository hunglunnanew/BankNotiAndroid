package vn.hunglunna.banknoti

object VcbRefOrderParser {
    // VCB uses both "Ref: ..." and a standalone "Ref" followed by the memo on the next line.
    const val marker = """(?:reference|ref)\b(?:\s*[:=.：]\s*|\s+|$)"""
    fun extract(body: String) = MemoPolicy.fields(body, emptyList(), "vcb").description
}
