CREATE TABLE IF NOT EXISTS transactions (id TEXT PRIMARY KEY, amount INTEGER NOT NULL CHECK(amount>0), direction TEXT NOT NULL CHECK(direction IN ('IN','OUT')), observed_at TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE INDEX IF NOT EXISTS idx_observed ON transactions(observed_at DESC);
