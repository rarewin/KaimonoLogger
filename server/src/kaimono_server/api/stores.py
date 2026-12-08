"""Store and store tag REST API endpoints."""

from fastapi import APIRouter, Response, status

from kaimono_server.api.deps import DbDep
from kaimono_server.models import (
    StoreCreate,
    StoreResponse,
    StoreTagCreate,
    StoreTagResponse,
    StoreUpdate,
)
from kaimono_server.services import stores as store_service

router = APIRouter(prefix="/api/stores", tags=["stores"])


# Register static /tags routes before /{store_id} to avoid path parameter conflicts.
@router.get("/tags", response_model=list[StoreTagResponse])
def list_store_tags_endpoint(db: DbDep) -> list[StoreTagResponse]:
    """List all registered store category/type tags."""
    return store_service.list_store_tags(db)


@router.post("/tags", response_model=StoreTagResponse, status_code=status.HTTP_201_CREATED)
def create_store_tag_endpoint(payload: StoreTagCreate, db: DbDep) -> StoreTagResponse:
    """Create a store category/type tag."""
    return store_service.create_store_tag(db, payload)


@router.delete("/tags/{tag_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_store_tag_endpoint(tag_id: int, db: DbDep) -> Response:
    """Delete a store category/type tag."""
    store_service.delete_store_tag(db, tag_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.get("", response_model=list[StoreResponse])
def list_stores_endpoint(db: DbDep) -> list[StoreResponse]:
    """List all stores."""
    return store_service.list_stores(db)


@router.post("", response_model=StoreResponse, status_code=status.HTTP_201_CREATED)
def create_store_endpoint(payload: StoreCreate, db: DbDep) -> StoreResponse:
    """Create a store."""
    return store_service.create_store(db, payload)


@router.patch("/{store_id}", response_model=StoreResponse)
def update_store_endpoint(
    store_id: int,
    payload: StoreUpdate,
    db: DbDep,
) -> StoreResponse:
    """Update a store."""
    return store_service.update_store(db, store_id, payload)


@router.delete("/{store_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_store_endpoint(store_id: int, db: DbDep) -> Response:
    """Delete a store."""
    store_service.delete_store(db, store_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
