package vn.hunglunna.banknoti

/** Local template families, selected by catalogue labels. Generic Ref fields are not memos; VCB may yield a narrow checkout order token. */
object ProviderAdapterRegistry {
    data class Adapter(val id:String, val extraMemoLabels:List<String> = emptyList(), val signedField:Boolean=false)
    private val generic=Adapter("generic")
    private val tpbank=Adapter("tpbank",listOf("noi dung gd","noi dung giao dich"),true)
    private val vcb=Adapter("vcb",listOf("noi dung gd","noi dung giao dich"))
    private val wallet=Adapter("wallet",listOf("loi nhan","payment note","payment details","tin nhan"))
    fun select(label:String):Adapter {
        val id=FinanceAppCatalog.providerId(label) ?: return generic
        return when {
            id in setOf("tpbank","tpbank_mobile") -> tpbank
            id in setOf("vietcombank","vcb_digibank","vcb_digibiz") -> vcb
            FinanceAppCatalog.classify("",label)==FinanceAppCatalog.Kind.WALLET -> wallet
            else -> generic
        }
    }
}
