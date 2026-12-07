CREATE TABLE IF NOT EXISTS consumption_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    item_id INTEGER NOT NULL REFERENCES items(id) ON DELETE CASCADE,
    started_at TEXT,
    finished_at TEXT,
    note TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    CHECK (started_at IS NOT NULL OR finished_at IS NOT NULL),
    CHECK (started_at IS NULL OR finished_at IS NULL OR finished_at >= started_at)
);

CREATE INDEX IF NOT EXISTS idx_consumption_logs_item_id ON consumption_logs(item_id);
CREATE INDEX IF NOT EXISTS idx_consumption_logs_started_at ON consumption_logs(started_at DESC);
