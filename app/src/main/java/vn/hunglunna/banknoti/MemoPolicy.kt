package vn.hunglunna.banknoti

import java.text.Normalizer
import java.util.Locale

/** Extract only explicitly labelled memo fields; never persist the whole notification. */
object MemoPolicy {
    fun fold(s:String):String = Normalizer.normalize(s.lowercase(Locale.ROOT).replace('đ','d'),Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    private val label = Regex("(?i)(?<![\\p{L}\\p{N}])(?:nội dung(?: chuyển khoản)?|noi dung(?: chuyen khoan)?|diễn giải|dien giai|ghi chú|ghi chu|nd|memo|description|remark)\\s*[:=]\\s*")
    private val end = Regex("(?i)[;|\\r\\n]|\\s+(?:số dư|so du|balance|mã giao dịch|ma giao dich|transaction id|thời gian|thoi gian|tài khoản|tai khoan|số tài khoản|so tai khoan|ref|người gửi|nguoi gui|người nhận|nguoi nhan)\\s*[:=]")
    private val secret = Regex("(?i)\\b(otp|pin|cvv|cvc|password|passcode|token|iban|swift|verification|authentication|security code|mat khau|ma xac thuc|ma bao mat|ma dang nhap|so tai khoan|tai khoan|so the|can cuoc|cccd|cmnd|so dien thoai|phone|email|dia chi)\\b")
    private val allowed = Regex("[\\p{L}\\p{M}\\p{N} .,_()/-]+")
    fun safe(value:String):Boolean {
        if(value.isBlank() || value.length>120 || !allowed.matches(value)) return false
        val f=fold(value)
        return !secret.containsMatchIn(f) && !Regex("(?:\\d[ .,_/-]*){5,}").containsMatchIn(f) && !Regex("(?i)https?|www\\.").containsMatchIn(f)
    }
    fun extract(body:String):String? {
        val matches=label.findAll(body).toList()
        if(matches.isEmpty()) return null
        val values=matches.mapIndexed { i,m ->
            val tail=body.substring(m.range.last+1, if(i+1<matches.size) matches[i+1].range.first else body.length)
            tail.substring(0,end.find(tail)?.range?.first ?: tail.length).trim().trimEnd('.',',',';').trim()
        }.distinct()
        return values.singleOrNull()?.takeIf(::safe)
    }
}
