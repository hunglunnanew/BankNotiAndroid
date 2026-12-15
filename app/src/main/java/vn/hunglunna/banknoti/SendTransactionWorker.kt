package vn.hunglunna.banknoti
import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.net.URI
import javax.net.ssl.HttpsURLConnection
class SendTransactionWorker(context:Context,params:WorkerParameters):Worker(context,params) {
    override fun doWork():Result=runBlocking {
        val id=inputData.getString(KEY_TRANSACTION_ID) ?: return@runBlocking Result.failure()
        val dao=BankNotiDatabase.get(applicationContext).queueDao()
        val record=dao.getById(id) ?: return@runBlocking Result.success()
        if(record.status=="SENT" || !SettingsStore.syncEnabled(applicationContext) || SettingsStore.isPaused(applicationContext)) return@runBlocking Result.success()
        val key=SettingsStore.apiKey(applicationContext)
        val url=SettingsStore.baseUrl(applicationContext)
        if(key.isBlank() || !validBase(url)) { dao.markFailed(id,"configuration"); return@runBlocking Result.failure() }
        try {
            val tx=JSONObject(SecureStore.decrypt(record.encryptedPayload))
            if(tx.getString("sourcePackage") !in SettingsStore.allowedPackages(applicationContext)) return@runBlocking Result.success()
            val body=JSONObject().put("transactionNumber",id).put("amount",tx.getLong("amount")).put("type",tx.getString("type")).put("transactionDate",tx.getString("transactionDate")).put("currency","VND")
            val memo = tx.optString("description", "")
            val provider = FinanceAppCatalog.providerId(tx.optString("sourceLabel", ""), tx.getString("sourcePackage"))
            // Honor explicit per-field refusals saved by older versions.
            if (tx.optBoolean("shareMemo", true) && MemoPolicy.safe(memo)) body.put("description", memo)
            if (tx.optBoolean("shareProvider", true) && provider != null) body.put("provider", provider)
            if (record.enrichOnly && !body.has("description") && !body.has("provider")) {
                dao.markSent(id)
                return@runBlocking Result.success()
            }
            val path = if (record.enrichOnly) "/api/transactions/enrich" else "/api/transactions"
            val conn=URI("$url$path").toURL().openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects=false
                conn.requestMethod="POST"; conn.connectTimeout=15000; conn.readTimeout=15000; conn.doOutput=true
                conn.setRequestProperty("Content-Type","application/json"); conn.setRequestProperty("X-API-Key",key)
                if(!SettingsStore.syncEnabled(applicationContext) || SettingsStore.isPaused(applicationContext) || url!=SettingsStore.baseUrl(applicationContext) || key!=SettingsStore.apiKey(applicationContext) || tx.getString("sourcePackage") !in SettingsStore.allowedPackages(applicationContext)) return@runBlocking Result.success()
                conn.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
                when(val status=conn.responseCode) {
                    200,201 -> { dao.markSent(id); Result.success() }
                    408,429,500,502,503,504 -> if(runAttemptCount<8) { dao.notePending(id,"http_$status"); Result.retry() } else {dao.markFailed(id,"retry_limit"); Result.failure()}
                    else -> {dao.markFailed(id,"http_$status"); Result.failure()}
                }
            } finally {conn.disconnect()}
        } catch(_:Exception) { if(runAttemptCount<8) { dao.notePending(id,"network_or_payload"); Result.retry() } else {dao.markFailed(id,"retry_limit"); Result.failure()} }
    }
    companion object {
        const val KEY_TRANSACTION_ID="transaction_id"
        fun validBase(value:String):Boolean=runCatching {
            val u=URI(value); u.scheme=="https" && u.host?.endsWith(".workers.dev")==true && u.userInfo==null && u.port==-1 && u.path.isNullOrEmpty() && u.query==null && u.fragment==null
        }.getOrDefault(false)
    }
}
