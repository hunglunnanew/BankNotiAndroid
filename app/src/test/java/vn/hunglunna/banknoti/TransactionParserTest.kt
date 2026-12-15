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

 @Test fun vcbRefOrder(){
   val e=NotificationEnvelope("test.synthetic","VCB Digibank","Thong bao VCB","So du TK TEST +50,000 VND. Ref\nTESTPREFIXDHABCDEFGHJK.111111.TEST NAME",1700000000000)
   val tx=TransactionParser.parse(e)
   assertEquals(50000L,tx?.amount);assertEquals("IN",tx?.type);assertEquals("DHABCDEFGHJK",tx?.description)
   assertNull(TransactionParser.parse(e.copy(appLabel="Test"))?.description)
   assertNull(TransactionParser.parse(e.copy(body=e.body.replace("+50,000","-50,000")))?.description)
   assertNull(TransactionParser.parse(e.copy(body=e.body+" DHJKLMNPQRST"))?.description)
   assertNull(TransactionParser.parse(e.copy(body=e.body.replace("Ref","Other")))?.description)
   assertNull(TransactionParser.parse(e.copy(body=e.body+" OTP 123456")))
 }
}
