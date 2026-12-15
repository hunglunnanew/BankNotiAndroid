ALTER TABLE transactions ADD COLUMN provider TEXT CHECK(provider IS NULL OR length(provider) BETWEEN 1 AND 80);
