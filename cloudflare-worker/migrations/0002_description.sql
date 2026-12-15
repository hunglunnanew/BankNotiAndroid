ALTER TABLE transactions ADD COLUMN description TEXT CHECK(description IS NULL OR length(description) BETWEEN 1 AND 120);
