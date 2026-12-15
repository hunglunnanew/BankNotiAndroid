package vn.hunglunna.banknoti

import android.app.DatePickerDialog
import android.text.InputType
import android.widget.*
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.text.NumberFormat
import java.util.Locale

object HistoryDialog {
    private data class Entry(val row:QueuedTransaction,val tx:JSONObject) {
        val amount get()=tx.getLong("amount")
        val type get()=tx.getString("type")
        val memo get()=tx.optString("description","")
        val source get()=tx.optString("sourceLabel",tx.optString("sourcePackage","Không rõ"))
        val provider get()=FinanceAppCatalog.providerId(tx.optString("sourceLabel", ""))
        fun status(activity:MainActivity):String {
            if(row.status=="SENT") return "SENT"
            if(row.status=="FAILED") return "FAILED: ${row.lastError ?: "unknown"}"
            if(!SettingsStore.syncEnabled(activity)) return "PENDING: đồng bộ tắt"
            if(SettingsStore.isPaused(activity)) return "PENDING: tạm dừng"
            if(tx.optString("sourcePackage") !in SettingsStore.allowedPackages(activity)) return "PENDING: nguồn chưa chọn"
            val epoch=SettingsStore.memoEpoch(activity)
            if(epoch.isNotBlank()&&(MemoPolicy.safe(memo)||provider!=null)&&tx.optString("reviewEpoch")!=epoch) return "PENDING: chờ duyệt"
            return "PENDING: ${row.lastError?.takeUnless{it=="review_required"} ?: "chờ mạng / WorkManager"}"
        }
        val date get()=Instant.parse(tx.getString("transactionDate")).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    fun show(activity:MainActivity,onChange:()->Unit) {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val zone=ZoneId.systemDefault()
        val fmt=NumberFormat.getIntegerInstance(Locale("vi","VN"))
        fun money(v:Long)="${fmt.format(v)} đ"
        val panel=LinearLayout(activity).apply { orientation=LinearLayout.VERTICAL; setPadding(24,8,24,8) }
        val search=EditText(activity).apply { hint="Tìm nội dung (có/không dấu)"; isSingleLine=true }
        val direction=Spinner(activity).apply { adapter=ArrayAdapter(activity,android.R.layout.simple_spinner_dropdown_item,listOf("Tất cả","Tiền vào (+)","Tiền ra (-)")) }
        val dates=LinearLayout(activity).apply { orientation=LinearLayout.HORIZONTAL }
        var from:LocalDate?=null; var to:LocalDate?=null
        val fromBtn=Button(activity).apply { text="Từ ngày" }
        val toBtn=Button(activity).apply { text="Đến ngày" }
        dates.addView(fromBtn,LinearLayout.LayoutParams(0,-2,1f)); dates.addView(toBtn,LinearLayout.LayoutParams(0,-2,1f))
        val range=LinearLayout(activity).apply { orientation=LinearLayout.HORIZONTAL }
        val min=EditText(activity).apply { hint="Tiền tối thiểu"; inputType=InputType.TYPE_CLASS_NUMBER; isSingleLine=true }
        val max=EditText(activity).apply { hint="Tiền tối đa"; inputType=InputType.TYPE_CLASS_NUMBER; isSingleLine=true }
        range.addView(min,LinearLayout.LayoutParams(0,-2,1f)); range.addView(max,LinearLayout.LayoutParams(0,-2,1f))
        val filter=Button(activity).apply { text="Áp dụng bộ lọc" }
        val reset=Button(activity).apply { text="Đặt lại bộ lọc" }
        val summary=TextView(activity).apply { text="Đang tải..."; textSize=14f; setPadding(0,10,0,10) }
        val list=ListView(activity)
        val scroll=ScrollView(activity).apply { addView(panel) }
        list.isNestedScrollingEnabled=true
        val height=(activity.resources.displayMetrics.heightPixels*.32f).toInt()
        panel.addView(search);panel.addView(direction);panel.addView(dates);panel.addView(range);panel.addView(filter);panel.addView(reset);panel.addView(summary);panel.addView(list,LinearLayout.LayoutParams(-1,height))
        var entries:List<Entry> = emptyList(); var shown:List<Entry> = emptyList(); var skipped=0
        fun render() {
            val low=min.text.toString().toLongOrNull(); val high=max.text.toString().toLongOrNull()
            if((min.text.isNotBlank()&&low==null)||(max.text.isNotBlank()&&high==null)||(low!=null&&high!=null&&low>high)||(from!=null&&to!=null&&from!!>to!!)) { summary.text="Khoảng lọc không hợp lệ."; shown=emptyList();list.adapter=null;return }
            val q=MemoPolicy.fold(search.text.toString().trim())
            shown=entries.filter { e -> MemoPolicy.fold(e.memo).contains(q) && (direction.selectedItemPosition==0 || e.type==if(direction.selectedItemPosition==1) "IN" else "OUT") && (from==null||!e.date.isBefore(from)) && (to==null||!e.date.isAfter(to)) && (low==null||e.amount>=low) && (high==null||e.amount<=high) }
            val incoming=shown.filter{it.type=="IN"}.sumOf{it.amount};val outgoing=shown.filter{it.type=="OUT"}.sumOf{it.amount}
            summary.text="${shown.size}/${entries.size} bản ghi (tối đa 1000 gần nhất)\nVào: ${money(incoming)} · Ra: ${money(outgoing)}\nChênh lệch: ${money(incoming-outgoing)}"+if(skipped>0) "\n$skipped bản ghi không đọc được" else ""
            list.adapter=ArrayAdapter(activity,android.R.layout.simple_list_item_1,shown.map { e -> "${if(e.type=="IN") "+" else "-"}${money(e.amount)} · ${e.source}\n${e.memo.ifBlank{"Không có nội dung"}}\n${e.date} · ${e.status(activity)}" })
        }
        fun load() { scope.launch { val result=withContext(Dispatchers.IO){ BankNotiDatabase.get(activity).queueDao().historyRows().map { row -> runCatching { Entry(row,JSONObject(SecureStore.decrypt(row.encryptedPayload))).also{it.amount;it.type;it.date} }.getOrNull() } }; entries=result.filterNotNull();skipped=result.size-entries.size; render() } }
        fun datePicker(start:Boolean) { val selected=(if(start) from else to)?:LocalDate.now(zone);DatePickerDialog(activity,{_,y,m,d->val day=LocalDate.of(y,m+1,d);if(start){from=day;fromBtn.text=day.toString()}else{to=day;toBtn.text=day.toString()};render()},selected.year,selected.monthValue-1,selected.dayOfMonth).show() }
        fromBtn.setOnClickListener { datePicker(true) };toBtn.setOnClickListener { datePicker(false) };filter.setOnClickListener { render() };reset.setOnClickListener { from=null;to=null;fromBtn.text="Từ ngày";toBtn.text="Đến ngày";search.text.clear();min.text.clear();max.text.clear();direction.setSelection(0);render() }
        list.setOnItemClickListener { _,_,position,_ ->
            val e=shown.getOrNull(position)?:return@setOnItemClickListener
            val epoch=SettingsStore.memoEpoch(activity)
            val builder=AlertDialog.Builder(activity).setTitle(e.source).setMessage("${if(e.type=="IN") "+" else "-"}${money(e.amount)}\n${e.tx.getString("transactionDate")}\nNội dung: ${e.memo.ifBlank{"Không có"}}\nTrạng thái: ${e.status(activity)}")
            if(epoch.isNotBlank()&&e.row.status!="SENT"&&(MemoPolicy.safe(e.memo)||e.provider!=null)) {
                fun review(share:Boolean) { scope.launch {
                    if(SettingsStore.memoEpoch(activity)!=epoch) { Toast.makeText(activity,"Cấu hình đã đổi; mở lại lịch sử.",Toast.LENGTH_SHORT).show();return@launch }
                    val changed=withContext(Dispatchers.IO) { val tx=JSONObject(e.tx.toString()).put("reviewEpoch",epoch).put("shareMemo",share && MemoPolicy.safe(e.memo)).put("shareProvider",share && e.provider!=null); BankNotiDatabase.get(activity).queueDao().saveReview(e.row.transactionId,SecureStore.encrypt(tx.toString())) }
                    if(changed>0) WorkerScheduler.enqueue(activity,e.row.transactionId)
                    Toast.makeText(activity,if(changed>0) "Đã lưu lựa chọn. Gửi khi đồng bộ đang bật." else "Bản ghi không còn chờ gửi.",Toast.LENGTH_LONG).show();load();onChange()
                } }
                builder.setPositiveButton("Duyệt nội dung / nguồn") { _,_-> AlertDialog.Builder(activity).setTitle("Xác nhận gửi trường tùy chọn") .setMessage("Chỉ gửi dữ liệu giả lập không nhạy cảm.\nNội dung: ${e.memo.ifBlank{"Không có"}}\nMã nguồn: ${e.provider?:"Không có"}").setPositiveButton("Xác nhận") { _,_->review(true) }.setNegativeButton("Hủy",null).show() }.setNeutralButton("Chỉ gửi số tiền") { _,_->review(false) }.setNegativeButton("Đóng",null)
            } else builder.setPositiveButton("Đóng",null)
            builder.show()
        }
        val dialog=AlertDialog.Builder(activity).setTitle("Lịch sử giao dịch").setView(scroll).setPositiveButton("Đóng",null).create()
        dialog.setOnDismissListener { scope.cancel() };dialog.show();load()
    }
}
