package vn.hunglunna.banknoti
import java.security.MessageDigest
import java.text.Normalizer
import java.time.Instant

data class NotificationEnvelope(val packageName:String,val appLabel:String,val title:String,val body:String,val postedAt:Long,val eventKey:String="")
data class ParsedTransaction(val transactionNumber:String,val amount:Long,val type:String,val transactionDate:String,val description:String?=null)
object TransactionParser {
    private fun fold(value:String)=Normalizer.normalize(value.lowercase(java.util.Locale.ROOT).replace('đ','d').replace('−','-'),Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[\\s\\p{Zs}]+")," ").trim()
    private val sensitive=Regex("\\b(otp|pin|cvv|cvc|password|passcode|verification|authentication|security code|login|sign in|token)\\b|ma (xac thuc|dang nhap|bao mat|otp|pin|x[iac]+ nhan)|mat khau|xac minh|dang nhap|khong chia se|khong cung cap|do not share|verify|smart otp|soft otp")
    private val negative=Regex("that bai|khong thanh cong|chua thanh cong|dang xu ly|cho xu ly|cho xac nhan|yeu cau|du kien|uu dai|khuyen mai|han muc|nhac no|hoan tien du kien|failed|pending|declined|request|scheduled|unsuccessful|promotion|offer|cancelled|canceled|cho thanh toan|chua nhan|chua chuyen|duyet giao dich|xac nhan de|chua ghi|not credited|not received|not debited")
    private val money = """(?:\d{1,3}(?:,\d{3})+(?:\.00)?|\d{1,3}(?:\.\d{3})+(?:,00)?|\d{1,3}(?: \d{3})+|\d+(?:[.,]00)?)(?!\d|[.,]\d)"""
    private val currency = """(?:vnd|dong|d|₫)(?![a-z])"""
    private val denominated = """(?:$money\s*$currency(?!\d)|(?<![a-z])$currency\s*$money)"""
    private val numeric = Regex(money)
    private val signed = Regex("""(?:[+-]\s*$denominated|(?:\(vnd\)|\bvnd)\s*[+-]\s*$money)""")
    // In VCB's shared alert the account is followed by a signed delta without a currency suffix.
    private val vcbSharedDelta = Regex(
        """\bso du tk vcb\s+[\dx*]+\s*:?\s*([+-])\s*($money)\s+luc\s+\d{1,2}[-/]\d{1,2}[-/]\d{4}\s+\d{1,2}:\d{2}\b"""
    )
    private val inWords = """(?:nhan duoc(?!\s+(?:tin|thong bao)\b)|(?:ban |vi )?(?:da|vua) nhan(?: tien)?|(?:da|vua) chuyen (?:tien |khoan )?(?:cho|den) ban|nhan tien|tien vao|ghi co|bao co|credited(?: with)?|received|nap tien thanh cong|chuyen khoan den|duoc cong)"""
    private val outWords = """(?:thanh toan thanh cong|da thanh toan|(?:da|vua) chuyen(?! (?:tien |khoan )?(?:cho|den) ban\b)(?: khoan| tien)?|chuyen tien thanh cong|tien ra|ghi no|bao no|debited(?: by)?|paid|rut tien thanh cong|chuyen khoan di|bi tru)"""
    private val inbound = Regex("""\b$inWords\b""")
    private val outbound = Regex("""\b$outWords\b""")
    private val context = Regex("""bien dong|giao dich|tai khoan|so du|so tien|phat sinh|\b(?:tk|stk|gd|ps|vi|account|wallet|amount|transaction|balance)\b""")
    private val connector = """(?:so tien(?: la)?|(?:the |an )?amount of|of)?"""
    private val inAmount = Regex("""\b$inWords\b\s*$connector\s*[:=+]?\s*$denominated""")
    private val outAmount = Regex("""\b$outWords\b\s*$connector\s*[:=]?\s*$denominated""")
    private val amountBeforeVerb = Regex("""(?<![\d.,])$denominated\s+(?:was |has been |da duoc )?(credited|debited|received|paid|ghi co|ghi no)\b""")
    private val transferToUser = Regex("""\b(?:da|vua) chuyen(?: tien| khoan)?\s+($denominated)\s+(?:cho|den|vao (?:vi|tai khoan) cua) ban\b""")
    private val typeLabel = """\b(?:loai (?:giao dich|gd)|transaction type|direction)\s*[:=]\s*"""
    private val creditType = Regex("""$typeLabel(?:nap tien|chuyen den|credit|deposit|top[- ]up|in)\b""")
    private val debitType = Regex("""$typeLabel(?:rut tien|thanh toan|chuyen di|debit|withdrawal|payment|out)\b""")
    private val change = Regex("""\b(tang|giam)(?: them)?\s*[:=]?\s*$denominated""")
    private val amountField = Regex("""\b(?:so tien(?: (?:giao dich|gd))?|(?:transaction )?amount)\s*[:=]\s*$denominated""")
    private val balanceField = Regex("""(?<!bien dong )\b(?:so du(?: kha dung| hien tai| con lai)?|sd(?: kha dung)?|(?:available |current )?balance)\s*[:=]?\s*(?:[+-]\s*)?(?:$denominated|$currency\s*[+-]\s*$money)""")

    private fun amount(text: String): Long? {
        val number = numeric.find(text)?.value ?: return null
        val whole = number.removeSuffix(".00").removeSuffix(",00")
        return whole.filter(Char::isDigit).toLongOrNull()?.takeIf { it in 1..1_000_000_000_000L }
    }
    fun sensitiveNotification(text: String) = sensitive.containsMatchIn(fold(text)) || MemoPolicy.hasCredential(text)

    /** Safe diagnostic code only. No original text, identifiers or credentials in diagnostics. */
    fun diagnose(e:NotificationEnvelope):String {
        val text=fold(listOf(e.title,e.body).distinct().joinToString(" "))
        if(text.isBlank())return "EMPTY"
        if(sensitiveNotification(text))return "SENSITIVE_BLOCKED"
        if (negative.containsMatchIn(text)) return "NOT_CONFIRMED"
        val tx=parse(e) ?: return "AMOUNT_OR_DIRECTION_UNKNOWN"
        return if(tx.description==null) "MEMO_MISSING_OR_UNSAFE" else "PARSED"
    }
    fun parse(e: NotificationEnvelope, alternateBodies: List<String> = emptyList()): ParsedTransaction? {
        val adapter = ProviderAdapterRegistry.select(e.appLabel, e.packageName)
        val bodies = (listOf(e.body) + alternateBodies).filter { it.isNotBlank() }.distinct()
        val raw = (listOf(e.title) + bodies).joinToString("\n")
        if (sensitiveNotification(raw) || negative.containsMatchIn(fold(raw))) return null
        val fields = bodies.map { MemoPolicy.fields(it, adapter.extraMemoLabels, adapter.id) }
        val transactionText = fold(e.title + " " + fields.joinToString(" ") { it.transactionText })
        val hasContext = context.containsMatchIn(transactionText)
        // Sender-first wallet messages explicitly name the user as the recipient.
        val text = transferToUser.replace(balanceField.replace(transactionText, " ")) { "nhan duoc " + it.groupValues[1] }
        val memo = fields.firstOrNull { it.hasMemoField }?.description
        val incoming = inbound.containsMatchIn(text) || creditType.containsMatchIn(text)
        val outgoing = outbound.containsMatchIn(text) || debitType.containsMatchIn(text)
        if (incoming && outgoing) return null
        val candidates = mutableSetOf<Pair<Long, String>>()
        if (adapter.id == "vcb") {
            for (match in vcbSharedDelta.findAll(transactionText)) {
                val value = amount(match.groupValues[2]) ?: return null
                candidates.add(value to if (match.groupValues[1] == "+") "IN" else "OUT")
            }
        }
        if (hasContext) {
            for (match in signed.findAll(text)) {
                candidates.add((amount(match.value) ?: return null) to if ('+' in match.value) "IN" else "OUT")
            }
            for (match in change.findAll(text)) {
                candidates.add((amount(match.value) ?: return null) to if (match.groupValues[1] == "tang") "IN" else "OUT")
            }
        }
        for ((pattern, direction) in listOf(inAmount to "IN", outAmount to "OUT")) {
            for (match in pattern.findAll(text)) candidates.add((amount(match.value) ?: return null) to direction)
        }
        for (match in amountBeforeVerb.findAll(text)) {
            val direction = when (match.groupValues[1]) {
                "credited", "received", "ghi co" -> "IN"
                else -> "OUT"
            }
            candidates.add((amount(match.value) ?: return null) to direction)
        }
        if (incoming || outgoing) {
            for (match in amountField.findAll(text)) {
                candidates.add((amount(match.value) ?: return null) to if (incoming) "IN" else "OUT")
            }
        }
        val (value,direction)=candidates.singleOrNull() ?: return null
        if((incoming && direction!="IN") || (outgoing && direction!="OUT")) return null
        // Persist normalized transaction fields and the filtered transfer memo.
        val date=Instant.ofEpochMilli(e.postedAt).toString()
        val id=MessageDigest.getInstance("SHA-256").digest("${e.packageName}|${e.eventKey}|${e.postedAt}|$value|$direction".toByteArray()).joinToString(""){"%02x".format(it)}
        return ParsedTransaction(id,value,direction,date,memo)
    }
}
