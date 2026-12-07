"""SQLite database management and migration runner."""

import re
import sqlite3
from collections.abc import Iterator
from contextlib import contextmanager
from datetime import date, datetime
from pathlib import Path

MIGRATIONS_DIR = Path(__file__).parent / "migrations"
_MIGRATION_PATTERN = re.compile(r"^(\d+)_.*\.sql$")


def now_iso() -> str:
    """Return current local timestamp as ISO 8601 string."""
    return datetime.now().astimezone().isoformat(timespec="seconds")


def today_str() -> str:
    """Return current local date as YYYY-MM-DD."""
    return date.today().isoformat()


def _discover_migrations() -> list[tuple[int, Path]]:
    migrations: list[tuple[int, Path]] = []
    if not MIGRATIONS_DIR.exists():
        return migrations
    for path in sorted(MIGRATIONS_DIR.iterdir()):
        match = _MIGRATION_PATTERN.match(path.name)
        if match and path.is_file():
            migrations.append((int(match.group(1)), path))
    migrations.sort(key=lambda item: item[0])
    return migrations


class Database:
    """Manages SQLite connections, WAL mode, and schema migrations."""

    def __init__(self, db_path: Path | str) -> None:
        self.db_path = Path(db_path)

    def _configure_connection(self, conn: sqlite3.Connection, *, readonly: bool = False) -> None:
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA busy_timeout = 5000;")
        if readonly:
            conn.execute("PRAGMA query_only = ON;")
        else:
            conn.execute("PRAGMA foreign_keys = ON;")
            conn.execute("PRAGMA journal_mode = WAL;")

    def initialize(self) -> None:
        """Create parent directories and apply pending SQL migrations."""
        self.db_path.parent.mkdir(parents=True, exist_ok=True)
        with self.connect() as conn:
            current_version = conn.execute("PRAGMA user_version;").fetchone()[0]
            for version, path in _discover_migrations():
                if version <= current_version:
                    continue
                sql = path.read_text(encoding="utf-8")
                conn.executescript(sql)
                conn.execute(f"PRAGMA user_version = {version};")
                current_version = version

    @contextmanager
    def connect(self) -> Iterator[sqlite3.Connection]:
        """Yield a read-write SQLite connection wrapped in a transaction."""
        conn = sqlite3.connect(self.db_path, isolation_level="DEFERRED")
        try:
            self._configure_connection(conn, readonly=False)
            yield conn
            conn.commit()
        except Exception:
            conn.rollback()
            raise
        finally:
            conn.close()

    @contextmanager
    def connect_readonly(self) -> Iterator[sqlite3.Connection]:
        """Yield a strictly read-only SQLite connection."""
        resolved = self.db_path.resolve()
        uri = f"{resolved.as_uri()}?mode=ro"
        conn = sqlite3.connect(uri, uri=True)
        try:
            self._configure_connection(conn, readonly=True)
            yield conn
        finally:
            conn.close()
