"""Consumable / item master services."""

import sqlite3
from datetime import date, timedelta

from kaimono_server.db import Database, now_iso, today_str
from kaimono_server.errors import NotFoundError, ValidationError
from kaimono_server.models import (
    ItemCreate,
    ItemResponse,
    ItemStatus,
    ItemStockUpdate,
    ItemUpdate,
)
from kaimono_server.services.stores import (
    build_store_filter_clause_conn,
    fetch_tags_map_conn,
    replace_tags_conn,
    resolve_store_id_conn,
)

_ITEM_SELECT_BASE = """
SELECT
    i.id,
    i.name,
    i.category,
    i.is_consumable,
    i.status,
    i.remaining_note,
    i.estimated_runout_date,
    i.typical_cycle_days,
    i.default_store_id,
    ds.name AS default_store_name,
    i.memo,
    i.created_at,
    i.updated_at,
    lp.purchased_at AS last_purchased_at,
    lp.price AS last_price,
    ls.name AS last_store_name,
    (
        SELECT c.started_at
        FROM consumption_logs c
        WHERE c.item_id = i.id AND c.started_at IS NOT NULL AND c.finished_at IS NULL
        ORDER BY c.started_at DESC, c.id DESC
        LIMIT 1
    ) AS current_started_at,
    (
        SELECT c.finished_at
        FROM consumption_logs c
        WHERE c.item_id = i.id AND c.finished_at IS NOT NULL
        ORDER BY c.finished_at DESC, c.id DESC
        LIMIT 1
    ) AS last_finished_at,
    (
        SELECT CAST(ROUND(AVG(julianday(c.finished_at) - julianday(c.started_at))) AS INTEGER)
        FROM consumption_logs c
        WHERE c.item_id = i.id AND c.started_at IS NOT NULL AND c.finished_at IS NOT NULL
    ) AS average_cycle_days
FROM items i
LEFT JOIN stores ds ON ds.id = i.default_store_id
LEFT JOIN purchase_logs lp ON lp.id = (
    SELECT p2.id
    FROM purchase_logs p2
    WHERE p2.item_id = i.id
    ORDER BY p2.purchased_at DESC, p2.id DESC
    LIMIT 1
)
LEFT JOIN stores ls ON ls.id = lp.store_id
"""


def _row_to_item(row: sqlite3.Row, store_tags: list[str] | None = None) -> ItemResponse:
    return ItemResponse(
        id=row["id"],
        name=row["name"],
        category=row["category"],
        is_consumable=bool(row["is_consumable"]),
        status=row["status"],
        remaining_note=row["remaining_note"],
        estimated_runout_date=row["estimated_runout_date"],
        typical_cycle_days=row["typical_cycle_days"],
        default_store_id=row["default_store_id"],
        default_store_name=row["default_store_name"],
        store_tags=store_tags if store_tags is not None else [],
        memo=row["memo"],
        created_at=row["created_at"],
        updated_at=row["updated_at"],
        last_purchased_at=row["last_purchased_at"],
        last_price=row["last_price"],
        last_store_name=row["last_store_name"],
        current_started_at=row["current_started_at"],
        last_finished_at=row["last_finished_at"],
        average_cycle_days=row["average_cycle_days"],
    )


def _normalize_item_name(name: str) -> str:
    cleaned = name.strip()
    if not cleaned:
        raise ValidationError("Item name must not be empty.")
    return cleaned


def get_item_conn(conn: sqlite3.Connection, item_id: int) -> ItemResponse:
    """Fetch an item by ID within an active connection."""
    row = conn.execute(f"{_ITEM_SELECT_BASE} WHERE i.id = ?", (item_id,)).fetchone()
    if row is None:
        raise NotFoundError(f"Item {item_id} not found.")
    tags = fetch_tags_map_conn(conn, "item_store_tags", [item_id]).get(item_id, [])
    return _row_to_item(row, tags)


