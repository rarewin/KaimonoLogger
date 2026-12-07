"""Consumable usage period logs (started_at / finished_at) and detail view."""

import sqlite3
from datetime import date, timedelta

from kaimono_server.db import Database, now_iso, today_str
from kaimono_server.errors import NotFoundError, ValidationError
from kaimono_server.models import (
    ConsumptionLogCreate,
    ConsumptionLogResponse,
    ConsumptionLogUpdate,
    FinishUsingRequest,
    ItemDetailResponse,
    StartUsingRequest,
)
from kaimono_server.services import items as item_service
from kaimono_server.services import purchases as purchase_service


def _validate_period(started_at: str | None, finished_at: str | None) -> int | None:
    if started_at is None and finished_at is None:
        raise ValidationError("Either started_at or finished_at must be provided.")
    if started_at is not None and finished_at is not None:
        if finished_at < started_at:
            raise ValidationError("finished_at must be on or after started_at.")
        return (date.fromisoformat(finished_at) - date.fromisoformat(started_at)).days
    return None


def _row_to_consumption_log(row: sqlite3.Row) -> ConsumptionLogResponse:
    started_at = row["started_at"]
    finished_at = row["finished_at"]
    duration = None
    if started_at is not None and finished_at is not None:
        duration = (date.fromisoformat(finished_at) - date.fromisoformat(started_at)).days
    return ConsumptionLogResponse(
        id=row["id"],
        item_id=row["item_id"],
        started_at=started_at,
        finished_at=finished_at,
        duration_days=duration,
        note=row["note"],
        created_at=row["created_at"],
        updated_at=row["updated_at"],
    )


def _get_log_conn(conn: sqlite3.Connection, log_id: int) -> ConsumptionLogResponse:
    row = conn.execute(
        """
        SELECT id, item_id, started_at, finished_at, note, created_at, updated_at
        FROM consumption_logs
        WHERE id = ?
        """,
        (log_id,),
    ).fetchone()
    if row is None:
        raise NotFoundError(f"Consumption log {log_id} not found.")
    return _row_to_consumption_log(row)


def list_consumption_logs(db: Database, item_id: int) -> list[ConsumptionLogResponse]:
    """List usage period logs for an item, newest first."""
    with db.connect() as conn:
        item_service.get_item_conn(conn, item_id)
        rows = conn.execute(
            """
            SELECT id, item_id, started_at, finished_at, note, created_at, updated_at
            FROM consumption_logs
            WHERE item_id = ?
            ORDER BY COALESCE(finished_at, started_at) DESC, id DESC
            """,
            (item_id,),
        ).fetchall()
        return [_row_to_consumption_log(row) for row in rows]


def create_consumption_log(
    db: Database,
    item_id: int,
    data: ConsumptionLogCreate,
) -> ConsumptionLogResponse:
    """Create a usage period log entry."""
    _validate_period(data.started_at, data.finished_at)
    now = now_iso()
    with db.connect() as conn:
        item_service.get_item_conn(conn, item_id)
        cursor = conn.execute(
            """
            INSERT INTO consumption_logs (
                item_id, started_at, finished_at, note, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?)
            """,
            (item_id, data.started_at, data.finished_at, data.note.strip(), now, now),
        )
        return _get_log_conn(conn, int(cursor.lastrowid))


def start_using_item(
    db: Database,
    item_id: int,
    data: StartUsingRequest,
) -> ConsumptionLogResponse:
    """Record the start date of using an item and optionally update item status."""
    started_at = data.started_at or today_str()
    now = now_iso()
    with db.connect() as conn:
        item = item_service.get_item_conn(conn, item_id)
        cursor = conn.execute(
            """
            INSERT INTO consumption_logs (
                item_id, started_at, finished_at, note, created_at, updated_at
            ) VALUES (?, ?, NULL, ?, ?, ?)
            """,
            (item_id, started_at, data.note.strip(), now, now),
        )

        if data.update_item_status:
            cycle_days = item.typical_cycle_days or item.average_cycle_days
            next_runout = item.estimated_runout_date
            if cycle_days is not None:
                next_runout = (
                    date.fromisoformat(started_at) + timedelta(days=cycle_days)
                ).isoformat()
            conn.execute(
                """
                UPDATE items
                SET status = 'in_stock', estimated_runout_date = ?, updated_at = ?
                WHERE id = ?
                """,
                (next_runout, now, item_id),
            )

        return _get_log_conn(conn, int(cursor.lastrowid))


