import datetime as dt
import importlib.util
import unicodedata
import unittest
from pathlib import Path


spec = importlib.util.spec_from_file_location(
    "checkout", Path(__file__).resolve().parents[1] / "tests api" / "server.py"
)
checkout = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checkout)


class CheckoutHistoryTest(unittest.TestCase):
    def setUp(self):
        self.code = "DHABCDEFGHJK"
        self.start = dt.datetime(2026, 1, 1, tzinfo=dt.timezone.utc)
        self.order = dict(code=self.code, amount=50000, baseline=set(), start=self.start,
                          expires=self.start + dt.timedelta(minutes=10))
        self.row = dict(transactionNumber="a" * 64, amount=50000, type="IN",
                        transactionDate=self.start.isoformat(), provider="tpbank",
                        description="Thanh toán  Đợt 2! " + self.code)

    def test_full_memo_preserves_accents_case_spaces_and_punctuation(self):
        expected = self.row["description"]
        for different in (expected.replace("  ", " "), expected.lower(), expected.replace("Đ", "D"), expected.replace("!", "")):
            self.assertFalse(checkout.compare_transaction(self.row, 50000, different, "full")["memoMatches"])
        self.assertTrue(checkout.compare_transaction(self.row, 50000, unicodedata.normalize("NFD", expected), "full")["memoMatches"])

    def test_missing_memo_and_amount_checked_independently(self):
        check = checkout.compare_transaction(dict(self.row, description=None), 60000, self.code, "code")
        self.assertEqual(check, dict(amountMatches=False, memoMatches=None))
        self.assertEqual(checkout.match(self.order, [dict(self.row, amount=49999)]),
                         ("review", 1, dict(amountMatches=False, memoMatches=True)))
        self.assertEqual(checkout.match(self.order, [dict(self.row, description="đơn khác")]),
                         ("review", 1, dict(amountMatches=True, memoMatches=False)))

    def test_order_code_boundaries_and_ambiguity(self):
        self.assertEqual(checkout.match(self.order, [self.row])[0], "matched")
        for text in (self.code + "X", "X" + self.code, self.code + " DHZZZZZZZZZZ"):
            self.assertEqual(checkout.match(self.order, [dict(self.row, description=text)])[0], "review")
        vcb = dict(self.row, provider="vcb_digibank", description="VCB123" + self.code.lower())
        self.assertEqual(checkout.match(self.order, [vcb])[0], "matched")
        self.assertEqual(checkout.match(self.order, [self.row, dict(self.row, transactionNumber="b" * 64)]),
                         ("review", 2, None))

    def test_history_cannot_settle_new_order(self):
        old = dict(self.row, transactionDate=(self.start - dt.timedelta(seconds=1)).isoformat())
        outgoing = dict(self.row, type="OUT")
        self.assertEqual(checkout.match(self.order, [old, outgoing]), ("waiting", 0, None))
        self.order["baseline"].add(self.row["transactionNumber"])
        self.assertEqual(checkout.match(self.order, [self.row]), ("waiting", 0, None))


if __name__ == "__main__":
    unittest.main()