def list_items(
    db: Database,
    *,
    status: ItemStatus | None = None,
    category: str | None = None,
    is_consumable: bool | None = None,
    expiring_within_days: int | None = None,
    search: str | None = None,
    store_id: int | None = None,
    store_name: str | None = None,
    store_tag: str | None = None,
) -> list[ItemResponse]:
    """List items with optional filters, sorted by urgency and runout date."""
    clauses: list[str] = []
    params: list[object] = []

    if status is not None:
        clauses.append("i.status = ?")
        params.append(status)
    if category is not None and category.strip():
        clauses.append("i.category = ?")
        params.append(category.strip())
    if is_consumable is not None:
        clauses.append("i.is_consumable = ?")
        params.append(1 if is_consumable else 0)
    if expiring_within_days is not None:
        if expiring_within_days < 0:
            raise ValidationError("expiring_within_days must be >= 0.")
        cutoff = (
            date.fromisoformat(today_str()) + timedelta(days=expiring_within_days)
        ).isoformat()
        clauses.append("i.estimated_runout_date IS NOT NULL AND i.estimated_runout_date <= ?")
        params.append(cutoff)
    if search is not None and search.strip():
        pattern = f"%{search.strip()}%"
        clauses.append("(i.name LIKE ? OR i.category LIKE ? OR i.memo LIKE ?)")
        params.extend([pattern, pattern, pattern])

    order_sql = """
    ORDER BY
        CASE i.status
            WHEN 'out_of_stock' THEN 0
            WHEN 'low' THEN 1
            WHEN 'in_stock' THEN 2
            ELSE 3
        END ASC,
        CASE WHEN i.estimated_runout_date IS NULL THEN 1 ELSE 0 END ASC,
        i.estimated_runout_date ASC,
        i.name ASC
    """

    with db.connect() as conn:
        store_clause, store_params = build_store_filter_clause_conn(
            conn,
            table_alias="i",
            store_col="default_store_id",
            link_table="item_store_tags",
            store_id=store_id,
            store_name=store_name,
            store_tag=store_tag,
        )
        if store_clause is not None:
            clauses.append(store_clause)
            params.extend(store_params)
        where_sql = f"WHERE {' AND '.join(clauses)}" if clauses else ""
        rows = conn.execute(f"{_ITEM_SELECT_BASE} {where_sql} {order_sql}", params).fetchall()
        tags_map = fetch_tags_map_conn(
            conn,
            "item_store_tags",
            [int(row["id"]) for row in rows],
        )
        return [_row_to_item(row, tags_map.get(int(row["id"]), [])) for row in rows]


def get_item(db: Database, item_id: int) -> ItemResponse:
    """Fetch an item by ID."""
    with db.connect() as conn:
        return get_item_conn(conn, item_id)


