"""Shopping list services and purchase checkout conversion."""

import sqlite3

from kaimono_server.db import Database, now_iso, today_str
from kaimono_server.errors import NotFoundError, ValidationError
from kaimono_server.models import (
    PurchaseCreate,
    PurchaseResponse,
    ShoppingCheckoutRequest,
    ShoppingItemCompleteRequest,
    ShoppingItemCreate,
    ShoppingItemResponse,
    ShoppingItemUpdate,
)
from kaimono_server.services.items import get_item_conn
from kaimono_server.services.purchases import record_purchase_conn
from kaimono_server.services.stores import (
    build_store_filter_clause_conn,
    fetch_tags_map_conn,
    replace_tags_conn,
    resolve_store_id_conn,
)

_SHOPPING_SELECT_BASE = """
SELECT
    sl.id,
    sl.item_id,
    i.name AS item_name,
    sl.name,
    sl.quantity,
    sl.target_store_id,
    s.name AS target_store_name,
    sl.priority,
    sl.note,
    sl.is_checked,
    sl.created_at,
    sl.checked_at
FROM shopping_list sl
LEFT JOIN items i ON i.id = sl.item_id
LEFT JOIN stores s ON s.id = sl.target_store_id
"""


def _row_to_shopping_item(
    row: sqlite3.Row,
    store_tags: list[str] | None = None,
) -> ShoppingItemResponse:
    return ShoppingItemResponse(
        id=row["id"],
        item_id=row["item_id"],
        item_name=row["item_name"],
        name=row["name"],
        quantity=row["quantity"],
        target_store_id=row["target_store_id"],
        target_store_name=row["target_store_name"],
        store_tags=store_tags if store_tags is not None else [],
        priority=row["priority"],
        note=row["note"],
        is_checked=bool(row["is_checked"]),
        created_at=row["created_at"],
        checked_at=row["checked_at"],
    )


def get_shopping_item_conn(conn: sqlite3.Connection, shopping_id: int) -> ShoppingItemResponse:
    """Fetch a shopping list item within an active connection."""
    row = conn.execute(f"{_SHOPPING_SELECT_BASE} WHERE sl.id = ?", (shopping_id,)).fetchone()
    if row is None:
        raise NotFoundError(f"Shopping item {shopping_id} not found.")
    tags = fetch_tags_map_conn(conn, "shopping_store_tags", [shopping_id]).get(shopping_id, [])
    return _row_to_shopping_item(row, tags)


def list_shopping_items(
    db: Database,
    *,
    include_checked: bool = False,
    store_id: int | None = None,
    store_name: str | None = None,
    store_tag: str | None = None,
) -> list[ShoppingItemResponse]:
    """List shopping items ordered by unchecked first, priority DESC, created_at ASC."""
    clauses: list[str] = []
    params: list[object] = []
    if not include_checked:
        clauses.append("sl.is_checked = 0")

    with db.connect() as conn:
        store_clause, store_params = build_store_filter_clause_conn(
            conn,
            table_alias="sl",
            store_col="target_store_id",
            link_table="shopping_store_tags",
            store_id=store_id,
            store_name=store_name,
            store_tag=store_tag,
        )
        if store_clause is not None:
            clauses.append(store_clause)
            params.extend(store_params)
        where_sql = f"WHERE {' AND '.join(clauses)}" if clauses else ""
        rows = conn.execute(
            f"{_SHOPPING_SELECT_BASE} {where_sql} "
            "ORDER BY sl.is_checked ASC, sl.priority DESC, sl.created_at ASC, sl.id ASC",
            params,
        ).fetchall()
        tags_map = fetch_tags_map_conn(
            conn,
            "shopping_store_tags",
            [int(row["id"]) for row in rows],
        )
        return [_row_to_shopping_item(row, tags_map.get(int(row["id"]), [])) for row in rows]


def add_shopping_item(db: Database, data: ShoppingItemCreate) -> ShoppingItemResponse:
    """Add an entry to the shopping list, inheriting item defaults when omitted."""
    with db.connect() as conn:
        linked_item = get_item_conn(conn, data.item_id) if data.item_id is not None else None
        if data.name is not None and data.name.strip():
            name = data.name.strip()
        elif linked_item is not None:
            name = linked_item.name
        else:
            raise ValidationError("Either item_id or non-empty name must be provided.")

        target_store_id = resolve_store_id_conn(conn, data.target_store_id, data.target_store_name)
        if target_store_id is None and linked_item is not None:
            target_store_id = linked_item.default_store_id

        tags = (
            data.store_tags
            if data.store_tags is not None
            else (linked_item.store_tags if linked_item is not None else [])
        )

        quantity = data.quantity.strip() or "1"
        cursor = conn.execute(
            """
            INSERT INTO shopping_list (
                item_id, name, quantity, target_store_id, priority, note,
                is_checked, created_at, checked_at
            ) VALUES (?, ?, ?, ?, ?, ?, 0, ?, NULL)
            """,
            (
                data.item_id,
                name,
                quantity,
                target_store_id,
                data.priority,
                data.note.strip(),
                now_iso(),
            ),
        )
        new_id = int(cursor.lastrowid)
        replace_tags_conn(conn, "shopping_store_tags", new_id, tags)
        return get_shopping_item_conn(conn, new_id)


