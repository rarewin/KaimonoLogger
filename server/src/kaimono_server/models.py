"""Pydantic request and response models."""

from datetime import date
from typing import Annotated, Any, Literal

from pydantic import AfterValidator, BaseModel, ConfigDict, Field

ItemStatus = Literal["in_stock", "low", "out_of_stock", "archived"]


def _validate_iso_date(value: str) -> str:
    try:
        date.fromisoformat(value)
    except ValueError as exc:
        raise ValueError("Date must be in YYYY-MM-DD format") from exc
    return value


IsoDateStr = Annotated[str, AfterValidator(_validate_iso_date)]


class StoreTagCreate(BaseModel):
    """Request body for creating a store category/type tag."""

    name: str = Field(min_length=1, max_length=50)


class StoreTagResponse(BaseModel):
    """Store category/type tag representation."""

    id: int
    name: str
    created_at: str


class StoreCreate(BaseModel):
    """Request body for creating a store."""

    name: str = Field(min_length=1, max_length=100)
    memo: str = Field(default="", max_length=500)
    store_tags: list[str] = Field(default_factory=list)


class StoreUpdate(BaseModel):
    """Request body for updating a store."""

    name: str | None = Field(default=None, min_length=1, max_length=100)
    memo: str | None = Field(default=None, max_length=500)
    store_tags: list[str] | None = None


class StoreResponse(BaseModel):
    """Store representation."""

    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    memo: str
    store_tags: list[str] = Field(default_factory=list)
    created_at: str


class ItemCreate(BaseModel):
    """Request body for creating an item/consumable."""

    name: str = Field(min_length=1, max_length=200)
    category: str = Field(default="", max_length=100)
    is_consumable: bool = True
    status: ItemStatus = "in_stock"
    remaining_note: str = Field(default="", max_length=300)
    estimated_runout_date: IsoDateStr | None = None
    typical_cycle_days: int | None = Field(default=None, gt=0, le=3650)
    default_store_id: int | None = None
    default_store_name: str | None = Field(default=None, max_length=100)
    store_tags: list[str] = Field(default_factory=list)
    memo: str = Field(default="", max_length=1000)


class ItemUpdate(BaseModel):
    """Request body for updating an item/consumable."""

    name: str | None = Field(default=None, min_length=1, max_length=200)
    category: str | None = Field(default=None, max_length=100)
    is_consumable: bool | None = None
    status: ItemStatus | None = None
    remaining_note: str | None = Field(default=None, max_length=300)
    estimated_runout_date: IsoDateStr | None = None
    typical_cycle_days: int | None = Field(default=None, gt=0, le=3650)
    default_store_id: int | None = None
    default_store_name: str | None = Field(default=None, max_length=100)
    store_tags: list[str] | None = None
    memo: str | None = Field(default=None, max_length=1000)


class ItemStockUpdate(BaseModel):
    """Request body for updating consumable stock status and runout info."""

    status: ItemStatus | None = None
    remaining_note: str | None = Field(default=None, max_length=300)
    estimated_runout_date: IsoDateStr | None = None


class ItemResponse(BaseModel):
    """Item representation enriched with default store and latest purchase info."""

    id: int
    name: str
    category: str
    is_consumable: bool
    status: ItemStatus
    remaining_note: str
    estimated_runout_date: str | None
    typical_cycle_days: int | None
    default_store_id: int | None
    default_store_name: str | None
    store_tags: list[str] = Field(default_factory=list)
    memo: str
    created_at: str
    updated_at: str
    last_purchased_at: str | None = None
    last_price: int | None = None
    last_store_name: str | None = None
    current_started_at: str | None = None
    last_finished_at: str | None = None
    average_cycle_days: int | None = None


class ConsumptionLogCreate(BaseModel):
    """Request body for recording a usage period log manually."""

    started_at: IsoDateStr | None = None
    finished_at: IsoDateStr | None = None
    note: str = Field(default="", max_length=500)


class ConsumptionLogUpdate(BaseModel):
    """Request body for updating a usage period log."""

    started_at: IsoDateStr | None = None
    finished_at: IsoDateStr | None = None
    note: str | None = Field(default=None, max_length=500)


class StartUsingRequest(BaseModel):
    """Request body for marking an item as started in use."""

    started_at: IsoDateStr | None = None
    note: str = Field(default="", max_length=500)
    update_item_status: bool = True


class FinishUsingRequest(BaseModel):
    """Request body for marking an item as finished."""

    finished_at: IsoDateStr | None = None
    note: str = Field(default="", max_length=500)
    status_after: ItemStatus | None = "out_of_stock"


