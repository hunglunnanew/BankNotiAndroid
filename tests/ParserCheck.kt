import vn.hunglunna.banknoti.*
fun main(){
 val cases=listOf(
 Triple("TK 1234 (VND) + 200,000 luc 12:00. So du 800,000",200000L,"IN"),
 Triple("TK 1234 (VND) - 75,000 luc 12:00",75000L,"OUT"),
 Triple("Bạn đã nhận được 150.000 VND",150000L,"IN"),
 Triple("Thanh toán thành công 50.000 đ",50000L,"OUT"),
 Triple("Credited 1,000 VND",1000L,"IN"),
 Triple("Debited 25,000 VND",25000L,"OUT"),
 Triple("Bạn đã nhận được 100 VND",100L,"IN"),
 Triple("Mã OTP: 123456. Đã thanh toán 100 VND",null,null),
 Triple("Mã xác thực: 123456. Nhận được 100 VND",null,null),
 Triple("Thanh toán không thành công 50.000 VND",null,null),
 Triple("Đang xử lý. Đã thanh toán 50.000 VND",null,null),
 Triple("Quảng cáo ưu đãi nhận được 100 VND",null,null),
 Triple("Số dư 250.000 VND",null,null),
 Triple("Giao dịch chuyển khoản 50.000 VND",null,null),
 Triple("Đã thanh toán 10.50 VND",null,null),
 Triple("Đã thanh toán 50.000 VND và nhận được 100 VND",null,null),
 Triple("Đã thanh toán 50.000 USD",null,null),
 Triple("Nhận được 0 VND",null,null),
 Triple("TK 1234 (VND) + 1.000,000",null,null),
 Triple("Thông báo mới",null,null))
 for((index,c) in cases.withIndex()){
  val p=TransactionParser.parse(NotificationEnvelope("test.bank","Test","",c.first,1700000000000,"key"))
  check(p?.amount==c.second&&p?.type==c.third){"case ${index+1}: $p"}
 }
 val e=NotificationEnvelope("test.bank","Test","","Nhận được 10.000 VND",1700000000000,"k")
 check(TransactionParser.parse(e)==TransactionParser.parse(e))
 check(TransactionParser.parse(e)?.transactionNumber!=TransactionParser.parse(e.copy(eventKey="other"))?.transactionNumber)
 val memoCases=listOf(
  "Biến động số dư +150.000 VND. Nội dung: Thanh toán đơn hàng DH001" to "Thanh toán đơn hàng DH001",
  "TK (VND) + 50,000; ND: Thanh toan don hang DH002; So du: 900000" to "Thanh toan don hang DH002",
  "Giao dịch +50.000 VND\nDiễn giải: Hoàn trả chi phí\nSố dư: 700000" to "Hoàn trả chi phí",
  "Giao dịch +50.000 VND. Nội dung: số tài khoản 123456789" to null,
  "Giao dịch +50.000 VND. Nội dung: user@example.test" to null,
  "Giao dịch +50.000 VND. ND: 090 123 4567" to null,
  "Giao dịch +50.000 VND" to null,
  "Giao dịch +50.000 VND. ND: A\nND: B" to null,
  "Giao dịch +50.000 VND. Nội dung: OTP 123456" to null)
 for((body,expected) in memoCases) { val result=TransactionParser.parse(e.copy(body=body));check(result?.description==expected){"memo case: $body -> $result"};if(!body.contains("OTP")) check(result!=null) }
 check(MemoPolicy.fold("Thanh toán ĐƠN HÀNG")=="thanh toan don hang")

 val adapterCases=listOf(
  Triple("TPBank Mobile","PS: +50.000 VND\nND: TEST Thanh toán DH001\nSD khả dụng: 300.000 VND","TEST Thanh toán DH001"),
  Triple("VCB Digibank","Số dư TK +60.000 VND; Ref: DEMO; Nội dung: TEST Hoàn tiền","TEST Hoàn tiền"),
  Triple("MoMo","Bạn đã nhận được 70.000 VND; Lời nhắn: TEST Đơn hàng","TEST Đơn hàng"),
  Triple("Ví giả lập","Giao dịch +80.000 VND; Payment note: TEST Order","TEST Order"),
  Triple("VCB Digibank","Giao dịch +90.000 VND; Ref: DEMO",null),
  Triple("TPBank Mobile","PS: +50.000 VND; ND: so tai khoan 123456789",null),
  Triple("TPBank Mobile","PS: +50.000 VND; ND: TEST A; ND: TEST B",null)
 )
 for((source,body,memo) in adapterCases){val tx=TransactionParser.parse(e.copy(appLabel=source,body=body));check(tx!=null && tx.description==memo){"adapter test failed: $source"}}
 check(TransactionParser.parse(e.copy(appLabel="TPBank Mobile",body="PS: 50.000 VND; ND: TEST"))==null)
 check(FinanceAppCatalog.providerId("TPBank Mobile")=="tpbank_mobile")
 check(FinanceAppCatalog.providerId("Unknown personal name")==null)
 println("PASS: 7 adapter cases + 3 ambiguity/catalogue checks")
 println("PASS: ${memoCases.size} memo cases + accent normalization")
 println("PASS: ${cases.size} parser cases + 2 identity checks")

 val vcb = e.copy(appLabel="VCB Digibank",body="So du TK TEST +50,000 VND. Ref\nTESTPREFIXDHABCDEFGHJK.111111.TEST NAME")
 val order = "DHABCDEFGHJK"
 check(TransactionParser.parse(vcb)?.description == order)
 check(TransactionParser.parse(vcb)?.amount == 50000L)
 check(TransactionParser.parse(vcb)?.type == "IN")
 check(TransactionParser.parse(vcb.copy(appLabel="Test"))?.description == null)
 check(TransactionParser.parse(vcb.copy(body=vcb.body.replace("+50,000","-50,000")))?.description == null)
 check(TransactionParser.parse(vcb.copy(body=vcb.body.replace("Ref","Other")))?.description == null)
 check(TransactionParser.parse(vcb.copy(body=vcb.body+" DHJKLMNPQRST"))?.description == null)
 check(TransactionParser.parse(vcb.copy(body=vcb.body+" Ref: TESTPREFIXDHABCDEFGHJK.111111"))?.description == order)
 check(TransactionParser.parse(vcb.copy(body=vcb.body+" OTP 123456")) == null)
 check(VcbRefOrderParser.extract("Ref: TESTPREFIXDHABCDEFGHJKA.111111") == null)
 check(VcbRefOrderParser.extract("Ref: 123456789.TEST NAME") == null)
 check(MemoPolicy.safe(order))
 println("PASS: 12 VCB Ref checks")
}