def finish_using_item(
    db: Database,
    item_id: int,
    data: FinishUsingRequest,
) -> ConsumptionLogResponse:
    """Close the latest open usage log with finished_at, or create a finish-only log."""
    finished_at = data.finished_at or today_str()
    now = now_iso()
    cleaned_note = data.note.strip()

    with db.connect() as conn:
        item_service.get_item_conn(conn, item_id)
        open_row = conn.execute(
            """
            SELECT id, note
            FROM consumption_logs
            WHERE item_id = ?
              AND started_at IS NOT NULL
              AND finished_at IS NULL
              AND started_at <= ?
            ORDER BY started_at DESC, id DESC
            LIMIT 1
            """,
            (item_id, finished_at),
        ).fetchone()

        if open_row is not None:
            log_id = int(open_row["id"])
            existing_note = str(open_row["note"]).strip()
            merged_note = (
                f"{existing_note} / {cleaned_note}"
                if existing_note and cleaned_note
                else (cleaned_note or existing_note)
            )
            conn.execute(
                """
                UPDATE consumption_logs
                SET finished_at = ?, note = ?, updated_at = ?
                WHERE id = ?
                """,
                (finished_at, merged_note, now, log_id),
            )
        else:
            cursor = conn.execute(
                """
                INSERT INTO consumption_logs (
                    item_id, started_at, finished_at, note, created_at, updated_at
                ) VALUES (?, NULL, ?, ?, ?, ?)
                """,
                (item_id, finished_at, cleaned_note, now, now),
            )
            log_id = int(cursor.lastrowid)

        if data.status_after is not None:
            conn.execute(
                "UPDATE items SET status = ?, updated_at = ? WHERE id = ?",
                (data.status_after, now, item_id),
            )

        return _get_log_conn(conn, log_id)


def update_consumption_log(
    db: Database,
    log_id: int,
    data: ConsumptionLogUpdate,
) -> ConsumptionLogResponse:
    """Update a usage period log entry."""
    fields = data.model_fields_set
    with db.connect() as conn:
        current = _get_log_conn(conn, log_id)
        started_at = data.started_at if "started_at" in fields else current.started_at
        finished_at = data.finished_at if "finished_at" in fields else current.finished_at
        note = (
            data.note.strip()
            if "note" in fields and data.note is not None
            else current.note
        )
        _validate_period(started_at, finished_at)
        conn.execute(
            """
            UPDATE consumption_logs
            SET started_at = ?, finished_at = ?, note = ?, updated_at = ?
            WHERE id = ?
            """,
            (started_at, finished_at, note, now_iso(), log_id),
        )
        return _get_log_conn(conn, log_id)


def delete_consumption_log(db: Database, log_id: int) -> None:
    """Delete a usage period log entry."""
    with db.connect() as conn:
        _get_log_conn(conn, log_id)
        conn.execute("DELETE FROM consumption_logs WHERE id = ?", (log_id,))


def get_item_detail(db: Database, item_id: int) -> ItemDetailResponse:
    """Return full item info, purchase history, and usage period logs."""
    item = item_service.get_item(db, item_id)
    purchases = purchase_service.list_purchases(db, item_id=item_id, limit=100)
    consumption_logs = list_consumption_logs(db, item_id)
    return ItemDetailResponse(
        item=item,
        purchases=purchases,
        consumption_logs=consumption_logs,
    )
