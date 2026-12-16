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
 @Test fun bankAndWalletFormats() {
   val examples = listOf(
     Triple("com.vnpay.bidv", "GD: +310,000VND; ND Học  phí; SD: 900.000 VND", "IN"),
     Triple("com.vietinbank.ipay", "TK test; PS: -310.000 đ; Diễn giải: Học  phí", "OUT"),
     Triple("mobile.acb.com.vn", "Tài khoản test tăng thêm 310 000 đồng. ND: Học  phí", "IN"),
     Triple("com.vnpay.coopbank", "Ghi nợ. Số tiền giao dịch: VND 310,000.00; Nội dung thanh toán: Học  phí", "OUT"),
     Triple("com.vnpay.NHCSXH", "Báo có. Số tiền: 310.000,00 VND; ND: Học  phí", "IN"),
     Triple("com.vnpay.ivb", "Account credited with VND 310,000. Remarks: Học  phí", "IN"),
     Triple("com.sc.mobilebanking.vn", "VND 310,000 was debited. Narration: Học  phí", "OUT"),
     Triple("com.bplus.vtpay", "Bạn vừa chuyển 310.000đ. Lời nhắn: Học  phí", "OUT"),
     Triple("vn.com.vng.zalopay", "Ví được cộng số tiền 310.000 VNĐ. Lời nhắn: Học  phí", "IN"),
     Triple("com.mobifone.mmdt", "Bạn vừa nhận 310.000 đồng. Tin nhắn: Học  phí", "IN"),
     Triple("com.beeasy.toppay", "A đã chuyển tiền cho bạn 310.000đ. Ghi chú: Học  phí", "IN"),
     Triple("example.unknown", "Giao dịch: VND −310000; Memo: Học  phí", "OUT"),
     Triple("vn.com.vng.zalopay", "A đã chuyển 310.000đ cho bạn. Lời nhắn: Học  phí", "IN"),
     Triple("com.vtc.paygate.main", "Loại giao dịch: Nạp tiền; Số tiền: 310.000 VNĐ; Ghi chú: Học  phí", "IN"),
     Triple("example.unknown", "Transaction type: withdrawal; Amount: VND 310,000; Transfer message: Học  phí", "OUT"),
     Triple("com.VCB", "TK +310.000 VND; Ref: Học  phí", "IN")
   )
   for ((pkg, body, direction) in examples) {
     val tx = TransactionParser.parse(NotificationEnvelope(pkg, "Nhãn khác", "", body, 1700000000000))
     assertEquals(body, 310000L, tx?.amount)
     assertEquals(body, direction, tx?.type)
     assertEquals(body, "Học  phí", tx?.description)
   }
 }
 @Test fun rejectBalancesAmbiguousAmountsAndUnconfirmedWalletEvents() {
   val invalid = listOf("Số dư khả dụng: +310.000 VND", "Account balance: VND -310,000",
     "Ghi có. Số dư: 310.000 VND", "Số tiền: 310.000 VND", "Ghi có. Số tiền: 1.200,50 VND",
     "Chờ thanh toán. Bạn vừa chuyển 310.000đ", "Ví được cộng 100.000đ. OTP 123456",
     "Tài khoản tăng lên 310.000 VND", "Bạn vừa nhận 10.000 USD", "USD 310,000 was debited", "Ghi nợ. Số tiền: 100 VND; Amount: 200 VND")
   for (body in invalid) assertNull(body, TransactionParser.parse(vcb(body)))
   val body = "TK nhận được 50.000đ; Số dư: +310.000 VND"
   assertEquals(50000L, TransactionParser.parse(vcb(body))?.amount)
 }
 @Test fun vcbSharedAlertHasSignedAmountBeforeTimestamp() {
   val reference = "000001.020304.050607.TEST chuyen  tien DH12345"
   val body = "Số dư TK VCB xxxxx0001 +50,000 lúc 01-02-2025 10:20:30. Ref:\n$reference"
   val tx = TransactionParser.parse(vcb(body))
   assertEquals(50000L, tx?.amount)
   assertEquals("IN", tx?.type)
   assertEquals(reference, tx?.description)
   assertNull(TransactionParser.parse(vcb(body).copy(appLabel="Ví khác")))
   assertNull(TransactionParser.parse(vcb(body.replace("+50,000", "50,000"))))
   assertNull(TransactionParser.parse(vcb(body.replace("+50,000", "+50,000 USD"))))
   assertNull(TransactionParser.parse(vcb(body.replace("+50,000", "+10.25"))))
   assertNull(TransactionParser.parse(vcb("GD: +71.000 VND; " + body)))
 }
 @Test fun techcombankAlertHasAnUnlabelledTransferLineAfterBalance() {
   val memo = "chuyển tiền Đơn  DH98765"
   val body = "TK: xxxx0002\nSo tien GD: +9,000,111 VND\nSo du: 8,765,432\n$memo"
   val e = vcb(body).copy(packageName="vn.com.techcombank.bb.app", appLabel="TCB")
   val tx = TransactionParser.parse(e)
   assertEquals(9000111L, tx?.amount)
   assertEquals("IN", tx?.type)
   assertEquals(memo, tx?.description)
   assertEquals(memo, TransactionParser.parse(e.copy(body=body + "; Người nhận: TEST"))?.description)
   assertNull(TransactionParser.parse(e.copy(packageName="test.other"))?.description)
   assertNull(TransactionParser.parse(e.copy(body=body.substringBeforeLast("\n")))?.description)
   assertNull(TransactionParser.parse(e.copy(body=body.replace(memo,"TK: xxxx0003")))?.description)
   assertNull(TransactionParser.parse(e.copy(body=body + "\nOTP: 123456")))
   assertNull(TransactionParser.parse(e.copy(body="Quý khách có thay đổi số dư tài khoản")))
 }
 @Test fun agribankReceivedSharedNotificationDoesNotMeanMoneyReceived() {
   val title = "Quý khách nhận được tin chia sẻ biến động số dư tài khoản"
   val body = "Số tài khoản: 8888*****0003\nSố tiền GD: +103,000 VND\nNội dung: TEST học  phí"
   val e = NotificationEnvelope("com.vnpay.Agribank3g", "Agribank Plus", title, body, 1700000000000)
   val credit = TransactionParser.parse(e)
   assertEquals(103000L, credit?.amount)
   assertEquals("IN", credit?.type)
   assertEquals("TEST học  phí", credit?.description)
   val debit = TransactionParser.parse(e.copy(body=body.replace("+103,000","-106,000")))
   assertEquals(106000L, debit?.amount)
   assertEquals("OUT", debit?.type)
   assertNull(TransactionParser.parse(e.copy(body=body.replace("+103,000","103,000"))))
 }
 @Test fun credentialsAnywhereBlockTransaction() {
   for (secret in listOf("OTP 123456", "Mã PIN1234", "Mật khẩu: bank", "SmartOTP 123456", "Mã xác nhận 123456")) {
     assertNull(TransactionParser.parse(vcb("TK +310,000 VND. Ref: DH123456789; $secret")))
     assertFalse(MemoPolicy.safe(secret))
   }
 }
}
