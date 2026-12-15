package vn.hunglunna.banknoti

import java.text.Normalizer
import java.util.Locale

/** Local UI classification, not authentication of an app or its developer. */
object FinanceAppCatalog {
    enum class Kind { BANK, WALLET }
    private data class Entry(val kind: Kind, val aliases: List<String>)
    private fun bank(vararg names: String) = Entry(Kind.BANK, names.toList())
    private fun wallet(vararg names: String) = Entry(Kind.WALLET, names.toList())
    private val entries = listOf(
        bank("ACB", "ACB ONE", "ACB ONE BIZ"), bank("MB Bank", "MBBank", "MB Business"),
        bank("Vietcombank", "VCB Digibank", "VCB DigiBiz"), bank("BIDV", "BIDV SmartBanking", "BIDV iBank"),
        bank("VietinBank", "VietinBank iPay", "VietinBank eFAST"), bank("Techcombank", "Techcombank Mobile"),
        bank("TPBank", "TPBank Mobile"), bank("VPBank", "VPBank NEO", "VPBank NEO Biz"),
        bank("Agribank", "Agribank Plus", "Agribank E-Mobile Banking"), bank("Sacombank", "Sacombank Pay", "Sacombank mBanking"),
        bank("VIB", "MyVIB"), bank("SHB", "SHB Mobile", "SHB SAHA"), bank("OCB", "OCB OMNI"),
        bank("HDBank", "HDBank Mobile Banking"), bank("LPBank", "LienVietPostBank", "LienViet24h"),
        bank("Eximbank", "Eximbank EDigi", "Eximbank Mobile Banking"), bank("MSB", "MSB mBank", "MSB Plus"),
        bank("Nam A Bank", "Nam A Bank Open Banking"), bank("ABBANK", "AB Ditizen"),
        bank("SeABank", "SeAMobile"), bank("BAC A BANK", "Bac A Bank Mobile Banking"),
        bank("BaoViet Bank", "BAOVIET Smart", "BAOVIET Bank"), bank("KienlongBank", "KienlongBank Plus"),
        bank("NCB", "NCB iziMobile"), bank("VietABank", "Viet A Bank", "VietABank EzMobile"),
        bank("VietBank", "VietBank Digital"), bank("BVBank", "digimi", "Ban Viet Bank"),
        bank("PGBank", "PGBank App"), bank("Saigonbank", "Saigonbank Smart Banking"),
        bank("SCB", "SCB S-Connect", "SCB Mobile Banking"), bank("PVcomBank", "PVConnect", "PVcomBank Mobile Banking"),
        bank("VRB", "VRB mBanking"), bank("GPBank", "GPBank Mobile Banking"), bank("OceanBank", "MBV", "MBV Mobile"),
        bank("CBBank", "VCBNeo", "VCBNeo Mobile"), bank("DongA Bank", "DongA Internet Banking", "Vikki Bank", "Vikki Digital Bank"),
        bank("Shinhan Bank", "Shinhan SOL Vietnam", "Shinhan SOL"), bank("Woori Bank", "Woori WON Vietnam", "Woori WON Banking Vietnam"),
        bank("UOB Vietnam", "UOB TMRW", "HSBC Vietnam", "HSBC VN", "Standard Chartered Vietnam", "SC Mobile Vietnam"),
        bank("CIMB Vietnam", "CIMB OCTO", "Timo", "Timo Digital Bank", "TNEX", "Cake by VPBank", "Ubank"),
        wallet("MoMo", "Ví MoMo"), wallet("ZaloPay", "Zalo Pay"), wallet("ShopeePay", "AirPay"),
        wallet("Viettel Money", "ViettelPay"), wallet("VNPAY", "Ví VNPAY"), wallet("VNPT Money", "VNPT Pay"),
        wallet("Moca", "Payoo", "SmartPay", "Ví SmartPay", "9Pay", "Ví 9Pay"),
        wallet("Google Wallet", "Samsung Wallet", "Samsung Pay", "PayPal", "WeChat Pay", "Alipay")
    )
    // Exact known identifiers are supplementary; labels cover other installed variants.
    private val exactPackages = mapOf(
        "com.mservice.momotransfer" to Kind.WALLET,
        "vn.com.vng.zalopay" to Kind.WALLET,
        "com.viettel.viettelpay" to Kind.WALLET,
        "com.mbmobile" to Kind.BANK,
        "com.google.android.apps.walletnfcrel" to Kind.WALLET,
        "com.samsung.android.spay" to Kind.WALLET
    )
    fun normalize(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('đ','d').replace(Regex("[^a-z0-9]+"), " ").trim()
    private val labelIndex = entries.flatMap { e -> e.aliases.map { normalize(it) to e.kind } }.toMap()
    // Only a catalogue label may be shared, never a package name or free-form app label.
    fun providerId(appLabel: String): String? = normalize(appLabel).takeIf { it in labelIndex }?.replace(' ', '_')
    fun classify(packageName: String, appLabel: String): Kind? =
        exactPackages[packageName.lowercase(Locale.ROOT)] ?: labelIndex[normalize(appLabel)]
}
