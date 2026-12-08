"""MCP server definition exposing shopping, consumables, purchase logs, and read-only SQL."""

from typing import Any

from mcp.server.mcpserver import MCPServer

from kaimono_server.db import Database
from kaimono_server.models import (
    ConsumptionLogCreate,
    FinishUsingRequest,
    ItemStatus,
    ItemStockUpdate,
    PurchaseCreate,
    ShoppingItemCompleteRequest,
    ShoppingItemCreate,
    StartUsingRequest,
)
from kaimono_server.services import consumption as consumption_service
from kaimono_server.services import items as item_service
from kaimono_server.services import purchases as purchase_service
from kaimono_server.services import readonly_query as readonly_service
from kaimono_server.services import shopping as shopping_service
from kaimono_server.services import stores as store_service


def create_mcp_server(db: Database) -> MCPServer:
    """Build an MCPServer instance wired to the given Database."""
    mcp = MCPServer(
        "KaimonoLogger",
        instructions=(
            "Personal shopping list, consumables tracker, and purchase log server. "
            "Use dedicated tools for mutations. For custom analytics or search, inspect the schema "
            "with get_db_schema and run SELECT/WITH queries via query_readonly_sql."
        ),
    )

    @mcp.tool()
    def list_shopping_items(
        include_checked: bool = False,
        store_name: str | None = None,
        store_tag: str | None = None,
    ) -> list[dict[str, Any]]:
        """List shopping items (unchecked first), optionally filtered by store or store tag."""
        return [
            item.model_dump()
            for item in shopping_service.list_shopping_items(
                db,
                include_checked=include_checked,
                store_name=store_name,
                store_tag=store_tag,
            )
        ]

    @mcp.tool()
    def add_shopping_item(
        name: str | None = None,
        item_id: int | None = None,
        quantity: str = "1",
        store_name: str | None = None,
        store_tags: list[str] | None = None,
        priority: int = 0,
        note: str = "",
    ) -> dict[str, Any]:
        """Add an entry to the shopping list. Provide name and/or item_id."""
        created = shopping_service.add_shopping_item(
            db,
            ShoppingItemCreate(
                item_id=item_id,
                name=name,
                quantity=quantity,
                target_store_name=store_name,
                store_tags=store_tags,
                priority=priority,
                note=note,
            ),
        )
        return created.model_dump()

    @mcp.tool()
    def complete_shopping_item(
        shopping_item_id: int,
        record_purchase: bool = False,
        price: int | None = None,
        store_name: str | None = None,
        purchased_at: str | None = None,
        quantity: str | None = None,
        note: str | None = None,
        restock_item: bool = True,
        remove_from_list: bool = False,
    ) -> dict[str, Any]:
        """Check off a shopping list item and optionally record it as a purchase log."""
        shopping_item, purchase = shopping_service.complete_shopping_item(
            db,
            shopping_item_id,
            ShoppingItemCompleteRequest(
                record_purchase=record_purchase,
                purchased_at=purchased_at,
                price=price,
                quantity=quantity,
                store_name=store_name,
                note=note,
                restock_item=restock_item,
                remove_from_list=remove_from_list,
            ),
        )
        return {
            "shopping_item": shopping_item.model_dump() if shopping_item is not None else None,
            "purchase": purchase.model_dump() if purchase is not None else None,
        }

    @mcp.tool()
    def list_consumables(
        status: ItemStatus | None = None,
        category: str | None = None,
        expiring_within_days: int | None = None,
        search: str | None = None,
        store_name: str | None = None,
        store_tag: str | None = None,
    ) -> list[dict[str, Any]]:
        """List consumables/items with latest purchase info, sorted by urgency."""
        return [
            item.model_dump()
            for item in item_service.list_items(
                db,
                status=status,
                category=category,
                expiring_within_days=expiring_within_days,
                search=search,
                store_name=store_name,
                store_tag=store_tag,
            )
        ]

    @mcp.tool()
    def upsert_consumable(
        name: str,
        item_id: int | None = None,
        category: str = "",
        status: ItemStatus = "in_stock",
        remaining_note: str = "",
        estimated_runout_date: str | None = None,
        typical_cycle_days: int | None = None,
        default_store_name: str | None = None,
        store_tags: list[str] | None = None,
        memo: str = "",
        is_consumable: bool = True,
    ) -> dict[str, Any]:
        """Create or update a consumable/item by item_id or exact name."""
        item = item_service.upsert_item_by_name(
            db,
            name=name,
            item_id=item_id,
            category=category,
            status=status,
            remaining_note=remaining_note,
            estimated_runout_date=estimated_runout_date,
            typical_cycle_days=typical_cycle_days,
            default_store_name=default_store_name,
            store_tags=store_tags,
            memo=memo,
            is_consumable=is_consumable,
        )
        return item.model_dump()

    @mcp.tool()
    def update_consumable_status(
        item_id: int,
        status: ItemStatus | None = None,
        remaining_note: str | None = None,
        estimated_runout_date: str | None = None,
    ) -> dict[str, Any]:
        """Update stock status, remaining note, or estimated runout date of an item."""
        updated = item_service.update_item_stock(
            db,
            item_id,
            ItemStockUpdate(
                status=status,
                remaining_note=remaining_note,
                estimated_runout_date=estimated_runout_date,
            ),
        )
        return updated.model_dump()

    @mcp.tool()
    def record_purchase(
        item_name: str | None = None,
        item_id: int | None = None,
        purchased_at: str | None = None,
        price: int | None = None,
        quantity: str = "1",
        store_name: str | None = None,
        note: str = "",
        restock_item: bool = True,
    ) -> dict[str, Any]:
        """Record a purchase log and optionally restock the linked consumable."""
        created = purchase_service.record_purchase(
            db,
            PurchaseCreate(
                item_id=item_id,
                item_name=item_name,
                purchased_at=purchased_at,
                price=price,
                quantity=quantity,
                store_name=store_name,
                note=note,
                restock_item=restock_item,
            ),
        )
        return created.model_dump()

    @mcp.tool()
    def list_purchase_logs(
        item_id: int | None = None,
        store_name: str | None = None,
        date_from: str | None = None,
        date_to: str | None = None,
        limit: int = 30,
    ) -> list[dict[str, Any]]:
        """List recent purchase logs with optional filters."""
        return [
            log.model_dump()
            for log in purchase_service.list_purchases(
                db,
                item_id=item_id,
                store_name=store_name,
                date_from=date_from,
                date_to=date_to,
                limit=limit,
            )
        ]

    @mcp.tool()
    def get_consumable_detail(item_id: int) -> dict[str, Any]:
        """Return item details including purchase history and usage period logs."""
        return consumption_service.get_item_detail(db, item_id).model_dump()

    @mcp.tool()
    def start_using_consumable(
        item_id: int,
        started_at: str | None = None,
        note: str = "",
        update_item_status: bool = True,
    ) -> dict[str, Any]:
        """Record the date when an item started being used."""
        return consumption_service.start_using_item(
            db,
            item_id,
            StartUsingRequest(
                started_at=started_at,
                note=note,
                update_item_status=update_item_status,
            ),
        ).model_dump()

    @mcp.tool()
    def finish_using_consumable(
        item_id: int,
        finished_at: str | None = None,
        note: str = "",
        status_after: ItemStatus | None = "out_of_stock",
    ) -> dict[str, Any]:
        """Record the date when an item finished being used and close any open usage period."""
        return consumption_service.finish_using_item(
            db,
            item_id,
            FinishUsingRequest(
                finished_at=finished_at,
                note=note,
                status_after=status_after,
            ),
        ).model_dump()

    @mcp.tool()
    def record_consumption_log(
        item_id: int,
        started_at: str | None = None,
        finished_at: str | None = None,
        note: str = "",
    ) -> dict[str, Any]:
        """Manually record a usage period (started_at and/or finished_at) for an item."""
        return consumption_service.create_consumption_log(
            db,
            item_id,
            ConsumptionLogCreate(started_at=started_at, finished_at=finished_at, note=note),
        ).model_dump()

    @mcp.tool()
    def list_stores() -> list[dict[str, Any]]:
        """List registered stores."""
        return [store.model_dump() for store in store_service.list_stores(db)]

    @mcp.tool()
    def list_store_tags() -> list[dict[str, Any]]:
        """List store category/type tags (e.g. スーパー, ドラッグストア)."""
        return [tag.model_dump() for tag in store_service.list_store_tags(db)]

    @mcp.tool()
    def upsert_store(
        name: str,
        store_tags: list[str] | None = None,
        memo: str | None = None,
    ) -> dict[str, Any]:
        """Create or update a store with its store type tags."""
        return store_service.upsert_store(
            db,
            name=name,
            store_tags=store_tags,
            memo=memo,
        ).model_dump()

    @mcp.tool()
    def get_db_schema() -> str:
        """Return SQLite table and index definitions for read-only querying."""
        return readonly_service.get_db_schema(db)

    @mcp.tool()
    def query_readonly_sql(sql: str, max_rows: int = 100) -> dict[str, Any]:
        """Run a read-only SELECT or WITH SQL query against the SQLite database."""
        return readonly_service.execute_readonly_sql(db, sql, max_rows=max_rows).model_dump()

    return mcp