def update_shopping_item(
    db: Database,
    shopping_id: int,
    data: ShoppingItemUpdate,
) -> ShoppingItemResponse:
    """Update a shopping list entry."""
    fields = data.model_fields_set
    with db.connect() as conn:
        current = get_shopping_item_conn(conn, shopping_id)
        if "name" in fields and data.name is not None:
            name = data.name.strip()
            if not name:
                raise ValidationError("Shopping item name must not be empty.")
        else:
            name = current.name

        quantity = (
            (data.quantity.strip() or "1")
            if "quantity" in fields and data.quantity is not None
            else current.quantity
        )
        if "target_store_id" in fields or "target_store_name" in fields:
            target_store_id = resolve_store_id_conn(
                conn, data.target_store_id, data.target_store_name
            )
        else:
            target_store_id = current.target_store_id

        priority = (
            data.priority
            if "priority" in fields and data.priority is not None
            else current.priority
        )
        note = data.note.strip() if "note" in fields and data.note is not None else current.note

        if "is_checked" in fields and data.is_checked is not None:
            is_checked = data.is_checked
            if is_checked and not current.is_checked:
                checked_at = now_iso()
            elif not is_checked:
                checked_at = None
            else:
                checked_at = current.checked_at
        else:
            is_checked = current.is_checked
            checked_at = current.checked_at

        conn.execute(
            """
            UPDATE shopping_list
            SET name = ?, quantity = ?, target_store_id = ?, priority = ?,
                note = ?, is_checked = ?, checked_at = ?
            WHERE id = ?
            """,
            (
                name,
                quantity,
                target_store_id,
                priority,
                note,
                1 if is_checked else 0,
                checked_at,
                shopping_id,
            ),
        )
        if "store_tags" in fields and data.store_tags is not None:
            replace_tags_conn(conn, "shopping_store_tags", shopping_id, data.store_tags)
        return get_shopping_item_conn(conn, shopping_id)


def complete_shopping_item(
    db: Database,
    shopping_id: int,
    data: ShoppingItemCompleteRequest,
) -> tuple[ShoppingItemResponse | None, PurchaseResponse | None]:
    """Check off a shopping item and optionally record a purchase log."""
    with db.connect() as conn:
        current = get_shopping_item_conn(conn, shopping_id)
        checked_at = current.checked_at or now_iso()
        conn.execute(
            "UPDATE shopping_list SET is_checked = 1, checked_at = ? WHERE id = ?",
            (checked_at, shopping_id),
        )

        purchase: PurchaseResponse | None = None
        if data.record_purchase:
            store_id = data.store_id
            store_name = data.store_name
            if store_id is None and (store_name is None or not store_name.strip()):
                store_id = current.target_store_id

            purchase = record_purchase_conn(
                conn,
                PurchaseCreate(
                    item_id=current.item_id,
                    item_name=current.name,
                    purchased_at=data.purchased_at or today_str(),
                    price=data.price,
                    quantity=(data.quantity.strip() if data.quantity else None) or current.quantity,
                    store_id=store_id,
                    store_name=store_name,
                    note=data.note if data.note is not None else current.note,
                    restock_item=data.restock_item,
                ),
            )

        if data.remove_from_list:
            conn.execute("DELETE FROM shopping_list WHERE id = ?", (shopping_id,))
            return None, purchase

        return get_shopping_item_conn(conn, shopping_id), purchase


def checkout_checked_items(db: Database, data: ShoppingCheckoutRequest) -> list[PurchaseResponse]:
    """Convert selected shopping list entries into purchase logs and remove them from the list."""
    purchased_at = data.purchased_at or today_str()
    purchases: list[PurchaseResponse] = []
    with db.connect() as conn:
        default_store_id = resolve_store_id_conn(
            conn, data.default_store_id, data.default_store_name
        )
        for entry in data.items:
            current = get_shopping_item_conn(conn, entry.shopping_id)
            store_id = entry.store_id
            store_name = entry.store_name
            if store_id is None and store_name is None:
                store_id = (
                    current.target_store_id
                    if current.target_store_id is not None
                    else default_store_id
                )
            elif store_id is None and not store_name.strip():
                # Explicit empty string clears target_store_id
                # (unlike omitted None or complete_shopping_item)
                store_id = default_store_id
                store_name = None

            purchase = record_purchase_conn(
                conn,
                PurchaseCreate(
                    item_id=current.item_id,
                    item_name=current.name,
                    purchased_at=purchased_at,
                    price=entry.price,
                    quantity=(entry.quantity.strip() if entry.quantity else None)
                    or current.quantity,
                    store_id=store_id,
                    store_name=store_name,
                    note=entry.note if entry.note is not None else current.note,
                    restock_item=entry.restock_item,
                ),
            )
            purchases.append(purchase)
            conn.execute("DELETE FROM shopping_list WHERE id = ?", (entry.shopping_id,))
    return purchases


def clear_checked_items(db: Database) -> int:
    """Remove all checked items from the shopping list and return deleted count."""
    with db.connect() as conn:
        cursor = conn.execute("DELETE FROM shopping_list WHERE is_checked = 1")
        return cursor.rowcount


def delete_shopping_item(db: Database, shopping_id: int) -> None:
    """Delete a shopping list entry."""
    with db.connect() as conn:
        get_shopping_item_conn(conn, shopping_id)
        conn.execute("DELETE FROM shopping_list WHERE id = ?", (shopping_id,))