class ConsumptionLogResponse(BaseModel):
    """Usage period log representation."""

    id: int
    item_id: int
    started_at: str | None
    finished_at: str | None
    duration_days: int | None
    note: str
    created_at: str
    updated_at: str


class ItemDetailResponse(BaseModel):
    """Detailed item view including purchase history and usage logs."""

    item: ItemResponse
    purchases: list["PurchaseResponse"]
    consumption_logs: list[ConsumptionLogResponse]


class ShoppingItemCreate(BaseModel):
    """Request body for adding an entry to the shopping list."""

    item_id: int | None = None
    name: str | None = Field(default=None, max_length=200)
    quantity: str = Field(default="1", max_length=100)
    target_store_id: int | None = None
    target_store_name: str | None = Field(default=None, max_length=100)
    store_tags: list[str] | None = None
    priority: int = Field(default=0, ge=0, le=1)
    note: str = Field(default="", max_length=500)


class ShoppingItemUpdate(BaseModel):
    """Request body for updating a shopping list entry."""

    name: str | None = Field(default=None, min_length=1, max_length=200)
    quantity: str | None = Field(default=None, max_length=100)
    target_store_id: int | None = None
    target_store_name: str | None = Field(default=None, max_length=100)
    store_tags: list[str] | None = None
    priority: int | None = Field(default=None, ge=0, le=1)
    note: str | None = Field(default=None, max_length=500)
    is_checked: bool | None = None


class ShoppingItemCompleteRequest(BaseModel):
    """Request body for completing a shopping item with optional purchase logging."""

    record_purchase: bool = False
    purchased_at: IsoDateStr | None = None
    price: int | None = Field(default=None, ge=0)
    quantity: str | None = Field(default=None, max_length=100)
    store_id: int | None = None
    store_name: str | None = Field(default=None, max_length=100)
    note: str | None = Field(default=None, max_length=500)
    restock_item: bool = True
    remove_from_list: bool = False


class ShoppingCheckoutItem(BaseModel):
    """Single item entry inside a batch checkout request."""

    shopping_id: int
    price: int | None = Field(default=None, ge=0)
    quantity: str | None = Field(default=None, max_length=100)
    store_id: int | None = None
    store_name: str | None = Field(default=None, max_length=100)
    note: str | None = Field(default=None, max_length=500)
    restock_item: bool = True


class ShoppingCheckoutRequest(BaseModel):
    """Request body for converting checked shopping items into purchase logs."""

    purchased_at: IsoDateStr | None = None
    default_store_id: int | None = None
    default_store_name: str | None = Field(default=None, max_length=100)
    items: list[ShoppingCheckoutItem] = Field(min_length=1)


class ShoppingItemResponse(BaseModel):
    """Shopping list entry representation."""

    id: int
    item_id: int | None
    item_name: str | None
    name: str
    quantity: str
    target_store_id: int | None
    target_store_name: str | None
    store_tags: list[str] = Field(default_factory=list)
    priority: int
    note: str
    is_checked: bool
    created_at: str
    checked_at: str | None


class PurchaseCreate(BaseModel):
    """Request body for recording a purchase."""

    item_id: int | None = None
    item_name: str | None = Field(default=None, max_length=200)
    purchased_at: IsoDateStr | None = None
    price: int | None = Field(default=None, ge=0)
    quantity: str = Field(default="1", max_length=100)
    store_id: int | None = None
    store_name: str | None = Field(default=None, max_length=100)
    note: str = Field(default="", max_length=500)
    restock_item: bool = True
    remaining_note: str | None = Field(default=None, max_length=300)


class PurchaseUpdate(BaseModel):
    """Request body for updating a purchase log."""

    item_id: int | None = None
    item_name: str | None = Field(default=None, min_length=1, max_length=200)
    purchased_at: IsoDateStr | None = None
    price: int | None = Field(default=None, ge=0)
    quantity: str | None = Field(default=None, max_length=100)
    store_id: int | None = None
    store_name: str | None = Field(default=None, max_length=100)
    note: str | None = Field(default=None, max_length=500)


class PurchaseResponse(BaseModel):
    """Purchase log representation."""

    id: int
    item_id: int | None
    item_name: str
    purchased_at: str
    price: int | None
    quantity: str
    store_id: int | None
    store_name: str | None
    note: str
    created_at: str


class ReadonlyQueryResult(BaseModel):
    """Result of a read-only SQL query."""

    columns: list[str]
    rows: list[dict[str, Any]]
    row_count: int
    truncated: bool
