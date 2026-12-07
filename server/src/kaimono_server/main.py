"""FastAPI entrypoint mounting REST API routers and Streamable HTTP MCP server."""

import secrets
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

import uvicorn
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from mcp.server.transport_security import TransportSecuritySettings

from kaimono_server.api import items, purchases, shopping, stores
from kaimono_server.config import Settings
from kaimono_server.db import Database
from kaimono_server.errors import ConflictError, NotFoundError, ValidationError
from kaimono_server.mcp_server import create_mcp_server


def _is_authorized(auth_header: str | None, expected_token: str) -> bool:
    if not auth_header:
        return False
    scheme, _, token = auth_header.partition(" ")
    if scheme.lower() != "bearer" or not token:
        return False
    return secrets.compare_digest(token, expected_token)


def create_app(settings: Settings | None = None) -> FastAPI:
    """Create a configured FastAPI application with REST API and MCP endpoint."""
    cfg = settings or Settings()
    db = Database(cfg.db_path)
    mcp = create_mcp_server(db)
    # Build streamable HTTP sub-app before accessing mcp.session_manager in lifespan.
    mcp_app = mcp.streamable_http_app(
        streamable_http_path="/mcp",
        stateless_http=True,
        transport_security=TransportSecuritySettings(enable_dns_rebinding_protection=False),
    )

    @asynccontextmanager
    async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
        db.initialize()
        async with mcp.session_manager.run():
            yield

    app = FastAPI(title="KaimonoLogger Server", version="0.1.0", lifespan=lifespan)
    app.state.db = db
    app.state.settings = cfg

    @app.middleware("http")
    async def bearer_auth_middleware(request: Request, call_next):
        if cfg.api_token and request.url.path != "/health":
            if not _is_authorized(request.headers.get("Authorization"), cfg.api_token):
                return JSONResponse(status_code=401, content={"detail": "Unauthorized"})
        return await call_next(request)

    @app.exception_handler(NotFoundError)
    async def not_found_handler(_request: Request, exc: NotFoundError) -> JSONResponse:
        return JSONResponse(status_code=404, content={"detail": str(exc)})

    @app.exception_handler(ValidationError)
    async def validation_handler(_request: Request, exc: ValidationError) -> JSONResponse:
        return JSONResponse(status_code=400, content={"detail": str(exc)})

    @app.exception_handler(ConflictError)
    async def conflict_handler(_request: Request, exc: ConflictError) -> JSONResponse:
        return JSONResponse(status_code=409, content={"detail": str(exc)})

    @app.get("/health", tags=["health"])
    def health() -> dict[str, str]:
        return {"status": "ok"}

    app.include_router(stores.router)
    app.include_router(items.router)
    app.include_router(shopping.router)
    app.include_router(purchases.router)
    # Mount at "/" with streamable_http_path="/mcp" to avoid 307 trailing-slash redirects.
    app.mount("/", mcp_app)

    return app


def run() -> None:
    """Start uvicorn server using Settings."""
    settings = Settings()
    app = create_app(settings)
    uvicorn.run(app, host=settings.host, port=settings.port)


if __name__ == "__main__":
    run()
