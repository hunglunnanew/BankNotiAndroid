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
        bank("Co-opBank", "Co-opBank Mobile Banking", "CoopBank"), bank("VBSP", "VBSP SmartBanking", "NHCSXH"),
        bank("Indovina Bank", "IVB Mobile Banking"), bank("Public Bank Vietnam", "PB engage VN"),
        bank("Hong Leong Bank Vietnam", "HLB Connect Vietnam"), bank("KBank", "K PLUS Vietnam"),
        bank("Liobank"), bank("Umee"), bank("MBV Bank"), bank("Vikki", "Vikki DAB"), bank("NeoOne"),
        bank("LPBank Plus"), bank("GP.Digiplus"), bank("MSB Digital Bank"), bank("Vietbank Digital Plus"),
        bank("VIB Corp"), bank("HDBiz"), bank("KB Global Banking"),
        wallet("MobiFone Money", "MobiFone Pay"), wallet("VTC Pay", "Ví VTC Pay"), wallet("Foxpay"),
        wallet("Ví Appota", "AppotaPay"), wallet("Ví Ngân Lượng", "Ngân Lượng"), wallet("Vimass", "Ví Vimass"),
        wallet("Ví PayME", "PayME"), wallet("VETC"), wallet("Ví điện tử TrueMoney"), wallet("Bankplus"), wallet("Ví Gpay"),
        wallet("MoMo", "Ví MoMo"), wallet("ZaloPay", "Zalo Pay"), wallet("ShopeePay", "AirPay"),
        wallet("Viettel Money", "ViettelPay"), wallet("VNPAY", "Ví VNPAY"), wallet("VNPT Money", "VNPT Pay"),
        wallet("Moca", "Payoo", "SmartPay", "Ví SmartPay", "9Pay", "Ví 9Pay"),
        wallet("Google Wallet", "Samsung Wallet", "Samsung Pay", "PayPal", "WeChat Pay", "Alipay")
    )
    // Each key is the application ID used by the corresponding Google Play listing.
    private val exactPackages = mapOf(
        "com.VCB" to "VCB Digibank",
        "com.mbmobile" to "MB Bank",
        "com.vnpay.bidv" to "BIDV SmartBanking",
        "com.vietinbank.ipay" to "VietinBank iPay",
        "com.tpb.mb.gprsandroid" to "TPBank Mobile",
        "vn.com.techcombank.bb.app" to "Techcombank Mobile",
        "com.vnpay.Agribank3g" to "Agribank Plus",
        "vn.com.agribank.ebanking.ru" to "Agribank",
        "mobile.acb.com.vn" to "ACB ONE",
        "com.vnpay.vpbankonline" to "VPBank NEO",
        "com.vib.myvib2" to "MyVIB",
        "com.myvib.corp" to "VIB Corp",
        "com.sacombank.ewallet" to "Sacombank Pay",
        "vn.abbank.retail" to "ABBANK",
        "com.bab.retailUAT" to "BAC A BANK Mobile Banking",
        "com.vnpay.bvbank" to "BAOVIET Smart",
        "vn.banvietbank.mobilebanking" to "digimi",
        "com.vnpay.EximBankOmni" to "Eximbank EDigi",
        "com.hdbank.dihdbank" to "HDBank",
        "com.vnpay.hdbank" to "HDBank",
        "com.hdbank.dihdbiz" to "HDBiz",
        "com.sunshine.ksbank" to "KienlongBank Plus",
        "vn.com.lpbank.digibank" to "LPBank Plus",
        "vn.com.lpb.lienviet24h" to "LPBank",
        "com.msb.digibank.retail" to "MSB Digital Bank",
        "vn.com.msb.smartBanking" to "MSB mBank",
        "ops.namabank.com.vn" to "Nam A Bank Open Banking",
        "com.ncb.bank" to "NCB iziMobile",
        "vn.com.ocb.awe" to "OCB OMNI",
        "pgbankApp.pgbank.com.vn" to "PGBank",
        "com.pvcombank.retail" to "PVConnect",
        "vn.com.seabank.mb1" to "SeAMobile",
        "vn.shb.saha.mbanking" to "SHB SAHA",
        "com.vnpay.sgbank" to "Saigonbank Smart Banking",
        "com.vnpay.SCB" to "SCB Mobile Banking",
        "com.vn.vietaomni" to "VietABank",
        "com.vn.vietbankomni" to "Vietbank Digital Plus",
        "com.gpbank.app" to "GP.Digiplus",
        "com.vcbneo.neodigibank" to "NeoOne",
        "com.finx.vikki" to "Vikki",
        "com.vn.dongabank" to "Vikki DAB",
        "com.mbv.mobilebanking" to "MBV Bank",
        "com.vnpay.NHCSXH" to "VBSP SmartBanking",
        "com.vnpay.coopbank" to "Co-opBank Mobile Banking",
        "com.vnpay.ivb" to "IVB Mobile Banking",
        "com.vnpay.publicbank" to "PB engage VN",
        "vn.com.hongleongconnect.mobile" to "HLB Connect Vietnam",
        "com.kasikornbank.kplus.vn" to "K PLUS Vietnam",
        "com.shinhan.global.vn.bank" to "Shinhan SOL Vietnam",
        "vn.com.woori.smart" to "Woori WON Vietnam",
        "vn.cimbbank.octo" to "CIMB OCTO",
        "vn.hsbc.hsbcvietnam" to "HSBC Vietnam",
        "com.sc.mobilebanking.vn" to "SC Mobile Vietnam",
        "com.uob.mightyvn" to "UOB TMRW",
        "com.kbstar.global" to "KB Global Banking",
        "io.lifestyle.plus" to "Timo",
        "xyz.be.cake" to "Cake by VPBank",
        "com.ocb.liobank" to "Liobank",
        "vn.tnex.consumer" to "TNEX",
        "com.umee.banking" to "Umee",
        "com.mservice.momotransfer" to "MoMo",
        "vn.com.vng.zalopay" to "ZaloPay",
        "com.beeasy.toppay" to "ShopeePay",
        "com.viettel.viettelpay" to "Viettel Money",
        "vnpay.smartacccount" to "VNPAY",
        "vnptpay.vnptmedia.vnpt.com.vnptpay" to "VNPT Money",
        "com.mobifone.mmdt" to "MobiFone Money",
        "com.vtc.paygate.main" to "VTC Pay",
        "com.ftel.foxpay" to "Foxpay",
        "com.wallet.appota" to "Ví Appota",
        "com.nganluong" to "Ví Ngân Lượng",
        "com.qr.vivimass" to "Ví Vimass",
        "com.payme.app.user" to "Ví PayME",
        "vn.com.vetc.app" to "VETC",
        "vn.com.truemoney.vnwallet" to "Ví điện tử TrueMoney",
        "com.bplus" to "Bankplus",
        "com.bplus.vtpay" to "Viettel Money",
        "vn.gutina.origin" to "Ví Gpay",
        "com.vnpay.merchant" to "VNPAY",
        "vn.ninepay.ewallet" to "9Pay",
        "vn.payoo" to "Payoo",
        "com.google.android.apps.walletnfcrel" to "Google Wallet",
        "com.samsung.android.spay" to "Samsung Pay"
    )
    fun normalize(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('đ','d').replace(Regex("[^a-z0-9]+"), " ").trim()
    private val labelIndex = entries.flatMap { e -> e.aliases.map { normalize(it) to e.kind } }.toMap()
    // Only a catalogue label may be shared, never a package name or free-form app label.
    private fun catalogueLabel(packageName: String, appLabel: String) =
        normalize(exactPackages[packageName] ?: appLabel)

    fun providerId(appLabel: String, packageName: String = ""): String? =
        catalogueLabel(packageName, appLabel).takeIf { it in labelIndex }?.replace(' ', '_')

    fun classify(packageName: String, appLabel: String): Kind? = labelIndex[catalogueLabel(packageName, appLabel)]
}
