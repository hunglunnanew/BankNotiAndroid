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
    @Test fun normalization() { assertEquals("vi momo", FinanceAppCatalog.normalize("VÍ MoMo")) }
}
