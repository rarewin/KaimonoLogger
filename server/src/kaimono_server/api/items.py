"""Item / consumable REST API endpoints."""

from typing import Annotated

from fastapi import APIRouter, Query, Response, status

from kaimono_server.api.deps import DbDep
from kaimono_server.models import (
    ItemCreate,
    ItemResponse,
    ItemStatus,
    ItemStockUpdate,
    ItemUpdate,
)
from kaimono_server.services import items as item_service

router = APIRouter(prefix="/api/items", tags=["items"])


@router.get("", response_model=list[ItemResponse])
def list_items_endpoint(
    db: DbDep,
    item_status: Annotated[ItemStatus | None, Query(alias="status")] = None,
    category: Annotated[str | None, Query()] = None,
    is_consumable: Annotated[bool | None, Query()] = None,
    expiring_within_days: Annotated[int | None, Query(ge=0)] = None,
    search: Annotated[str | None, Query()] = None,
) -> list[ItemResponse]:
    """List items and consumables with optional filtering."""
    return item_service.list_items(
        db,
        status=item_status,
        category=category,
        is_consumable=is_consumable,
        expiring_within_days=expiring_within_days,
        search=search,
    )


@router.post("", response_model=ItemResponse, status_code=status.HTTP_201_CREATED)
def create_item_endpoint(payload: ItemCreate, db: DbDep) -> ItemResponse:
    """Create a new item/consumable."""
    return item_service.create_item(db, payload)


@router.get("/{item_id}", response_model=ItemResponse)
def get_item_endpoint(item_id: int, db: DbDep) -> ItemResponse:
    """Get a single item by ID."""
    return item_service.get_item(db, item_id)


@router.patch("/{item_id}", response_model=ItemResponse)
def update_item_endpoint(item_id: int, payload: ItemUpdate, db: DbDep) -> ItemResponse:
    """Update an item."""
    return item_service.update_item(db, item_id, payload)


@router.patch("/{item_id}/stock", response_model=ItemResponse)
def update_item_stock_endpoint(
    item_id: int,
    payload: ItemStockUpdate,
    db: DbDep,
) -> ItemResponse:
    """Update stock status and remaining note for an item."""
    return item_service.update_item_stock(db, item_id, payload)


@router.delete("/{item_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_item_endpoint(item_id: int, db: DbDep) -> Response:
    """Delete an item."""
    item_service.delete_item(db, item_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
