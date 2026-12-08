"""Shopping list REST API endpoints."""

from typing import Annotated

from fastapi import APIRouter, Query, Response, status
from pydantic import BaseModel

from kaimono_server.api.deps import DbDep
from kaimono_server.models import (
    PurchaseResponse,
    ShoppingCheckoutRequest,
    ShoppingItemCompleteRequest,
    ShoppingItemCreate,
    ShoppingItemResponse,
    ShoppingItemUpdate,
)
from kaimono_server.services import shopping as shopping_service

router = APIRouter(prefix="/api/shopping", tags=["shopping"])


class ShoppingCompleteResponse(BaseModel):
    """Response for completing a shopping list item."""

    shopping_item: ShoppingItemResponse | None
    purchase: PurchaseResponse | None


class ClearCheckedResponse(BaseModel):
    """Response for clearing checked shopping list items."""

    deleted_count: int


@router.get("", response_model=list[ShoppingItemResponse])
def list_shopping_endpoint(
    db: DbDep,
    include_checked: Annotated[bool, Query()] = False,
    store_id: Annotated[int | None, Query()] = None,
    store_name: Annotated[str | None, Query()] = None,
    store_tag: Annotated[str | None, Query()] = None,
) -> list[ShoppingItemResponse]:
    """List shopping list entries."""
    return shopping_service.list_shopping_items(
        db,
        include_checked=include_checked,
        store_id=store_id,
        store_name=store_name,
        store_tag=store_tag,
    )


@router.post("", response_model=ShoppingItemResponse, status_code=status.HTTP_201_CREATED)
def add_shopping_endpoint(payload: ShoppingItemCreate, db: DbDep) -> ShoppingItemResponse:
    """Add an item to the shopping list."""
    return shopping_service.add_shopping_item(db, payload)


@router.post("/checkout", response_model=list[PurchaseResponse])
def checkout_shopping_endpoint(
    payload: ShoppingCheckoutRequest,
    db: DbDep,
) -> list[PurchaseResponse]:
    """Convert selected shopping list entries into purchase logs."""
    return shopping_service.checkout_checked_items(db, payload)


@router.delete("/checked", response_model=ClearCheckedResponse)
def clear_checked_endpoint(db: DbDep) -> ClearCheckedResponse:
    """Delete all checked items from the shopping list."""
    deleted = shopping_service.clear_checked_items(db)
    return ClearCheckedResponse(deleted_count=deleted)


@router.patch("/{shopping_id}", response_model=ShoppingItemResponse)
def update_shopping_endpoint(
    shopping_id: int,
    payload: ShoppingItemUpdate,
    db: DbDep,
) -> ShoppingItemResponse:
    """Update a shopping list entry."""
    return shopping_service.update_shopping_item(db, shopping_id, payload)


@router.post("/{shopping_id}/complete", response_model=ShoppingCompleteResponse)
def complete_shopping_endpoint(
    shopping_id: int,
    payload: ShoppingItemCompleteRequest,
    db: DbDep,
) -> ShoppingCompleteResponse:
    """Check off a shopping list item and optionally record a purchase."""
    shopping_item, purchase = shopping_service.complete_shopping_item(db, shopping_id, payload)
    return ShoppingCompleteResponse(shopping_item=shopping_item, purchase=purchase)


@router.delete("/{shopping_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_shopping_endpoint(shopping_id: int, db: DbDep) -> Response:
    """Delete a shopping list entry."""
    shopping_service.delete_shopping_item(db, shopping_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
