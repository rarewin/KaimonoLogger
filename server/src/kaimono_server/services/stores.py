"""Store master CRUD and resolution helpers."""

import sqlite3

from kaimono_server.db import Database, now_iso
from kaimono_server.errors import ConflictError, NotFoundError, ValidationError
from kaimono_server.models import StoreCreate, StoreResponse, StoreUpdate


def _row_to_store(row: sqlite3.Row) -> StoreResponse:
    return StoreResponse(
        id=row["id"],
        name=row["name"],
        memo=row["memo"],
        created_at=row["created_at"],
    )


def _normalize_store_name(name: str) -> str:
    cleaned = name.strip()
    if not cleaned:
        raise ValidationError("Store name must not be empty.")
    return cleaned


def get_store_conn(conn: sqlite3.Connection, store_id: int) -> StoreResponse:
    """Fetch a store within an active connection."""
    row = conn.execute(
        "SELECT id, name, memo, created_at FROM stores WHERE id = ?",
        (store_id,),
    ).fetchone()
    if row is None:
        raise NotFoundError(f"Store {store_id} not found.")
    return _row_to_store(row)


def get_or_create_store_conn(
    conn: sqlite3.Connection,
    name: str,
    memo: str = "",
) -> StoreResponse:
    """Find a store by normalized name or create it in the active transaction."""
    cleaned = _normalize_store_name(name)
    row = conn.execute(
        "SELECT id, name, memo, created_at FROM stores WHERE name = ?",
        (cleaned,),
    ).fetchone()
    if row is not None:
        return _row_to_store(row)

    created_at = now_iso()
    cursor = conn.execute(
        "INSERT INTO stores (name, memo, created_at) VALUES (?, ?, ?)",
        (cleaned, memo.strip(), created_at),
    )
    return get_store_conn(conn, int(cursor.lastrowid))


def resolve_store_id_conn(
    conn: sqlite3.Connection,
    store_id: int | None,
    store_name: str | None,
) -> int | None:
    """Resolve store_id or find/create by store_name within a connection."""
    if store_id is not None:
        get_store_conn(conn, store_id)
        return store_id
    if store_name is not None and store_name.strip():
        return get_or_create_store_conn(conn, store_name).id
    return None


def list_stores(db: Database) -> list[StoreResponse]:
    """Return all stores ordered by name."""
    with db.connect() as conn:
        rows = conn.execute(
            "SELECT id, name, memo, created_at FROM stores ORDER BY name ASC"
        ).fetchall()
        return [_row_to_store(row) for row in rows]


def get_store(db: Database, store_id: int) -> StoreResponse:
    """Return a single store by ID."""
    with db.connect() as conn:
        return get_store_conn(conn, store_id)


def get_or_create_store(db: Database, name: str, memo: str = "") -> StoreResponse:
    """Find a store by name or create it."""
    with db.connect() as conn:
        return get_or_create_store_conn(conn, name, memo)


def create_store(db: Database, data: StoreCreate) -> StoreResponse:
    """Create a new store; raise ConflictError if name already exists."""
    cleaned = _normalize_store_name(data.name)
    with db.connect() as conn:
        try:
            cursor = conn.execute(
                "INSERT INTO stores (name, memo, created_at) VALUES (?, ?, ?)",
                (cleaned, data.memo.strip(), now_iso()),
            )
        except sqlite3.IntegrityError as exc:
            raise ConflictError(f"Store '{cleaned}' already exists.") from exc
        return get_store_conn(conn, int(cursor.lastrowid))


def update_store(db: Database, store_id: int, data: StoreUpdate) -> StoreResponse:
    """Update store fields."""
    with db.connect() as conn:
        current = get_store_conn(conn, store_id)
        new_name = _normalize_store_name(data.name) if data.name is not None else current.name
        new_memo = data.memo.strip() if data.memo is not None else current.memo
        try:
            conn.execute(
                "UPDATE stores SET name = ?, memo = ? WHERE id = ?",
                (new_name, new_memo, store_id),
            )
        except sqlite3.IntegrityError as exc:
            raise ConflictError(f"Store '{new_name}' already exists.") from exc
        return get_store_conn(conn, store_id)


def delete_store(db: Database, store_id: int) -> None:
    """Delete a store."""
    with db.connect() as conn:
        get_store_conn(conn, store_id)
        conn.execute("DELETE FROM stores WHERE id = ?", (store_id,))
