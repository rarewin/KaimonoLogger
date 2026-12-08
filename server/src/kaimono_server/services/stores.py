"""Store master, store type tags, and shared store-tag filtering helpers."""

import sqlite3

from kaimono_server.db import Database, now_iso
from kaimono_server.errors import ConflictError, NotFoundError, ValidationError
from kaimono_server.models import (
    StoreCreate,
    StoreResponse,
    StoreTagCreate,
    StoreTagResponse,
    StoreUpdate,
)

_LINK_OWNER_COLS = {
    "store_store_tags": "store_id",
    "item_store_tags": "item_id",
    "shopping_store_tags": "shopping_id",
}


def _normalize_name(name: str, label: str) -> str:
    cleaned = name.strip()
    if not cleaned:
        raise ValidationError(f"{label} must not be empty.")
    return cleaned


def _normalize_tag_list(tag_names: list[str]) -> list[str]:
    seen: set[str] = set()
    result: list[str] = []
    for raw in tag_names:
        cleaned = raw.strip()
        if cleaned and cleaned not in seen:
            seen.add(cleaned)
            result.append(cleaned)
    return result


def _row_to_store_tag(row: sqlite3.Row) -> StoreTagResponse:
    return StoreTagResponse(
        id=row["id"],
        name=row["name"],
        created_at=row["created_at"],
    )


def _row_to_store(row: sqlite3.Row, store_tags: list[str]) -> StoreResponse:
    return StoreResponse(
        id=row["id"],
        name=row["name"],
        memo=row["memo"],
        store_tags=store_tags,
        created_at=row["created_at"],
    )


def get_or_create_store_tag_id_conn(conn: sqlite3.Connection, name: str) -> int:
    """Resolve a store tag ID by name, creating it if absent."""
    cleaned = _normalize_name(name, "Store tag name")
    row = conn.execute("SELECT id FROM store_tags WHERE name = ?", (cleaned,)).fetchone()
    if row is not None:
        return int(row["id"])
    cursor = conn.execute(
        "INSERT INTO store_tags (name, created_at) VALUES (?, ?)",
        (cleaned, now_iso()),
    )
    return int(cursor.lastrowid)


def replace_tags_conn(
    conn: sqlite3.Connection,
    link_table: str,
    owner_id: int,
    tag_names: list[str],
) -> None:
    """Replace all store tags linked to a given store, item, or shopping entry."""
    owner_col = _LINK_OWNER_COLS[link_table]
    conn.execute(f"DELETE FROM {link_table} WHERE {owner_col} = ?", (owner_id,))
    for tag_name in _normalize_tag_list(tag_names):
        tag_id = get_or_create_store_tag_id_conn(conn, tag_name)
        conn.execute(
            f"INSERT OR IGNORE INTO {link_table} ({owner_col}, tag_id) VALUES (?, ?)",
            (owner_id, tag_id),
        )


def fetch_tags_map_conn(
    conn: sqlite3.Connection,
    link_table: str,
    owner_ids: list[int],
) -> dict[int, list[str]]:
    """Batch-load store tag names keyed by owner ID to avoid N+1 queries."""
    if not owner_ids:
        return {}
    owner_col = _LINK_OWNER_COLS[link_table]
    placeholders = ",".join("?" for _ in owner_ids)
    rows = conn.execute(
        f"""
        SELECT l.{owner_col} AS owner_id, t.name AS tag_name
        FROM {link_table} l
        JOIN store_tags t ON t.id = l.tag_id
        WHERE l.{owner_col} IN ({placeholders})
        ORDER BY t.id ASC
        """,
        owner_ids,
    ).fetchall()
    result: dict[int, list[str]] = {oid: [] for oid in owner_ids}
    for row in rows:
        result[int(row["owner_id"])].append(str(row["tag_name"]))
    return result


def build_store_filter_clause_conn(
    conn: sqlite3.Connection,
    *,
    table_alias: str,
    store_col: str,
    link_table: str,
    store_id: int | None,
    store_name: str | None,
    store_tag: str | None,
) -> tuple[str | None, list[object]]:
    """Build SQL WHERE clause matching a specific store (plus matching generic tags) or a tag."""
    owner_col = _LINK_OWNER_COLS[link_table]
    clauses: list[str] = []
    params: list[object] = []

    resolved_store_id = store_id
    if resolved_store_id is None and store_name is not None and store_name.strip():
        row = conn.execute(
            "SELECT id FROM stores WHERE name = ?",
            (store_name.strip(),),
        ).fetchone()
        if row is None:
            return "1 = 0", []
        resolved_store_id = int(row["id"])

    if resolved_store_id is not None:
        # Match items explicitly targeting this store, or generic items (store NULL)
        # that share at least one store_tag with this store.
        clauses.append(
            f"""(
                {table_alias}.{store_col} = ?
                OR (
                    {table_alias}.{store_col} IS NULL
                    AND EXISTS (
                        SELECT 1
                        FROM {link_table} lt
                        JOIN store_store_tags sst ON sst.tag_id = lt.tag_id
                        WHERE lt.{owner_col} = {table_alias}.id
                          AND sst.store_id = ?
                    )
                )
            )"""
        )
        params.extend([resolved_store_id, resolved_store_id])

    if store_tag is not None and store_tag.strip():
        tag_name = store_tag.strip()
        clauses.append(
            f"""(
                EXISTS (
                    SELECT 1
                    FROM {link_table} lt
                    JOIN store_tags t ON t.id = lt.tag_id
                    WHERE lt.{owner_col} = {table_alias}.id
                      AND t.name = ?
                )
                OR EXISTS (
                    SELECT 1
                    FROM store_store_tags sst
                    JOIN store_tags t ON t.id = sst.tag_id
                    WHERE sst.store_id = {table_alias}.{store_col}
                      AND t.name = ?
                )
            )"""
        )
        params.extend([tag_name, tag_name])

    if not clauses:
        return None, []
    return " AND ".join(clauses), params


