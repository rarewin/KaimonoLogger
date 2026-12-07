"""Read-only SQL query and schema inspection services for AI tools."""

import re
import sqlite3

from kaimono_server.db import Database
from kaimono_server.errors import ValidationError
from kaimono_server.models import ReadonlyQueryResult

_LEADING_COMMENTS_RE = re.compile(
    r"^(?:\s+|--[^\n]*(?:\n|$)|/\*[\s\S]*?\*/)+",
)
_STRING_LITERAL_RE = re.compile(r"'(?:''|[^'])*'|\"(?:\"\"|[^\"])*\"")


def _strip_leading_comments(sql: str) -> str:
    return _LEADING_COMMENTS_RE.sub("", sql).strip()


def _strip_comments_and_literals(sql: str) -> str:
    without_block_comments = re.sub(r"/\*[\s\S]*?\*/", " ", sql)
    without_line_comments = re.sub(r"--[^\n]*", " ", without_block_comments)
    return _STRING_LITERAL_RE.sub("''", without_line_comments)


def _validate_readonly_sql(sql: str) -> str:
    cleaned = sql.strip()
    if cleaned.endswith(";"):
        cleaned = cleaned[:-1].strip()
    if not cleaned:
        raise ValidationError("SQL query must not be empty.")

    stripped = _strip_leading_comments(cleaned)
    if not stripped:
        raise ValidationError("SQL query must not be empty.")

    sanitized = _strip_comments_and_literals(stripped)
    if ";" in sanitized:
        raise ValidationError("Multiple SQL statements are not allowed.")

    first_token = sanitized.lstrip().split(None, 1)[0].upper()
    if first_token not in {"SELECT", "WITH"}:
        raise ValidationError("Only SELECT or WITH queries are allowed.")

    return cleaned


def get_db_schema(db: Database) -> str:
    """Return DDL statements for all user tables and indexes."""
    with db.connect_readonly() as conn:
        rows = conn.execute(
            """
            SELECT type, name, sql
            FROM sqlite_master
            WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%'
            ORDER BY CASE type WHEN 'table' THEN 0 WHEN 'index' THEN 1 ELSE 2 END, name ASC
            """
        ).fetchall()
    return "\n\n".join(f"{row['sql']};" for row in rows)


def execute_readonly_sql(
    db: Database,
    sql: str,
    *,
    max_rows: int = 100,
) -> ReadonlyQueryResult:
    """Execute a validated read-only SQL query and cap returned rows."""
    normalized_sql = _validate_readonly_sql(sql)
    clamped_limit = max(1, min(max_rows, 500))

    try:
        with db.connect_readonly() as conn:
            cursor = conn.execute(normalized_sql)
            columns = [desc[0] for desc in (cursor.description or [])]
            fetched = cursor.fetchmany(clamped_limit + 1)
    except sqlite3.Error as exc:
        raise ValidationError(f"Invalid SQL query: {exc}") from exc

    truncated = len(fetched) > clamped_limit
    limited_rows = fetched[:clamped_limit]
    rows = [dict(zip(columns, tuple(row), strict=False)) for row in limited_rows]
    return ReadonlyQueryResult(
        columns=columns,
        rows=rows,
        row_count=len(rows),
        truncated=truncated,
    )
