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
}