def list_store_tags(db: Database) -> list[StoreTagResponse]:
    """Return all registered store tags."""
    with db.connect() as conn:
        rows = conn.execute(
            "SELECT id, name, created_at FROM store_tags ORDER BY id ASC"
        ).fetchall()
        return [_row_to_store_tag(row) for row in rows]


def create_store_tag(db: Database, data: StoreTagCreate) -> StoreTagResponse:
    """Create a new store tag; raise ConflictError if it already exists."""
    cleaned = _normalize_name(data.name, "Store tag name")
    with db.connect() as conn:
        try:
            cursor = conn.execute(
                "INSERT INTO store_tags (name, created_at) VALUES (?, ?)",
                (cleaned, now_iso()),
            )
        except sqlite3.IntegrityError as exc:
            raise ConflictError(f"Store tag '{cleaned}' already exists.") from exc
        row = conn.execute(
            "SELECT id, name, created_at FROM store_tags WHERE id = ?",
            (int(cursor.lastrowid),),
        ).fetchone()
        return _row_to_store_tag(row)


def delete_store_tag(db: Database, tag_id: int) -> None:
    """Delete a store tag."""
    with db.connect() as conn:
        row = conn.execute("SELECT id FROM store_tags WHERE id = ?", (tag_id,)).fetchone()
        if row is None:
            raise NotFoundError(f"Store tag {tag_id} not found.")
        conn.execute("DELETE FROM store_tags WHERE id = ?", (tag_id,))


def get_store_conn(conn: sqlite3.Connection, store_id: int) -> StoreResponse:
    """Fetch a store within an active connection."""
    row = conn.execute(
        "SELECT id, name, memo, created_at FROM stores WHERE id = ?",
        (store_id,),
    ).fetchone()
    if row is None:
        raise NotFoundError(f"Store {store_id} not found.")
    tags = fetch_tags_map_conn(conn, "store_store_tags", [store_id]).get(store_id, [])
    return _row_to_store(row, tags)


def get_or_create_store_conn(
    conn: sqlite3.Connection,
    name: str,
    memo: str = "",
) -> StoreResponse:
    """Find a store by normalized name or create it in the active transaction."""
    cleaned = _normalize_name(name, "Store name")
    row = conn.execute(
        "SELECT id FROM stores WHERE name = ?",
        (cleaned,),
    ).fetchone()
    if row is not None:
        return get_store_conn(conn, int(row["id"]))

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
        tags_map = fetch_tags_map_conn(
            conn,
            "store_store_tags",
            [int(row["id"]) for row in rows],
        )
        return [_row_to_store(row, tags_map.get(int(row["id"]), [])) for row in rows]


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
    cleaned = _normalize_name(data.name, "Store name")
    with db.connect() as conn:
        try:
            cursor = conn.execute(
                "INSERT INTO stores (name, memo, created_at) VALUES (?, ?, ?)",
                (cleaned, data.memo.strip(), now_iso()),
            )
        except sqlite3.IntegrityError as exc:
            raise ConflictError(f"Store '{cleaned}' already exists.") from exc
        store_id = int(cursor.lastrowid)
        replace_tags_conn(conn, "store_store_tags", store_id, data.store_tags)
        return get_store_conn(conn, store_id)


def update_store(db: Database, store_id: int, data: StoreUpdate) -> StoreResponse:
    """Update store fields and optional store tags."""
    fields = data.model_fields_set
    with db.connect() as conn:
        current = get_store_conn(conn, store_id)
        new_name = (
            _normalize_name(data.name, "Store name")
            if "name" in fields and data.name is not None
            else current.name
        )
        new_memo = (
            data.memo.strip()
            if "memo" in fields and data.memo is not None
            else current.memo
        )
        try:
            conn.execute(
                "UPDATE stores SET name = ?, memo = ? WHERE id = ?",
                (new_name, new_memo, store_id),
            )
        except sqlite3.IntegrityError as exc:
            raise ConflictError(f"Store '{new_name}' already exists.") from exc
        if "store_tags" in fields and data.store_tags is not None:
            replace_tags_conn(conn, "store_store_tags", store_id, data.store_tags)
        return get_store_conn(conn, store_id)


def upsert_store(
    db: Database,
    *,
    name: str,
    store_tags: list[str] | None = None,
    memo: str | None = None,
) -> StoreResponse:
    """Create or update a store by exact name."""
    cleaned = _normalize_name(name, "Store name")
    with db.connect() as conn:
        row = conn.execute("SELECT id FROM stores WHERE name = ?", (cleaned,)).fetchone()
    if row is None:
        return create_store(
            db,
            StoreCreate(
                name=cleaned,
                memo=(memo or "").strip(),
                store_tags=store_tags or [],
            ),
        )
    return update_store(
        db,
        int(row["id"]),
        StoreUpdate(
            memo=memo,
            store_tags=store_tags,
        ),
    )


def delete_store(db: Database, store_id: int) -> None:
    """Delete a store."""
    with db.connect() as conn:
        get_store_conn(conn, store_id)
        conn.execute("DELETE FROM stores WHERE id = ?", (store_id,))
