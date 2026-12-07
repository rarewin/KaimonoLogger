"""FastAPI dependency helpers."""

from typing import Annotated

from fastapi import Depends, Request

from kaimono_server.db import Database


def get_db(request: Request) -> Database:
    """Retrieve the Database instance attached to the FastAPI application state."""
    return request.app.state.db


DbDep = Annotated[Database, Depends(get_db)]
