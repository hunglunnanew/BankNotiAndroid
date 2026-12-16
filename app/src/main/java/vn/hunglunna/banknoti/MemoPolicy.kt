package vn.hunglunna.banknoti

import java.text.Normalizer
import java.util.Locale

object MemoPolicy {
    fun fold(s: String): String = Normalizer.normalize(s.lowercase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

    private val labels = listOf("nội dung chuyển khoản", "nội dung giao dịch", "nội dung ck", "nội dung gd", "nội dung",
        "diễn giải", "ghi chú", "nd", "memo", "description", "remark", "lời nhắn", "tin nhắn", "payment note",
        "payment details", "transfer note", "transfer content", "transaction details", "nội dung thanh toán",
        "nội dung chuyển tiền", "lời nhắn chuyển tiền", "thông điệp", "transfer message", "payment message", "remarks", "narration", "payment description")

    // Match on the original string so normalization never changes offsets or the memo.
    private fun spellings(names: List<String>) = names.flatMap { listOf(it, fold(it), Normalizer.normalize(it, Normalizer.Form.NFD)) }
        .distinct().sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private val metadata = spellings(listOf("số dư", "số dư khả dụng", "số dư hiện tại", "số dư còn lại",
        "số dư TK", "số dư tài khoản", "SD", "SD TK", "SD sau GD", "SD khả dụng", "balance", "available balance", "mã giao dịch", "mã GD", "số GD", "GD",
        "transaction id", "thời gian", "ngày GD", "ngày giao dịch", "lúc", "tài khoản", "số tài khoản",
        "tài khoản nhận", "tài khoản gửi", "TK", "STK", "account", "account number", "account no.", "account holder", "A/C", "A/C no.", "số thẻ",
        "số tiền", "số tiền giao dịch", "amount", "trạng thái", "loại giao dịch", "loại GD", "transaction type", "direction", "mã tham chiếu", "số tham chiếu", "mã bút toán", "số điện thoại", "sđt",
        "người gửi", "người nhận", "người thụ hưởng", "sender", "recipient", "beneficiary", "hotline", "liên hệ"))
    // After a field separator even unpunctuated trailers such as "Người gửi NGUYEN A" start a new field.
    private val fieldEnd = Regex("""(?i)(?:[;|\r\n][ \t]*(?:$metadata)\b|(?<![\p{L}\p{M}\p{N}_])(?:$metadata)(?![\p{L}\p{M}])\s*(?:[:=：]|(?=[\d*Xx])))""")

    private val credential = Regex("""(?<![a-z])(?:(?:smart|soft|sms|i|e)?otp|pin|cvv|cvc|password|passcode|passwd|token|verification|authentication|security code|mat khau|ma xac (?:thuc|nhan|minh)|ma bao mat|ma dang nhap|ma kiem chung|one[- ]time (?:code|password))(?![a-z])""")
    private val privateData = Regex("""\b(?:iban|swift|so tai khoan|tai khoan|so the|can cuoc|cccd|cmnd|so dien thoai|phone|email|dia chi|account number|card number|so du|balance)\b|\b(?:tk|stk|sd|a/c)\s*[:=#*]?\s*[x*\d]""")
    private val contact = Regex("""https?://|www\.|[^\s@]+@[^\s@]+\.[^\s@]+|(?<!\w)(?:0|\+84)[35789](?:[ .-]?\d){8}(?!\w)""")
    private val invalidChar = Regex("""[\p{C}&&[^\t\r\n]]""")

    fun hasCredential(text: String) = credential.containsMatchIn(fold(text).replace(Regex("\\s+"), " "))

    fun safe(value: String): Boolean {
        if (value.isBlank() || value.codePointCount(0, value.length) > 512 || invalidChar.containsMatchIn(value)) return false
        val normalized = fold(value).replace(Regex("\\s+"), " ")
        return !credential.containsMatchIn(normalized) && !privateData.containsMatchIn(normalized) && !contact.containsMatchIn(normalized)
    }

    // TCB's illustrated alert has a single transfer note immediately after the numeric balance.
    private val techcombankAlert = Regex(
        """(?i)\s*(?:TK\s*:\s*[\dx*]+\s+)?(?:số tiền|so tien) GD\s*:\s*[+-]\s*[\d.,]+\s*VND\s+""" +
        """(?:số dư|so du)\s*:\s*[\d.,]+(?:[ \t]*VND)?\s+((?:chuyển tiền|chuyen tien)\b[^\r\n]*)\s*"""
    )

    data class Fields(val description: String?, val transactionText: String, val hasMemoField: Boolean)

    fun fields(body: String, extraLabels: List<String>, family: String): Fields {
        val names = spellings(labels + extraLabels)
        val marker = Regex("""(?i)(?<![\p{L}\p{M}\p{N}_])(?:(?:$names)\s*[:=：]\s*|(?:^|(?<=[.;|\r\n]))[ \t]*nd[ \t]+|(${VcbRefOrderParser.marker}))""")
        val matches = mutableListOf<MatchResult>()
        for (match in marker.findAll(body)) {
            // A bare "ref" in a sentence inside a memo is ordinary text.
            if (match.groups[1] != null && matches.isNotEmpty() && match.value.trim().lowercase(Locale.ROOT) in setOf("ref", "reference")) {
                val preceding = body.substring(matches.last().range.last + 1, match.range.first).trimEnd(' ', '\t')
                if (preceding.lastOrNull() !in listOf(';', '|', '.', '\n', '\r')) continue
            }
            matches.add(match)
        }
        if (family == "techcombank" && matches.isEmpty()) {
            val note = techcombankAlert.matchEntire(body)?.groups?.get(1)
            if (note != null) {
                val end = fieldEnd.find(note.value)?.range?.first ?: note.value.length
                val memo = note.value.substring(0, end).trim()
                return Fields(memo.takeIf(::safe), body.removeRange(note.range.first, note.range.first + end), true)
            }
        }
        val memos = mutableSetOf<String>()
        val refs = mutableSetOf<String>()
        val context = StringBuilder()
        var cursor = 0
        for ((index, match) in matches.withIndex()) {
            context.append(body, cursor, match.range.first).append(' ')
            val start = match.range.last + 1
            val next = matches.getOrNull(index + 1)?.range?.first ?: body.length
            val tail = body.substring(start, next)
            val end = fieldEnd.find(tail)?.range?.first ?: tail.length
            val field = tail.substring(0, end)
            val trimmed = field.trim()
            val beforeLabel = (end == tail.length && next < body.length) || (end < tail.length && tail[end] !in ";|\r\n")
            val value = if (beforeLabel && trimmed.lastOrNull() in listOf(';', '|', ',')) {
                trimmed.dropLast(1).trimEnd()
            } else {
                trimmed
            }
            if (match.groups[1] == null) memos.add(value) else refs.add(value)
            cursor = start + end
        }
        context.append(body, cursor, body.length)
        val candidates = if (family == "vcb" && matches.lastOrNull()?.groups?.get(1) != null) refs else memos
        return Fields(candidates.singleOrNull()?.takeIf(::safe), context.toString(), candidates.isNotEmpty())
    }

    fun extract(body: String, extraLabels: List<String> = emptyList()) = fields(body, extraLabels, "generic").description
}
