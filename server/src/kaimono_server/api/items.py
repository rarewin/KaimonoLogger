"""Item / consumable REST API endpoints."""

from typing import Annotated

from fastapi import APIRouter, Query, Response, status

from kaimono_server.api.deps import DbDep
from kaimono_server.models import (
    ConsumptionLogCreate,
    ConsumptionLogResponse,
    ConsumptionLogUpdate,
    FinishUsingRequest,
    ItemCreate,
    ItemDetailResponse,
    ItemResponse,
    ItemStatus,
    ItemStockUpdate,
    ItemUpdate,
    StartUsingRequest,
)
from kaimono_server.services import consumption as consumption_service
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
    store_id: Annotated[int | None, Query()] = None,
    store_name: Annotated[str | None, Query()] = None,
    store_tag: Annotated[str | None, Query()] = None,
) -> list[ItemResponse]:
    """List items and consumables with optional filtering."""
    return item_service.list_items(
        db,
        status=item_status,
        category=category,
        is_consumable=is_consumable,
        expiring_within_days=expiring_within_days,
        search=search,
        store_id=store_id,
        store_name=store_name,
        store_tag=store_tag,
    )


@router.post("", response_model=ItemResponse, status_code=status.HTTP_201_CREATED)
def create_item_endpoint(payload: ItemCreate, db: DbDep) -> ItemResponse:
    """Create a new item/consumable."""
    return item_service.create_item(db, payload)


# Register static /consumption-logs/* routes before /{item_id} to avoid path conflict.
@router.patch("/consumption-logs/{log_id}", response_model=ConsumptionLogResponse)
def update_consumption_log_endpoint(
    log_id: int,
    payload: ConsumptionLogUpdate,
    db: DbDep,
) -> ConsumptionLogResponse:
    """Update a usage period log entry."""
    return consumption_service.update_consumption_log(db, log_id, payload)


@router.delete("/consumption-logs/{log_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_consumption_log_endpoint(log_id: int, db: DbDep) -> Response:
    """Delete a usage period log entry."""
    consumption_service.delete_consumption_log(db, log_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.get("/{item_id}", response_model=ItemResponse)
def get_item_endpoint(item_id: int, db: DbDep) -> ItemResponse:
    """Get a single item by ID."""
    return item_service.get_item(db, item_id)


@router.get("/{item_id}/detail", response_model=ItemDetailResponse)
def get_item_detail_endpoint(item_id: int, db: DbDep) -> ItemDetailResponse:
    """Get item info together with purchase history and usage period logs."""
    return consumption_service.get_item_detail(db, item_id)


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


@router.get("/{item_id}/consumption-logs", response_model=list[ConsumptionLogResponse])
def list_consumption_logs_endpoint(item_id: int, db: DbDep) -> list[ConsumptionLogResponse]:
    """List usage period logs for an item."""
    return consumption_service.list_consumption_logs(db, item_id)


@router.post(
    "/{item_id}/consumption-logs",
    response_model=ConsumptionLogResponse,
    status_code=status.HTTP_201_CREATED,
)
def create_consumption_log_endpoint(
    item_id: int,
    payload: ConsumptionLogCreate,
    db: DbDep,
) -> ConsumptionLogResponse:
    """Create a usage period log entry for an item."""
    return consumption_service.create_consumption_log(db, item_id, payload)


@router.post(
    "/{item_id}/start-using",
    response_model=ConsumptionLogResponse,
    status_code=status.HTTP_201_CREATED,
)
def start_using_endpoint(
    item_id: int,
    payload: StartUsingRequest,
    db: DbDep,
) -> ConsumptionLogResponse:
    """Record the date when an item started being used."""
    return consumption_service.start_using_item(db, item_id, payload)


@router.post("/{item_id}/finish-using", response_model=ConsumptionLogResponse)
def finish_using_endpoint(
    item_id: int,
    payload: FinishUsingRequest,
    db: DbDep,
) -> ConsumptionLogResponse:
    """Record the date when an item finished being used."""
    return consumption_service.finish_using_item(db, item_id, payload)
