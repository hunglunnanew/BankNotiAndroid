package vn.hunglunna.banknoti
import org.junit.Test
import org.junit.Assert.*
class TransactionParserTest {
 @Test fun sample(){ val tx=TransactionParser.parse(NotificationEnvelope("test.bank","Test","Biến động số dư","TK 1234 (VND) + 200,000",1700000000000)); assertEquals(200000L,tx?.amount); assertEquals("IN",tx?.type) }
 @Test fun otp(){assertNull(TransactionParser.parse(NotificationEnvelope("test.bank","Test","OTP","Đã thanh toán 100.000 VND",1700000000000)))}
 @Test fun contentVietnamese(){ val tx=TransactionParser.parse(NotificationEnvelope("test.bank","Test","Biến động số dư","Giao dịch +50.000 VND; Nội dung: Thanh toán đơn hàng DH001",1700000000000)); assertEquals("Thanh toán đơn hàng DH001",tx?.description);assertEquals(50000L,tx?.amount) }
 @Test fun contentNoAccents(){assertEquals("Thanh toan DH002",MemoPolicy.extract("ND: Thanh toan DH002; So du: 200000"))}
 @Test fun unsafeMemo(){assertNull(MemoPolicy.extract("ND: so tai khoan 123456789"));assertNull(MemoPolicy.extract("ND: a@example.test"));assertNull(MemoPolicy.extract("ND: OTP 123456"));assertNull(MemoPolicy.extract("ND: A\nND: B"))}
 @Test fun accentFold(){assertEquals("thanh toan don hang",MemoPolicy.fold("Thanh toán ĐƠN HÀNG"))}
 @Test fun signedTpbankSynthetic(){val tx=TransactionParser.parse(NotificationEnvelope("test.synthetic","TPBank Mobile","Biến động số dư","PS: +50.000 VND; ND: TEST DH001; SD khả dụng: 300.000 VND",1700000000000));assertEquals(50000L,tx?.amount);assertEquals("TEST DH001",tx?.description)}
 @Test fun referenceIsNotMemo(){assertNull(MemoPolicy.extract("Ref: DEMO"))}
 @Test fun walletMemo(){assertEquals("TEST Order",MemoPolicy.extract("Lời nhắn: TEST Order"))}
 @Test fun providerCatalogue(){assertEquals("tpbank_mobile",FinanceAppCatalog.providerId("TPBank Mobile"));assertNull(FinanceAppCatalog.providerId("Unknown personal name"))}

 private fun vcb(body: String) = NotificationEnvelope("test.synthetic","VCB Digibank","Thông báo VCB",body,1700000000000)
 @Test fun vcbFullRef() {
   val prefix = "TK 12345678 (VND) +310,000; "
   val memo = "VCB.DH1234567890 / Đặng  Hà: thanh toán đợt 2; ĐÃ NHẬN! | OK.\nDòng thứ hai."
   for (marker in listOf("Ref: ", "REF=", "Ref. ", "Ref\n", "Reference: ")) {
     val tx = TransactionParser.parse(vcb(prefix + marker + memo + "; Số dư: 987654 VND"))
     assertEquals(310000L, tx?.amount)
     assertEquals("IN", tx?.type)
     assertEquals(memo, tx?.description)
   }
   assertEquals(memo, TransactionParser.parse(vcb(prefix.replace('+','-') + "Ref: " + memo))?.description)
   assertNull(TransactionParser.parse(vcb(prefix + "Ref: " + memo).copy(appLabel="Test"))?.description)
   assertNull(TransactionParser.parse(vcb(prefix + "Ref: A; Ref: B"))?.description)
 }
 @Test fun memoLengthAndBoundaries() {
   val memo = "ĐH123456789 " + "🌷".repeat(500)
   assertEquals(512, memo.codePointCount(0,memo.length))
   assertEquals(memo, MemoPolicy.extract("ND: $memo"))
   assertNull(MemoPolicy.extract("ND: " + memo + "a"))
   for (tail in listOf("; SD: 900.000 VND", "|TK 123456789", "\nAccount number: 123456789", " Số dư khả dụng 900.000 VND")) {
     assertEquals("Mua  2 vở!", VcbRefOrderParser.extract("Ref: Mua  2 vở!$tail"))
   }
   assertEquals("Mã ref mua hàng.", VcbRefOrderParser.extract("Ref: Mã ref mua hàng.; Người gửi NGUYEN A"))
   assertEquals("Đơn DH123456 / đợt 2", VcbRefOrderParser.extract("ND: DH123456; Ref: Đơn DH123456 / đợt 2"))
   val decomposed = java.text.Normalizer.normalize("Đã nhận – Thanh toán.", java.text.Normalizer.Form.NFD)
   assertEquals(decomposed, MemoPolicy.extract("Nội dung: $decomposed"))
 }
 @Test fun expandedAndPreviewStaySeparate() {
   val full = vcb("Ref: DH123456 trọn  nội dung")
   val preview = "TK +310,000 VND; Ref: DH123…"
   assertEquals("DH123456 trọn  nội dung", TransactionParser.parse(full, listOf(preview))?.description)
   assertNull(TransactionParser.parse(full.copy(body = "Ref: " + "x".repeat(513)), listOf(preview))?.description)
   assertNull(TransactionParser.parse(full, listOf(preview + " OTP 123456")))
   assertNull(TransactionParser.parse(full, listOf(preview + "; Giao dịch thất bại")))
 }
 @Test fun credentialsAnywhereBlockTransaction() {
   for (secret in listOf("OTP 123456", "Mã PIN1234", "Mật khẩu: bank", "SmartOTP 123456", "Mã xác nhận 123456")) {
     assertNull(TransactionParser.parse(vcb("TK +310,000 VND. Ref: DH123456789; $secret")))
     assertFalse(MemoPolicy.safe(secret))
   }
 }
}
