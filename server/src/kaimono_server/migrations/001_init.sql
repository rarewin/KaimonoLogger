CREATE TABLE IF NOT EXISTS stores (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE,
    memo TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS items (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT '',
    is_consumable INTEGER NOT NULL DEFAULT 1 CHECK (is_consumable IN (0, 1)),
    status TEXT NOT NULL DEFAULT 'in_stock' CHECK (
        status IN ('in_stock', 'low', 'out_of_stock', 'archived')
    ),
    remaining_note TEXT NOT NULL DEFAULT '',
    estimated_runout_date TEXT,
    typical_cycle_days INTEGER CHECK (typical_cycle_days IS NULL OR typical_cycle_days > 0),
    default_store_id INTEGER REFERENCES stores(id) ON DELETE SET NULL,
    memo TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS shopping_list (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    item_id INTEGER REFERENCES items(id) ON DELETE SET NULL,
    name TEXT NOT NULL,
    quantity TEXT NOT NULL DEFAULT '1',
    target_store_id INTEGER REFERENCES stores(id) ON DELETE SET NULL,
    priority INTEGER NOT NULL DEFAULT 0 CHECK (priority IN (0, 1)),
    note TEXT NOT NULL DEFAULT '',
    is_checked INTEGER NOT NULL DEFAULT 0 CHECK (is_checked IN (0, 1)),
    created_at TEXT NOT NULL,
    checked_at TEXT
);

CREATE TABLE IF NOT EXISTS purchase_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    item_id INTEGER REFERENCES items(id) ON DELETE SET NULL,
    item_name TEXT NOT NULL,
    purchased_at TEXT NOT NULL,
    price INTEGER CHECK (price IS NULL OR price >= 0),
    quantity TEXT NOT NULL DEFAULT '1',
    store_id INTEGER REFERENCES stores(id) ON DELETE SET NULL,
    note TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_items_status ON items(status);
CREATE INDEX IF NOT EXISTS idx_items_runout_date ON items(estimated_runout_date);
CREATE INDEX IF NOT EXISTS idx_shopping_list_checked ON shopping_list(is_checked);
CREATE INDEX IF NOT EXISTS idx_purchase_logs_purchased_at ON purchase_logs(purchased_at DESC);
CREATE INDEX IF NOT EXISTS idx_purchase_logs_item_id ON purchase_logs(item_id);