def create_item(db: Database, data: ItemCreate) -> ItemResponse:
    """Create a new item/consumable."""
    name = _normalize_item_name(data.name)
    now = now_iso()
    with db.connect() as conn:
        store_id = resolve_store_id_conn(conn, data.default_store_id, data.default_store_name)
        cursor = conn.execute(
            """
            INSERT INTO items (
                name, category, is_consumable, status, remaining_note,
                estimated_runout_date, typical_cycle_days, default_store_id,
                memo, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                name,
                data.category.strip(),
                1 if data.is_consumable else 0,
                data.status,
                data.remaining_note.strip(),
                data.estimated_runout_date,
                data.typical_cycle_days,
                store_id,
                data.memo.strip(),
                now,
                now,
            ),
        )
        new_id = int(cursor.lastrowid)
        replace_tags_conn(conn, "item_store_tags", new_id, data.store_tags)
        return get_item_conn(conn, new_id)


def update_item(db: Database, item_id: int, data: ItemUpdate) -> ItemResponse:
    """Update an item using explicitly provided fields."""
    fields = data.model_fields_set
    with db.connect() as conn:
        current = get_item_conn(conn, item_id)
        name = (
            _normalize_item_name(data.name)
            if "name" in fields and data.name is not None
            else current.name
        )
        category = (
            data.category.strip()
            if "category" in fields and data.category is not None
            else current.category
        )
        is_consumable = (
            data.is_consumable
            if "is_consumable" in fields and data.is_consumable is not None
            else current.is_consumable
        )
        status = data.status if "status" in fields and data.status is not None else current.status
        remaining_note = (
            data.remaining_note.strip()
            if "remaining_note" in fields and data.remaining_note is not None
            else current.remaining_note
        )
        estimated_runout_date = (
            data.estimated_runout_date
            if "estimated_runout_date" in fields
            else current.estimated_runout_date
        )
        typical_cycle_days = (
            data.typical_cycle_days
            if "typical_cycle_days" in fields
            else current.typical_cycle_days
        )
        if "default_store_id" in fields or "default_store_name" in fields:
            default_store_id = resolve_store_id_conn(
                conn, data.default_store_id, data.default_store_name
            )
        else:
            default_store_id = current.default_store_id
        memo = data.memo.strip() if "memo" in fields and data.memo is not None else current.memo

        conn.execute(
            """
            UPDATE items
            SET name = ?, category = ?, is_consumable = ?, status = ?,
                remaining_note = ?, estimated_runout_date = ?, typical_cycle_days = ?,
                default_store_id = ?, memo = ?, updated_at = ?
            WHERE id = ?
            """,
            (
                name,
                category,
                1 if is_consumable else 0,
                status,
                remaining_note,
                estimated_runout_date,
                typical_cycle_days,
                default_store_id,
                memo,
                now_iso(),
                item_id,
            ),
        )
        if "store_tags" in fields and data.store_tags is not None:
            replace_tags_conn(conn, "item_store_tags", item_id, data.store_tags)
        return get_item_conn(conn, item_id)


def update_item_stock(db: Database, item_id: int, data: ItemStockUpdate) -> ItemResponse:
    """Update stock status, remaining note, and/or estimated runout date."""
    fields = data.model_fields_set
    with db.connect() as conn:
        current = get_item_conn(conn, item_id)
        status = data.status if "status" in fields and data.status is not None else current.status
        remaining_note = (
            data.remaining_note.strip()
            if "remaining_note" in fields and data.remaining_note is not None
            else current.remaining_note
        )
        estimated_runout_date = (
            data.estimated_runout_date
            if "estimated_runout_date" in fields
            else current.estimated_runout_date
        )
        conn.execute(
            """
            UPDATE items
            SET status = ?, remaining_note = ?, estimated_runout_date = ?, updated_at = ?
            WHERE id = ?
            """,
            (status, remaining_note, estimated_runout_date, now_iso(), item_id),
        )
        return get_item_conn(conn, item_id)


def delete_item(db: Database, item_id: int) -> None:
    """Delete an item."""
    with db.connect() as conn:
        get_item_conn(conn, item_id)
        conn.execute("DELETE FROM items WHERE id = ?", (item_id,))


def upsert_item_by_name(
    db: Database,
    *,
    name: str,
    item_id: int | None = None,
    category: str = "",
    status: ItemStatus = "in_stock",
    remaining_note: str = "",
    estimated_runout_date: str | None = None,
    typical_cycle_days: int | None = None,
    default_store_name: str | None = None,
    store_tags: list[str] | None = None,
    memo: str = "",
    is_consumable: bool = True,
) -> ItemResponse:
    """Update an existing item by ID or exact name, or create a new one."""
    cleaned_name = _normalize_item_name(name)
    target_id = item_id
    if target_id is None:
        with db.connect() as conn:
            row = conn.execute(
                "SELECT id FROM items WHERE name = ? ORDER BY id ASC LIMIT 1",
                (cleaned_name,),
            ).fetchone()
            if row is not None:
                target_id = int(row["id"])

    if target_id is not None:
        return update_item(
            db,
            target_id,
            ItemUpdate(
                name=cleaned_name,
                category=category,
                is_consumable=is_consumable,
                status=status,
                remaining_note=remaining_note,
                estimated_runout_date=estimated_runout_date,
                typical_cycle_days=typical_cycle_days,
                default_store_name=default_store_name,
                store_tags=store_tags,
                memo=memo,
            ),
        )

    return create_item(
        db,
        ItemCreate(
            name=cleaned_name,
            category=category,
            is_consumable=is_consumable,
            status=status,
            remaining_note=remaining_note,
            estimated_runout_date=estimated_runout_date,
            typical_cycle_days=typical_cycle_days,
            default_store_name=default_store_name,
            store_tags=store_tags or [],
            memo=memo,
        ),
    )
