"""Tests for SQLite initialization, migrations, WAL mode, and read-only SQL queries."""

from pathlib import Path

import pytest

from kaimono_server.db import Database
from kaimono_server.errors import ValidationError
from kaimono_server.models import ItemCreate, PurchaseCreate
from kaimono_server.services import items as item_service
from kaimono_server.services import purchases as purchase_service
from kaimono_server.services import readonly_query


def test_initialize_migrations_idempotent_and_wal(tmp_path: Path) -> None:
    db_path = tmp_path / "nested" / "test.db"
    db = Database(db_path)

    db.initialize()
    db.initialize()  # Idempotent second run

    with db.connect() as conn:
        journal_mode = conn.execute("PRAGMA journal_mode;").fetchone()[0]
        user_version = conn.execute("PRAGMA user_version;").fetchone()[0]
        tables = {
            row["name"]
            for row in conn.execute(
                "SELECT name FROM sqlite_master WHERE type = 'table'"
            ).fetchall()
        }
        seed_tags = {
            row["name"]
            for row in conn.execute("SELECT name FROM store_tags").fetchall()
        }

    assert journal_mode.lower() == "wal"
    assert user_version == 3
    assert {
        "stores",
        "items",
        "shopping_list",
        "purchase_logs",
        "consumption_logs",
        "store_tags",
        "store_store_tags",
        "item_store_tags",
        "shopping_store_tags",
    }.issubset(tables)
    expected_tags = {
        "スーパー",
        "ドラッグストア",
        "ホームセンター",
        "100均",
        "コンビニ",
        "ネット通販",
    }
    assert expected_tags.issubset(seed_tags)


def test_readonly_sql_allows_select_and_with_and_caps_rows(tmp_path: Path) -> None:
    db = Database(tmp_path / "test.db")
    db.initialize()

    item = item_service.create_item(db, ItemCreate(name="トイレットペーパー", category="日用品"))
    for idx in range(5):
        purchase_service.record_purchase(
            db,
            PurchaseCreate(
                item_id=item.id,
                purchased_at=f"2026-12-0{idx + 1}",
                price=400 + idx * 10,
                store_name="ドラッグストア",
            ),
        )

    res = readonly_query.execute_readonly_sql(
        db,
        "/* comment */ SELECT item_name, price FROM purchase_logs ORDER BY id ASC;",
        max_rows=3,
    )
    assert res.columns == ["item_name", "price"]
    assert res.row_count == 3
    assert res.truncated is True
    assert res.rows[0]["price"] == 400

    cte_res = readonly_query.execute_readonly_sql(
        db,
        "WITH totals AS (SELECT SUM(price) AS total_price FROM purchase_logs) "
        "SELECT total_price FROM totals",
    )
    assert cte_res.truncated is False
    assert cte_res.rows == [{"total_price": 2100}]

    schema = readonly_query.get_db_schema(db)
    assert "CREATE TABLE stores" in schema
    assert "CREATE TABLE purchase_logs" in schema


@pytest.mark.parametrize(
    "bad_sql",
    [
        "",
        "   -- just a comment",
        "INSERT INTO stores (name, created_at) VALUES ('x', '2026-01-01')",
        "UPDATE stores SET name = 'y'",
        "DELETE FROM purchase_logs",
        "DROP TABLE items",
        "PRAGMA journal_mode = DELETE",
        "SELECT 1; DELETE FROM stores",
    ],
)
def test_readonly_sql_rejects_mutations_and_multiple_statements(
    tmp_path: Path,
    bad_sql: str,
) -> None:
    db = Database(tmp_path / "test.db")
    db.initialize()

    with pytest.raises(ValidationError):
        readonly_query.execute_readonly_sql(db, bad_sql)
