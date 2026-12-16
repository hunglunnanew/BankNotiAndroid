package vn.hunglunna.banknoti

/** Local template families, selected by catalogue labels. Only VCB uses Ref as a transfer memo. */
object ProviderAdapterRegistry {
    data class Adapter(val id:String, val extraMemoLabels:List<String> = emptyList())
    private val generic=Adapter("generic")
    private val tpbank=Adapter("tpbank",listOf("noi dung gd","noi dung giao dich"))
    private val vcb=Adapter("vcb",listOf("noi dung gd","noi dung giao dich"))
    private val techcombank = Adapter("techcombank")
    private val wallet=Adapter("wallet",listOf("loi nhan","payment note","payment details","tin nhan"))
    fun select(label:String, packageName:String = ""):Adapter {
        val id=FinanceAppCatalog.providerId(label, packageName) ?: return generic
        return when {
            id in setOf("tpbank","tpbank_mobile") -> tpbank
            id in setOf("vietcombank","vcb_digibank","vcb_digibiz") -> vcb
            id in setOf("techcombank", "techcombank_mobile") -> techcombank
            FinanceAppCatalog.classify(packageName,label)==FinanceAppCatalog.Kind.WALLET -> wallet
            else -> generic
        }
    }
}
