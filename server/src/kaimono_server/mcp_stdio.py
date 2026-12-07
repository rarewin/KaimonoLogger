"""Stdio entrypoint for local MCP clients."""

from kaimono_server.config import Settings
from kaimono_server.db import Database
from kaimono_server.mcp_server import create_mcp_server


def run() -> None:
    """Initialize SQLite and run the MCP server over stdio."""
    settings = Settings()
    db = Database(settings.db_path)
    db.initialize()
    mcp = create_mcp_server(db)
    mcp.run(transport="stdio")


if __name__ == "__main__":
    run()
