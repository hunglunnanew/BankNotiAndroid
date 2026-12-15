package vn.hunglunna.banknoti
import org.junit.Test
import org.junit.Assert.*
class TransactionParserTest {
 @Test fun sample(){ val tx=TransactionParser.parse(NotificationEnvelope("test.bank","Test","Biến động số dư","TK 1234 (VND) + 200,000",1700000000000)); assertEquals(200000L,tx?.amount); assertEquals("IN",tx?.type) }
 @Test fun otp(){assertNull(TransactionParser.parse(NotificationEnvelope("test.bank","Test","OTP","Đã thanh toán 100.000 VND",1700000000000)))}
}
