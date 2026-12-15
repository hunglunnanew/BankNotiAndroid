package vn.hunglunna.banknoti
import org.junit.Assert.*
import org.junit.Test
class FinanceAppCatalogTest {
    @Test fun recognizedBanks() {
        for (name in listOf("ACB ONE", "MB Bank", "VCB Digibank", "BIDV SmartBanking", "VietinBank iPay", "MyVIB", "Agribank Plus", "TNEX", "Cake by VPBank"))
            assertEquals(name, FinanceAppCatalog.Kind.BANK, FinanceAppCatalog.classify("test.bank", name))
    }
    @Test fun recognizedWallets() {
        for (name in listOf("Ví MoMo", "ZaloPay", "ShopeePay", "Viettel Money", "VNPT Money", "VNPAY", "Google Wallet"))
            assertEquals(name, FinanceAppCatalog.Kind.WALLET, FinanceAppCatalog.classify("test.wallet", name))
    }
    @Test fun unrelatedAppsNotShown() {
        for (name in listOf("Facebook", "Chrome", "Zalo", "Shopee", "Grab", "Google Play", "Pay calculator", "Bank game", "TikTok", "Camera", "Cake"))
            assertNull(name, FinanceAppCatalog.classify("test.unrelated", name))
    }
    @Test fun packageIdentifiesSourceIndependentlyOfLauncherLabel() {
        val packages = mapOf("com.VCB" to "vcb_digibank", "com.vnpay.coopbank" to "co_opbank_mobile_banking",
            "com.vnpay.NHCSXH" to "vbsp_smartbanking", "com.vnpay.ivb" to "ivb_mobile_banking",
            "vn.banvietbank.mobilebanking" to "digimi", "com.tpb.mb.gprsandroid" to "tpbank_mobile",
            "com.mobifone.mmdt" to "mobifone_money", "com.beeasy.toppay" to "shopeepay",
            "com.vtc.paygate.main" to "vtc_pay", "com.ftel.foxpay" to "foxpay")
        for ((pkg, provider) in packages) {
            assertEquals(pkg, provider, FinanceAppCatalog.providerId("Nhãn rút gọn", pkg))
            assertNotNull(pkg, FinanceAppCatalog.classify(pkg, "Nhãn rút gọn"))
        }
        assertEquals("vcb", ProviderAdapterRegistry.select("Ứng dụng", "com.VCB").id)
        assertNull(FinanceAppCatalog.providerId("Ví chưa nhận diện", "example.new.wallet"))
    }
    @Test fun normalization() { assertEquals("vi momo", FinanceAppCatalog.normalize("VÍ MoMo")) }
}
