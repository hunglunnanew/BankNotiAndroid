package vn.hunglunna.banknoti

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.WorkManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var etBaseUrl: EditText
    private lateinit var etApiKey: EditText
    private lateinit var tvSources: TextView
    private lateinit var tvCaptureStatus: TextView
    private lateinit var btnPause: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etBaseUrl = findViewById(R.id.etBaseUrl)
        etApiKey = findViewById(R.id.etApiKey)
        tvSources = findViewById(R.id.tvSources)
        tvCaptureStatus = findViewById(R.id.tvCaptureStatus)
        btnPause = findViewById(R.id.btnPause)

        etBaseUrl.setText(SettingsStore.baseUrl(this))
        etApiKey.hint = if (SettingsStore.apiKey(this).isNotBlank()) {
            "API key đã được mã hóa và lưu (nhập mới để thay)"
        } else {
            "BANK_API_KEY"
        }

        findViewById<Button>(R.id.btnSave).setOnClickListener { saveSettings() }
        findViewById<Button>(R.id.btnChooseApps).setOnClickListener { chooseApps() }
        findViewById<Button>(R.id.btnNotificationAccess).setOnClickListener {
            AlertDialog.Builder(this).setTitle("Quyền truy cập thông báo").setMessage("Android cấp quyền xem thông báo toàn hệ thống. Ứng dụng chỉ xử lý nguồn bạn chọn, bỏ qua mã xác thực và không lưu nội dung thô. Nội dung chuyển khoản có nhãn rõ ràng, đã lọc, được lưu mã hóa cục bộ. Chỉ dùng trên thiết bị của bạn.").setPositiveButton("Mở cài đặt") { _, _ -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }.setNegativeButton("Hủy",null).show()
        }
        btnPause.setOnClickListener {
            if(SettingsStore.isPaused(this)) {
                AlertDialog.Builder(this).setTitle("Tiếp tục nhận thông báo?")
                    .setMessage("Lưu cục bộ số tiền, loại, thời gian và nội dung chuyển khoản đã lọc nếu thông báo có nhãn rõ. Không lưu thông báo thô. Chỉ dùng thiết bị và nguồn do bạn quản lý.")
                    .setPositiveButton("Tiếp tục") { _,_ -> SettingsStore.setPaused(this,false); WorkerScheduler.enqueuePending(this);refreshStatus() }
                    .setNegativeButton("Hủy",null).show()
            } else { SettingsStore.setPaused(this,true); WorkManager.getInstance(this).cancelAllWorkByTag("banknoti-sync");refreshStatus() }
        }
        findViewById<Button>(R.id.btnRetry).setOnClickListener {
            WorkerScheduler.enqueuePending(this, resetFailed = true)
            Toast.makeText(this, "Đã xếp hàng gửi lại các giao dịch đang chờ.", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnRoutinesGuide).setOnClickListener { showRoutinesGuide() }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName"))
            )
        }

        findViewById<Button>(R.id.btnSync).setOnClickListener { toggleSync() }
        findViewById<Button>(R.id.btnHistory).setOnClickListener { history() }
        findViewById<Button>(R.id.btnMemoReview).setOnClickListener { toggleMemoReview() }
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            AlertDialog.Builder(this).setMessage("Xóa dữ liệu cục bộ? Không xóa dữ liệu đã đồng bộ.").setPositiveButton("Xóa") { _, _ ->
                SettingsStore.setSyncEnabled(this, false)
                SettingsStore.setPaused(this, true)
                WorkManager.getInstance(this).cancelAllWorkByTag("banknoti-sync")
                CoroutineScope(Dispatchers.IO).launch { BankNotiDatabase.get(this@MainActivity).queueDao().clear(); withContext(Dispatchers.Main) { refreshStatus() } }
            }.setNegativeButton("Hủy",null).show()
        }
        findViewById<Button>(R.id.btnPrivacySettings).setOnClickListener { privacySettings() }
        findViewById<Button>(R.id.btnParserLab).setOnClickListener { ParserTestLab.show(this) }
        findViewById<Button>(R.id.btnHealth).setOnClickListener { checkConnection() }
        refreshStatus()
    }

    private fun privacySettings() {
        val choices = arrayOf(
            if (SettingsStore.isPaused(this)) "Tiếp tục nhận thông báo" else "Tạm dừng nhận thông báo",
            if (SettingsStore.syncEnabled(this)) "Tắt đồng bộ Cloudflare" else "Bật đồng bộ Cloudflare",
            if (SettingsStore.memoEpoch(this).isBlank()) "Bật duyệt nội dung / nguồn" else "Tắt duyệt nội dung / nguồn",
            "Quản lý quyền Notification Access"
        )
        AlertDialog.Builder(this).setTitle("Cài đặt quyền riêng tư").setItems(choices) { _, index ->
            when(index) {
                0 -> btnPause.performClick()
                1 -> toggleSync()
                2 -> toggleMemoReview()
                3 -> findViewById<Button>(R.id.btnNotificationAccess).performClick()
            }
        }.setNegativeButton("Đóng",null).show()
    }

    private fun checkConnection() {
        val url=SettingsStore.baseUrl(this); val key=SettingsStore.apiKey(this)
        if(!SendTransactionWorker.validBase(url)||key.isBlank()) { Toast.makeText(this,"Chưa lưu cấu hình.",Toast.LENGTH_SHORT).show();return }
        CoroutineScope(Dispatchers.IO).launch {
            val status=runCatching {
                val conn=java.net.URI("$url/api/health").toURL().openConnection() as javax.net.ssl.HttpsURLConnection
                try { conn.instanceFollowRedirects=false;conn.connectTimeout=10000;conn.readTimeout=10000;conn.setRequestProperty("X-API-Key",key);conn.responseCode } finally {conn.disconnect()}
            }.getOrDefault(-1)
            val msg=when(status){200->"API, khóa ghi và schema D1 V2.4 hoạt động. Không gửi giao dịch.";401->"Khóa ghi không hợp lệ.";404->"Worker chưa hỗ trợ health check V2.4.";503,500->"Worker hoặc D1 chưa sẵn sàng.";-1->"Không kết nối được.";else->"HTTP $status"}
            withContext(Dispatchers.Main){if(!isFinishing&&!isDestroyed) AlertDialog.Builder(this@MainActivity).setTitle("Kiểm tra kết nối").setMessage(msg).setPositiveButton("Đóng",null).show()}
        }
    }

    private fun toggleSync() {
        if (SettingsStore.syncEnabled(this)) {
            SettingsStore.setSyncEnabled(this,false)
            WorkManager.getInstance(this).cancelAllWorkByTag("banknoti-sync")
            refreshStatus(); return
        }
        if (!SendTransactionWorker.validBase(SettingsStore.baseUrl(this)) || SettingsStore.apiKey(this).isBlank()) {
            Toast.makeText(this,"Lưu Worker riêng và khóa ghi trước.",Toast.LENGTH_LONG).show(); return
        }
        AlertDialog.Builder(this).setTitle("Cho phép đồng bộ Cloudflare?")
            .setMessage("Chỉ dùng Worker do bạn quản lý, với giao dịch của chính bạn. Gửi số tiền, chiều, thời điểm và mã định danh; gồm bản ghi đang chờ. Không gửi số tài khoản. Nội dung và mã nguồn ngân hàng trong danh mục chỉ gửi khi bạn bật chế độ duyệt riêng và duyệt từng bản ghi. Bạn có thể tắt bất kỳ lúc nào.")
            .setPositiveButton("Đồng ý bật") { _, _ -> SettingsStore.setSyncEnabled(this,true); WorkerScheduler.enqueuePending(this); refreshStatus() }
            .setNegativeButton("Không",null).show()
    }
    private fun toggleMemoReview() {
        if(SettingsStore.memoEpoch(this).isNotBlank()) {
            AlertDialog.Builder(this).setTitle("Tắt chia sẻ nội dung?")
                .setMessage("Các bản ghi đang chờ sẽ chỉ gửi số tiền và trường cơ bản. Nội dung đã gửi không tự bị xóa.")
                .setPositiveButton("Tắt") { _,_ -> SettingsStore.setMemoReview(this,false); WorkerScheduler.enqueuePending(this); refreshStatus() }
                .setNegativeButton("Hủy",null).show(); return
        }
        if(!SettingsStore.syncEnabled(this)) { Toast.makeText(this,"Bật đồng bộ cơ bản trước.",Toast.LENGTH_LONG).show(); return }
        AlertDialog.Builder(this).setTitle("Duyệt nội dung từng giao dịch")
            .setMessage("Nội dung có thể chứa thông tin riêng tư. Khi bật, bản ghi mới có nội dung sẽ chờ bạn duyệt trong Lịch sử. Chỉ gửi nội dung khi bạn đồng ý từng bản ghi; mã nguồn trong danh mục chỉ gửi khi duyệt từng bản ghi. Chỉ duyệt dữ liệu thử nghiệm không nhạy cảm. Các bản ghi SENT cũ không gửi lại.")
            .setPositiveButton("Bật chế độ duyệt") { _,_ -> SettingsStore.setMemoReview(this,true); refreshStatus() }
            .setNegativeButton("Hủy",null).show()
    }
    private fun history() { HistoryDialog.show(this) { refreshStatus() } }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        WorkerScheduler.enqueuePending(this)
    }

    private fun saveSettings() {
        val baseUrl = etBaseUrl.text.toString().trim().trimEnd('/')
        if (!SendTransactionWorker.validBase(baseUrl)) {
            Toast.makeText(this, "Worker URL phải là HTTPS workers.dev, không có path", Toast.LENGTH_LONG).show()
            return
        }

        if (baseUrl != SettingsStore.baseUrl(this) || etApiKey.text.isNotBlank()) {
            SettingsStore.setSyncEnabled(this,false)
            WorkManager.getInstance(this).cancelAllWorkByTag("banknoti-sync")
        }
        SettingsStore.saveBaseUrl(this, baseUrl)
        val newKey = etApiKey.text.toString().trim()
        if (newKey.isNotBlank()) {
            runCatching { SettingsStore.saveApiKey(this, newKey) }
                .onFailure {
                    Toast.makeText(this, "Không thể mã hóa API key bằng Android Keystore.", Toast.LENGTH_LONG).show()
                    return
                }
            etApiKey.text.clear()
            etApiKey.hint = "API key đã được mã hóa và lưu"
        }

        Toast.makeText(this, "Đã lưu cấu hình Cloudflare.", Toast.LENGTH_SHORT).show()
        refreshStatus()
        if(!SettingsStore.syncEnabled(this) && SettingsStore.apiKey(this).length>=24) {
            AlertDialog.Builder(this).setTitle("Hoàn tất thiết lập một lần")
                .setMessage("Chỉ dùng môi trường thử nghiệm và nguồn đã chọn. Trước khi đồng ý, kiểm tra hàng đợi chỉ chứa dữ liệu được phép gửi. Đồng ý tự đồng bộ các trường cơ bản của cả bản ghi đang chờ và mới? Nội dung và nguồn vẫn phải duyệt riêng. Có thể dừng trong Cài đặt quyền riêng tư.")
                .setPositiveButton("Đồng ý thiết lập") { _,_ ->
                    SettingsStore.setPaused(this,false); SettingsStore.setSyncEnabled(this,true)
                    WorkerScheduler.enqueuePending(this);refreshStatus()
                }.setNeutralButton("Thiết lập và duyệt nội dung") { _,_ ->
                    SettingsStore.setSyncEnabled(this,true);SettingsStore.setMemoReview(this,true)
                    SettingsStore.setPaused(this,false);WorkerScheduler.enqueuePending(this);refreshStatus()
                }.setNegativeButton("Chỉ lưu cấu hình",null).show()
        }
    }

    private fun chooseApps() {
        val sources = FinanceAppPicker.installed(this)
        FinanceAppPicker.show(this, sources, SettingsStore.allowedPackages(this)) { selected ->
            SettingsStore.saveAllowedPackages(this, selected)
            refreshStatus()
            WorkerScheduler.enqueuePending(this)
            Toast.makeText(this, "Đã lưu ${selected.size} ứng dụng nguồn.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshStatus() {
        val allowed = SettingsStore.allowedPackages(this)
        val recognized = FinanceAppPicker.installed(this)
        val names = recognized.filter { it.packageName in allowed }.map { it.label }
        tvSources.text = if (names.isEmpty()) {
            "Chưa chọn nguồn · ${recognized.size} ứng dụng được nhận diện"
        } else {
            "${names.size} nguồn đã chọn · ${recognized.size} ứng dụng được nhận diện\n" + names.joinToString(" • ")
        }
        findViewById<TextView>(R.id.tvSourceCount).text = names.size.toString()
        findViewById<TextView>(R.id.tvSyncStatus).text = if (SettingsStore.syncEnabled(this)) "Đã bật" else "Tắt"


        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )?.split(":")?.any { ComponentName.unflattenFromString(it) == ComponentName(this, BankNotificationListener::class.java) } == true

        val paused = SettingsStore.isPaused(this)
        tvCaptureStatus.text = when {
            !enabled -> "Chưa cấp Notification Access. Hãy cấp quyền để bắt đầu."
            paused -> "Đã cấp quyền · Đang tạm dừng nhận thông báo."
            allowed.isEmpty() -> "Đã cấp quyền · Chưa chọn ứng dụng nguồn."
            else -> "Đang bật · Theo dõi ${allowed.size} ứng dụng đã chọn."
        }
        findViewById<Button>(R.id.btnSync).text = if(SettingsStore.syncEnabled(this)) "Tắt đồng bộ Cloudflare" else "Bật đồng bộ Cloudflare (tùy chọn)"
        findViewById<Button>(R.id.btnMemoReview).text = if(SettingsStore.memoEpoch(this).isNotBlank()) "Tắt duyệt nội dung trước khi gửi" else "Bật duyệt nội dung trước khi gửi"
        btnPause.text = if (paused) "Tiếp tục nhận thông báo" else "Tạm dừng nhận thông báo"
    }

    private fun showRoutinesGuide() {
        AlertDialog.Builder(this)
            .setTitle("Samsung Bixby Routines")
            .setMessage(
                "Trên Android 12/One UI Core 4.1, Samsung có thể cung cấp Bixby Routines tùy model và firmware.\n\n" +
                    "Gợi ý nếu máy có mục này:\n" +
                    "1. Mở Cài đặt và tìm “Bixby Routines” hoặc “Routines”.\n" +
                    "2. Tạo routine: Khi đang sạc → tắt Power saving mode (nếu có hành động này).\n" +
                    "3. Khi routine kết thúc, cho phép khôi phục trạng thái trước đó.\n\n" +
                    "Nếu firmware hỗ trợ, có thể chọn hành động Mở ứng dụng BankNotiAndroid để xem trạng thái. Routines chỉ điều chỉnh điều kiện/cài đặt hệ thống. Nó không đọc nội dung giao dịch và không gửi API. BankNotiAndroid vẫn nhận thông báo bằng Notification Access và gửi nền bằng WorkManager.\n\n" +
                    "Nếu A12 của bạn không có Bixby Routines, bỏ qua phần này; ứng dụng vẫn hoạt động độc lập."
            )
            .setPositiveButton("Đã hiểu", null)
            .show()
    }
}
