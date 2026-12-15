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
        refreshStatus()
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
            .setMessage("Chỉ dùng Worker do bạn quản lý, với giao dịch của chính bạn. Gửi số tiền, chiều, thời điểm và mã định danh; gồm bản ghi đang chờ. Không gửi tên ngân hàng hay số tài khoản. Nội dung chỉ gửi khi bạn bật chế độ duyệt riêng và duyệt từng bản ghi. Bạn có thể tắt bất kỳ lúc nào.")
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
            .setMessage("Nội dung có thể chứa thông tin riêng tư. Khi bật, bản ghi mới có nội dung sẽ chờ bạn duyệt trong Lịch sử. Chỉ gửi nội dung khi bạn đồng ý từng bản ghi; không gửi tên nguồn. Chỉ duyệt dữ liệu thử nghiệm không nhạy cảm. Các bản ghi SENT cũ không gửi lại.")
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

        WorkerScheduler.enqueuePending(this)
        Toast.makeText(this, "Đã lưu cấu hình Cloudflare.", Toast.LENGTH_SHORT).show()
        refreshStatus()
    }

    private fun chooseApps() {
        val sources = FinanceAppPicker.installed(this)
        FinanceAppPicker.show(this, sources, SettingsStore.allowedPackages(this)) { selected ->
            SettingsStore.saveAllowedPackages(this, selected)
            refreshStatus()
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
