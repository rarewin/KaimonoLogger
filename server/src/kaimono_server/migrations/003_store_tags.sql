CREATE TABLE IF NOT EXISTS store_tags (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE,
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS store_store_tags (
    store_id INTEGER NOT NULL REFERENCES stores(id) ON DELETE CASCADE,
    tag_id INTEGER NOT NULL REFERENCES store_tags(id) ON DELETE CASCADE,
    PRIMARY KEY (store_id, tag_id)
);

CREATE TABLE IF NOT EXISTS item_store_tags (
    item_id INTEGER NOT NULL REFERENCES items(id) ON DELETE CASCADE,
    tag_id INTEGER NOT NULL REFERENCES store_tags(id) ON DELETE CASCADE,
    PRIMARY KEY (item_id, tag_id)
);

CREATE TABLE IF NOT EXISTS shopping_store_tags (
    shopping_id INTEGER NOT NULL REFERENCES shopping_list(id) ON DELETE CASCADE,
    tag_id INTEGER NOT NULL REFERENCES store_tags(id) ON DELETE CASCADE,
    PRIMARY KEY (shopping_id, tag_id)
);

CREATE INDEX IF NOT EXISTS idx_store_store_tags_tag_id ON store_store_tags(tag_id);
CREATE INDEX IF NOT EXISTS idx_item_store_tags_tag_id ON item_store_tags(tag_id);
CREATE INDEX IF NOT EXISTS idx_shopping_store_tags_tag_id ON shopping_store_tags(tag_id);

INSERT OR IGNORE INTO store_tags (name, created_at) VALUES
    ('スーパー', '2026-01-01T00:00:00+09:00'),
    ('ドラッグストア', '2026-01-01T00:00:00+09:00'),
    ('ホームセンター', '2026-01-01T00:00:00+09:00'),
    ('100均', '2026-01-01T00:00:00+09:00'),
    ('コンビニ', '2026-01-01T00:00:00+09:00'),
    ('ネット通販', '2026-01-01T00:00:00+09:00');
