package vn.hunglunna.banknoti

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.WorkManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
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
            AlertDialog.Builder(this).setTitle("Quyền truy cập thông báo").setMessage("Android cấp quyền xem thông báo toàn hệ thống. Ứng dụng chỉ xử lý nguồn bạn chọn, bỏ qua mã xác thực và không lưu nội dung thô. Chỉ dùng trên thiết bị của bạn.").setPositiveButton("Mở cài đặt") { _, _ -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }.setNegativeButton("Hủy",null).show()
        }
        btnPause.setOnClickListener {
            SettingsStore.setPaused(this, !SettingsStore.isPaused(this))
            if (SettingsStore.isPaused(this)) WorkManager.getInstance(this).cancelAllWorkByTag("banknoti-sync") else WorkerScheduler.enqueuePending(this)
            refreshStatus()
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
            .setMessage("Chỉ dùng Worker do bạn quản lý, với giao dịch của chính bạn. Gửi số tiền, chiều, thời điểm và mã định danh; gồm bản ghi đang chờ. Không gửi tên ngân hàng, nội dung hay số tài khoản. Bạn có thể tắt bất kỳ lúc nào.")
            .setPositiveButton("Đồng ý bật") { _, _ -> SettingsStore.setSyncEnabled(this,true); WorkerScheduler.enqueuePending(this); refreshStatus() }
            .setNegativeButton("Không",null).show()
    }
    private fun history() {
        CoroutineScope(Dispatchers.IO).launch {
            val rows=BankNotiDatabase.get(this@MainActivity).queueDao().recent().mapNotNull { row -> runCatching {
                val tx=org.json.JSONObject(SecureStore.decrypt(row.encryptedPayload))
                "${tx.getString("type")} | ${tx.getLong("amount")} VND | ${tx.getString("transactionDate")} | ${row.status}"
            }.getOrNull() }
            withContext(Dispatchers.Main) { if(!isFinishing) AlertDialog.Builder(this@MainActivity).setTitle("50 giao dịch gần nhất").setMessage(rows.joinToString("\n").ifBlank { "Chưa có giao dịch." }).setPositiveButton("Đóng",null).show() }
        }
    }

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
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        @Suppress("DEPRECATION")
        val activities = packageManager.queryIntentActivities(
            launcherIntent,
            PackageManager.MATCH_ALL
        )

        val apps = activities
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        if (apps.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy ứng dụng có biểu tượng mở.", Toast.LENGTH_SHORT).show()
            return
        }

        val selected = SettingsStore.allowedPackages(this).toMutableSet()
        val labels = apps.map { "${it.second}  (${it.first})" }.toTypedArray()
        val checked = BooleanArray(apps.size) { index -> selected.contains(apps[index].first) }

        AlertDialog.Builder(this)
            .setTitle("Chọn ứng dụng ngân hàng / ví")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = apps[which].first
                if (isChecked) selected.add(pkg) else selected.remove(pkg)
            }
            .setPositiveButton("Lưu lựa chọn") { _, _ ->
                SettingsStore.saveAllowedPackages(this, selected)
                WorkerScheduler.enqueuePending(this)
                refreshStatus()
                Toast.makeText(this, "Đã lưu ${selected.size} ứng dụng nguồn.", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Bỏ chọn tất cả") { _, _ ->
                SettingsStore.saveAllowedPackages(this, emptySet())
                refreshStatus()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun refreshStatus() {
        val allowed = SettingsStore.allowedPackages(this)
        tvSources.text = if (allowed.isEmpty()) {
            "Chưa chọn ứng dụng. Danh sách có thể gồm mọi ứng dụng ngân hàng/ví đã cài và có biểu tượng mở."
        } else {
            "Đã chọn ${allowed.size} ứng dụng:\n" + allowed.joinToString("\n")
        }

        val component = ComponentName(this, BankNotificationListener::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )?.split(":")?.any { it.equals(component, ignoreCase = true) } == true

        val paused = SettingsStore.isPaused(this)
        tvCaptureStatus.text = when {
            !enabled -> "Chưa cấp Notification Access. Hãy cấp quyền để bắt đầu."
            paused -> "Đã cấp quyền · Đang tạm dừng nhận thông báo."
            allowed.isEmpty() -> "Đã cấp quyền · Chưa chọn ứng dụng nguồn."
            else -> "Đang bật · Theo dõi ${allowed.size} ứng dụng đã chọn."
        }
        findViewById<Button>(R.id.btnSync).text = if(SettingsStore.syncEnabled(this)) "Tắt đồng bộ Cloudflare" else "Bật đồng bộ Cloudflare (tùy chọn)"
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
