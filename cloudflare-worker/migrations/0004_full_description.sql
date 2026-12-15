ALTER TABLE transactions ADD COLUMN description_v251 TEXT
    CHECK(description_v251 IS NULL OR length(description_v251) BETWEEN 1 AND 512);
UPDATE transactions SET description_v251 = description WHERE description IS NOT NULL;
ALTER TABLE transactions DROP COLUMN description;
ALTER TABLE transactions RENAME COLUMN description_v251 TO description;
