package vn.hunglunna.banknoti

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatCheckBox

object FinanceAppPicker {
    class Source(val packageName: String, val label: String, val kind: FinanceAppCatalog.Kind?, loadIcon: () -> Drawable) {
        val icon: Drawable by lazy(loadIcon)
    }
    fun installed(context: Context): List<Source> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val matches = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return matches.distinctBy { it.activityInfo.packageName }.mapNotNull { info ->
            val pkg = info.activityInfo.packageName
            if (pkg == context.packageName || !info.activityInfo.enabled || !info.activityInfo.applicationInfo.enabled) return@mapNotNull null
            val label = pm.getApplicationLabel(info.activityInfo.applicationInfo).toString()
            val kind = FinanceAppCatalog.classify(pkg, label)
            Source(pkg, label, kind) { info.loadIcon(pm) }
        }.sortedWith(compareBy<Source>({ it.kind?.ordinal ?: Int.MAX_VALUE }, { FinanceAppCatalog.normalize(it.label) }))
    }
    fun show(context: Context, sources: List<Source>, previous: Set<String>, onSave: (Set<String>) -> Unit) {
        fun dp(v: Int) = (v * context.resources.displayMetrics.density + .5f).toInt()
        val selected = previous.intersect(sources.map { it.packageName }.toSet()).toMutableSet()
        val panel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(4)) }
        val caption = TextView(context).apply { textSize = 13f; setTextColor(Color.rgb(71,85,105)); setPadding(0,0,0,dp(8)) }
        val search = EditText(context).apply { hint = "Tìm ngân hàng hoặc ví"; isSingleLine = true; textSize = 15f; setPadding(dp(12),dp(10),dp(12),dp(10)); setBackgroundResource(R.drawable.bna_input) }
        val showOther = AppCompatCheckBox(context).apply { text = "Hiện cả ứng dụng chưa nhận diện" }
        val empty = TextView(context).apply { text = "Không tìm thấy ứng dụng phù hợp."; setPadding(dp(8),dp(20),dp(8),dp(20)); textSize = 14f }
        val list = ListView(context).apply { dividerHeight = dp(1); setBackgroundColor(Color.WHITE) }
        val height = minOf(dp(360), (context.resources.displayMetrics.heightPixels * .38f).toInt())
        panel.addView(caption)
        panel.addView(search, LinearLayout.LayoutParams(-1, dp(48)))
        panel.addView(showOther)
        panel.addView(empty)
        panel.addView(list, LinearLayout.LayoutParams(-1, height))
        var shown = sources
        val adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(position: Int) = shown[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val source = getItem(position)
                val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4),dp(8),dp(4),dp(8)); minimumHeight = dp(64) }
                val icon = ImageView(context).apply { setImageDrawable(source.icon); contentDescription = null }
                row.addView(icon, LinearLayout.LayoutParams(dp(42),dp(42)))
                val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12),0,dp(4),0) }
                texts.addView(TextView(context).apply { text = source.label; textSize = 16f; setTypeface(null,Typeface.BOLD); setTextColor(Color.rgb(15,23,42)) })
                texts.addView(TextView(context).apply { text = when(source.kind) {
                    FinanceAppCatalog.Kind.BANK -> "Ngân hàng"
                    FinanceAppCatalog.Kind.WALLET -> "Ví điện tử"
                    null -> source.packageName
                }; textSize = 12f; setTextColor(Color.rgb(71,85,105)) })
                row.addView(texts, LinearLayout.LayoutParams(0,-2,1f))
                val check = AppCompatCheckBox(context).apply { isChecked = source.packageName in selected; contentDescription = "Chọn ${source.label}"; buttonTintList = ColorStateList.valueOf(Color.rgb(37,99,235)) }
                fun update(checked: Boolean) { if(checked) selected.add(source.packageName) else selected.remove(source.packageName); caption.text = "${selected.size} đã chọn" }
                check.setOnCheckedChangeListener { _, checked -> update(checked) }
                row.addView(check)
                row.setOnClickListener { check.isChecked = !check.isChecked }
                return row
            }
        }
        list.adapter = adapter
        fun refresh(query: String) {
            val q = FinanceAppCatalog.normalize(query)
            shown = sources.filter {
                val visible = it.kind != null || it.packageName in selected || showOther.isChecked
                visible && (FinanceAppCatalog.normalize(it.label).contains(q) || FinanceAppCatalog.normalize(it.packageName).contains(q))
            }
            empty.visibility = if(shown.isEmpty()) View.VISIBLE else View.GONE
            list.visibility = if(shown.isEmpty()) View.GONE else View.VISIBLE
            caption.text = "${selected.size} đã chọn"
            adapter.notifyDataSetChanged()
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refresh(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        showOther.setOnCheckedChangeListener { _, _ -> refresh(search.text.toString()) }
        refresh("")
        AlertDialog.Builder(context).setTitle("Ngân hàng & ví điện tử")
            .setView(panel).setPositiveButton("Lưu lựa chọn") { _, _ -> onSave(selected.toSet()) }
            .setNeutralButton("Bỏ chọn hết") { _, _ -> onSave(emptySet()) }
            .setNegativeButton("Hủy", null).show()
    }
}
