"""Purchase log REST API endpoints."""

from typing import Annotated

from fastapi import APIRouter, Query, Response, status

from kaimono_server.api.deps import DbDep
from kaimono_server.models import PurchaseCreate, PurchaseResponse, PurchaseUpdate
from kaimono_server.services import purchases as purchase_service

router = APIRouter(prefix="/api/purchases", tags=["purchases"])


@router.get("", response_model=list[PurchaseResponse])
def list_purchases_endpoint(
    db: DbDep,
    item_id: Annotated[int | None, Query()] = None,
    store_id: Annotated[int | None, Query()] = None,
    store_name: Annotated[str | None, Query()] = None,
    date_from: Annotated[str | None, Query()] = None,
    date_to: Annotated[str | None, Query()] = None,
    limit: Annotated[int, Query(ge=1, le=200)] = 50,
    offset: Annotated[int, Query(ge=0)] = 0,
) -> list[PurchaseResponse]:
    """List purchase logs."""
    return purchase_service.list_purchases(
        db,
        item_id=item_id,
        store_id=store_id,
        store_name=store_name,
        date_from=date_from,
        date_to=date_to,
        limit=limit,
        offset=offset,
    )


@router.post("", response_model=PurchaseResponse, status_code=status.HTTP_201_CREATED)
def create_purchase_endpoint(payload: PurchaseCreate, db: DbDep) -> PurchaseResponse:
    """Record a new purchase log."""
    return purchase_service.record_purchase(db, payload)


@router.get("/{purchase_id}", response_model=PurchaseResponse)
def get_purchase_endpoint(purchase_id: int, db: DbDep) -> PurchaseResponse:
    """Get a purchase log by ID."""
    return purchase_service.get_purchase(db, purchase_id)


@router.patch("/{purchase_id}", response_model=PurchaseResponse)
def update_purchase_endpoint(
    purchase_id: int,
    payload: PurchaseUpdate,
    db: DbDep,
) -> PurchaseResponse:
    """Update a purchase log."""
    return purchase_service.update_purchase(db, purchase_id, payload)


@router.delete("/{purchase_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_purchase_endpoint(purchase_id: int, db: DbDep) -> Response:
    """Delete a purchase log."""
    purchase_service.delete_purchase(db, purchase_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
