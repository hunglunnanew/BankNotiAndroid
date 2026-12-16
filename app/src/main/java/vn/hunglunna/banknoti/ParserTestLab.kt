package vn.hunglunna.banknoti

import android.widget.*
import android.text.InputType
import androidx.appcompat.app.AlertDialog

/** In-memory manual testing only. No notification permission, DB or network used. */
object ParserTestLab {
    fun show(activity:MainActivity) {
        val samples=listOf(
            Triple("TPBank Mobile","Biến động số dư","PS: +50.000 VND\nND: TEST Thanh toán DH001\nSD khả dụng: 300.000 VND"),
            Triple("VCB Digibank","Tin chia sẻ nhận biến động số dư","Số dư TK VCB xxxxx0001 +50,000 lúc 01-02-2025 10:20:30. Ref: TEST.Đơn  DH12345"),
            Triple("Agribank Plus","Quý khách nhận được tin chia sẻ biến động số dư tài khoản","Số tài khoản: ****0003\nSố tiền GD: +103,000 VND\nNội dung: TEST học  phí"),
            Triple("Techcombank Mobile","Thông báo","TK: xxxx0002\nSo tien GD: +9,000,111 VND\nSo du: 8,765,432\nchuyen tien DH98765"),
            Triple("VBSP SmartBanking","Báo có","Số tiền giao dịch: VND 310,000; ND Học phí tháng 5; Số dư: 900.000 VND"),
            Triple("VTC Pay","Ví điện tử","Bạn vừa nhận 125.000 đồng. Lời nhắn: Đặng  Hà đợt 2"),
            Triple("MoMo","Thông báo","Bạn đã nhận được 70.000 VND; Lời nhắn: TEST Đơn hàng"),
            Triple("Ví giả lập","Thông báo","Giao dịch +80.000 VND; Payment note: TEST Order"),
            Triple("Ví giả lập","Thông báo","Giao dịch +90.000 VND; Ref: DEMO")
        )
        val panel=LinearLayout(activity).apply{orientation=LinearLayout.VERTICAL;setPadding(24,8,24,8)}
        val warning=TextView(activity).apply{text="Chỉ nhập mẫu giả lập đã loại thông tin riêng tư. Không lưu, không gửi, không tạo giao dịch."}
        val picker=Spinner(activity).apply{adapter=ArrayAdapter(activity,android.R.layout.simple_spinner_dropdown_item,samples.map{it.first}+"Mẫu tự nhập")}
        val source=EditText(activity).apply{hint="Tên nguồn giả lập";isSingleLine=true}
        val title=EditText(activity).apply{hint="Tiêu đề giả lập";isSingleLine=true}
        val body=EditText(activity).apply{hint="Nội dung mẫu giả lập";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE;minLines=3;maxLines=6}
        val run=Button(activity).apply{text="Phân tích cục bộ"}
        val result=TextView(activity).apply{text="Chưa kiểm thử"}
        for(v in listOf(warning,picker,source,title,body,run,result))panel.addView(v)
        picker.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:AdapterView<*>?) {}
            override fun onItemSelected(parent:AdapterView<*>?,view:android.view.View?,position:Int,id:Long){
                val s=samples.getOrNull(position);source.setText(s?.first.orEmpty());title.setText(s?.second.orEmpty());body.setText(s?.third.orEmpty());result.text="Chưa kiểm thử"
            }
        }
        run.setOnClickListener {
            val label=source.text.toString().take(80)
            val envelope=NotificationEnvelope("test.synthetic",label,title.text.toString(),body.text.toString(),1700000000000L,"synthetic")
            val tx=TransactionParser.parse(envelope)
            val diagnostic=TransactionParser.diagnose(envelope)
            val family=ProviderAdapterRegistry.select(label).id
            result.text=if(tx==null) "Adapter: $family · $diagnostic\nUNKNOWN: mẫu không rõ, bị chặn hoặc không có giao dịch hợp lệ." else "Adapter: $family · $diagnostic\n${tx.type} · ${tx.amount} VND\nNội dung: ${tx.description ?: "Không có nhãn an toàn / không chắc chắn"}\nChỉ là kết quả giả lập."
        }
        val scroll=ScrollView(activity).apply{addView(panel)}
        AlertDialog.Builder(activity).setTitle("Parser Test Lab").setView(scroll).setPositiveButton("Đóng",null).show()
    }
}
