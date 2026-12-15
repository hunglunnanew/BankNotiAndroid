package vn.hunglunna.banknoti
import java.security.MessageDigest
import java.text.Normalizer
import java.time.Instant

data class NotificationEnvelope(val packageName:String,val appLabel:String,val title:String,val body:String,val postedAt:Long,val eventKey:String="")
data class ParsedTransaction(val transactionNumber:String,val amount:Long,val type:String,val transactionDate:String,val description:String?=null)
object TransactionParser {
    private fun fold(value:String)=Normalizer.normalize(value.lowercase().replace('đ','d'),Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("\\s+")," ").trim()
    private val sensitive=Regex("\\b(otp|pin|cvv|cvc|password|passcode|verification|authentication|security code|login|sign in|token)\\b|ma (xac thuc|dang nhap|bao mat|otp|pin|x[iac]+ nhan)|mat khau|xac minh|dang nhap|khong chia se|khong cung cap|do not share|verify|smart otp|soft otp")
    private val negative=Regex("that bai|khong thanh cong|chua thanh cong|dang xu ly|cho xu ly|cho xac nhan|yeu cau|du kien|uu dai|khuyen mai|han muc|nhac no|hoan tien du kien|failed|pending|declined|request|scheduled|unsuccessful|promotion|offer|cancelled|canceled")
    private val money="(?:[0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)"
    private val currency="(?:vnd|d|₫)(?![a-z0-9])"
    private val signed=Regex("\\(vnd\\)\\s*([+-])\\s*($money)(?![0-9.,])|([+-])\\s*($money)\\s*$currency")
    private val inWords="(?:nhan duoc|nhan tien|tien vao|ghi co|credited|received|nap tien thanh cong|chuyen khoan den)"
    private val outWords="(?:thanh toan thanh cong|da thanh toan|da chuyen tien|chuyen tien thanh cong|tien ra|ghi no|debited|paid|rut tien thanh cong|chuyen khoan di)"
    private val inbound=Regex("\\b$inWords\\b")
    private val outbound=Regex("\\b$outWords\\b")
    private val context=Regex("bien dong so du|giao dich|so du|\\btk\\b|tai khoan|transaction|balance")
    private val inAmount=Regex("\\b$inWords\\s*[:+]?\\s*($money)\\s*$currency")
    private val outAmount=Regex("\\b$outWords\\s*[:]?\\s*($money)\\s*$currency")
    private fun amount(s:String):Long? {
        if (s.contains('.') && s.contains(',')) return null
        return s.filter(Char::isDigit).toLongOrNull()?.takeIf { it in 1..1_000_000_000_000L }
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
        val adapter = ProviderAdapterRegistry.select(e.appLabel)
        val bodies = (listOf(e.body) + alternateBodies).filter { it.isNotBlank() }.distinct()
        val raw = (listOf(e.title) + bodies).joinToString("\n")
        if (sensitiveNotification(raw) || negative.containsMatchIn(fold(raw))) return null
        val fields = bodies.map { MemoPolicy.fields(it, adapter.extraMemoLabels, adapter.id == "vcb") }
        val text = fold(e.title + " " + fields.joinToString(" ") { it.transactionText })
        val memo = fields.firstOrNull { it.hasMemoField }?.description
        val incoming=inbound.containsMatchIn(text); val outgoing=outbound.containsMatchIn(text)
        if(incoming && outgoing) return null
        val candidates=mutableSetOf<Pair<Long,String>>()
        if(context.containsMatchIn(text)) for(m in signed.findAll(text)) {
            val sign=m.groupValues[1].ifBlank{m.groupValues[3]}
            val value=amount(m.groupValues[2].ifBlank{m.groupValues[4]}) ?: return null
            candidates.add(value to if(sign=="+") "IN" else "OUT")
        }
        // Signed PS is a transaction field only for the TPBank template family; unsigned values remain ambiguous.
        if(adapter.signedField) for(m in Regex("(?:^|\\s)ps\\s*[:=]\\s*([+-])\\s*($money)\\s*$currency").findAll(text)) {
            val value=amount(m.groupValues[2]) ?: return null
            candidates.add(value to if(m.groupValues[1]=="+") "IN" else "OUT")
        }
        for((pattern,direction) in listOf(inAmount to "IN",outAmount to "OUT")) for(m in pattern.findAll(text)) {
            candidates.add((amount(m.groupValues[1]) ?: return null) to direction)
        }
        val (value,direction)=candidates.singleOrNull() ?: return null
        if((incoming && direction!="IN") || (outgoing && direction!="OUT")) return null
        // Persist only normalized fields and an explicitly labelled, filtered memo.
        val date=Instant.ofEpochMilli(e.postedAt).toString()
        val id=MessageDigest.getInstance("SHA-256").digest("${e.packageName}|${e.eventKey}|${e.postedAt}|$value|$direction".toByteArray()).joinToString(""){"%02x".format(it)}
        return ParsedTransaction(id,value,direction,date,memo)
    }
}
