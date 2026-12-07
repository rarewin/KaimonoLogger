"""Purchase log services and automatic consumable restocking."""

import sqlite3
from datetime import date, timedelta

from kaimono_server.db import Database, now_iso, today_str
from kaimono_server.errors import NotFoundError, ValidationError
from kaimono_server.models import PurchaseCreate, PurchaseResponse, PurchaseUpdate
from kaimono_server.services.items import get_item_conn
from kaimono_server.services.stores import resolve_store_id_conn

_PURCHASE_SELECT_BASE = """
SELECT
    p.id,
    p.item_id,
    p.item_name,
    p.purchased_at,
    p.price,
    p.quantity,
    p.store_id,
    s.name AS store_name,
    p.note,
    p.created_at
FROM purchase_logs p
LEFT JOIN stores s ON s.id = p.store_id
"""


def _row_to_purchase(row: sqlite3.Row) -> PurchaseResponse:
    return PurchaseResponse(
        id=row["id"],
        item_id=row["item_id"],
        item_name=row["item_name"],
        purchased_at=row["purchased_at"],
        price=row["price"],
        quantity=row["quantity"],
        store_id=row["store_id"],
        store_name=row["store_name"],
        note=row["note"],
        created_at=row["created_at"],
    )


def get_purchase_conn(conn: sqlite3.Connection, purchase_id: int) -> PurchaseResponse:
    """Fetch a purchase log within an active connection."""
    row = conn.execute(f"{_PURCHASE_SELECT_BASE} WHERE p.id = ?", (purchase_id,)).fetchone()
    if row is None:
        raise NotFoundError(f"Purchase log {purchase_id} not found.")
    return _row_to_purchase(row)


def record_purchase_conn(conn: sqlite3.Connection, data: PurchaseCreate) -> PurchaseResponse:
    """Record a purchase and optionally restock the linked item in the same transaction."""
    linked_item = get_item_conn(conn, data.item_id) if data.item_id is not None else None
    if data.item_name is not None and data.item_name.strip():
        item_name = data.item_name.strip()
    elif linked_item is not None:
        item_name = linked_item.name
    else:
        raise ValidationError("Either item_id or non-empty item_name must be provided.")

    purchased_at = data.purchased_at or today_str()
    store_id = resolve_store_id_conn(conn, data.store_id, data.store_name)
    quantity = data.quantity.strip() or "1"
    created_at = now_iso()

    cursor = conn.execute(
        """
        INSERT INTO purchase_logs (
            item_id, item_name, purchased_at, price, quantity, store_id, note, created_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """,
        (
            data.item_id,
            item_name,
            purchased_at,
            data.price,
            quantity,
            store_id,
            data.note.strip(),
            created_at,
        ),
    )

    if data.restock_item and linked_item is not None:
        next_runout = linked_item.estimated_runout_date
        if linked_item.typical_cycle_days is not None:
            next_runout = (
                date.fromisoformat(purchased_at) + timedelta(days=linked_item.typical_cycle_days)
            ).isoformat()
        remaining_note = data.remaining_note.strip() if data.remaining_note is not None else ""
        conn.execute(
            """
            UPDATE items
            SET status = 'in_stock', remaining_note = ?, estimated_runout_date = ?, updated_at = ?
            WHERE id = ?
            """,
            (remaining_note, next_runout, created_at, linked_item.id),
        )

    return get_purchase_conn(conn, int(cursor.lastrowid))


def record_purchase(db: Database, data: PurchaseCreate) -> PurchaseResponse:
    """Record a new purchase log."""
    with db.connect() as conn:
        return record_purchase_conn(conn, data)


def list_purchases(
    db: Database,
    *,
    item_id: int | None = None,
    store_id: int | None = None,
    store_name: str | None = None,
    date_from: str | None = None,
    date_to: str | None = None,
    limit: int = 50,
    offset: int = 0,
) -> list[PurchaseResponse]:
    """List purchase logs ordered by purchased_at DESC, id DESC."""
    if limit < 1 or limit > 200:
        raise ValidationError("limit must be between 1 and 200.")
    if offset < 0:
        raise ValidationError("offset must be >= 0.")

    clauses: list[str] = []
    params: list[object] = []

    if item_id is not None:
        clauses.append("p.item_id = ?")
        params.append(item_id)
    if store_id is not None:
        clauses.append("p.store_id = ?")
        params.append(store_id)
    if store_name is not None and store_name.strip():
        clauses.append("s.name = ?")
        params.append(store_name.strip())
    if date_from is not None:
        clauses.append("p.purchased_at >= ?")
        params.append(date_from)
    if date_to is not None:
        clauses.append("p.purchased_at <= ?")
        params.append(date_to)

    where_sql = f"WHERE {' AND '.join(clauses)}" if clauses else ""
    params.extend([limit, offset])

    with db.connect() as conn:
        rows = conn.execute(
            f"{_PURCHASE_SELECT_BASE} {where_sql} "
            "ORDER BY p.purchased_at DESC, p.id DESC LIMIT ? OFFSET ?",
            params,
        ).fetchall()
        return [_row_to_purchase(row) for row in rows]


def get_purchase(db: Database, purchase_id: int) -> PurchaseResponse:
    """Fetch a purchase log by ID."""
    with db.connect() as conn:
        return get_purchase_conn(conn, purchase_id)


def update_purchase(db: Database, purchase_id: int, data: PurchaseUpdate) -> PurchaseResponse:
    """Update fields on an existing purchase log."""
    fields = data.model_fields_set
    with db.connect() as conn:
        current = get_purchase_conn(conn, purchase_id)
        item_id = data.item_id if "item_id" in fields else current.item_id
        if item_id is not None:
            get_item_conn(conn, item_id)

        if "item_name" in fields and data.item_name is not None:
            item_name = data.item_name.strip()
            if not item_name:
                raise ValidationError("item_name must not be empty.")
        else:
            item_name = current.item_name

        purchased_at = (
            data.purchased_at
            if "purchased_at" in fields and data.purchased_at is not None
            else current.purchased_at
        )
        price = data.price if "price" in fields else current.price
        quantity = (
            (data.quantity.strip() or "1")
            if "quantity" in fields and data.quantity is not None
            else current.quantity
        )
        if "store_id" in fields or "store_name" in fields:
            store_id = resolve_store_id_conn(conn, data.store_id, data.store_name)
        else:
            store_id = current.store_id
        note = data.note.strip() if "note" in fields and data.note is not None else current.note

        conn.execute(
            """
            UPDATE purchase_logs
            SET item_id = ?, item_name = ?, purchased_at = ?, price = ?,
                quantity = ?, store_id = ?, note = ?
            WHERE id = ?
            """,
            (item_id, item_name, purchased_at, price, quantity, store_id, note, purchase_id),
        )
        return get_purchase_conn(conn, purchase_id)


def delete_purchase(db: Database, purchase_id: int) -> None:
    """Delete a purchase log."""
    with db.connect() as conn:
        get_purchase_conn(conn, purchase_id)
        conn.execute("DELETE FROM purchase_logs WHERE id = ?", (purchase_id,))
