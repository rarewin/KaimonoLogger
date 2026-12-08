"""Integration tests for the Streamable HTTP MCP endpoint."""

import json
from pathlib import Path
from typing import Any

import httpx

from kaimono_server.config import Settings
from kaimono_server.main import create_app


def _parse_mcp_response(response: httpx.Response) -> dict[str, Any]:
    content_type = response.headers.get("content-type", "")
    if "text/event-stream" in content_type:
        for line in response.text.splitlines():
            if line.startswith("data: "):
                return json.loads(line[len("data: ") :])
        raise AssertionError(f"No JSON-RPC data line in SSE response: {response.text}")
    return response.json()


async def _mcp_rpc(
    client: httpx.AsyncClient,
    method: str,
    params: dict[str, Any] | None = None,
    req_id: int | None = 1,
    headers: dict[str, str] | None = None,
) -> httpx.Response:
    payload: dict[str, Any] = {"jsonrpc": "2.0", "method": method}
    if req_id is not None:
        payload["id"] = req_id
    if params is not None:
        payload["params"] = params

    req_headers = {
        "Accept": "application/json, text/event-stream",
        "Content-Type": "application/json",
    }
    if headers:
        req_headers.update(headers)
    return await client.post("/mcp", json=payload, headers=req_headers)


async def test_mcp_auth_and_tool_workflow(tmp_path: Path) -> None:
    app = create_app(Settings(db_path=tmp_path / "mcp_test.db", api_token="mcp-secret"))
    auth = {"Authorization": "Bearer mcp-secret"}

    async with app.router.lifespan_context(app):
        transport = httpx.ASGITransport(app=app)
        async with httpx.AsyncClient(transport=transport, base_url="http://testserver") as client:
            # Unauthorized request is rejected
            unauth = await _mcp_rpc(
                client,
                "initialize",
                {
                    "protocolVersion": "2025-03-26",
                    "capabilities": {},
                    "clientInfo": {"name": "pytest", "version": "1.0"},
                },
            )
            assert unauth.status_code == 401

            # Initialize MCP session
            init_res = await _mcp_rpc(
                client,
                "initialize",
                {
                    "protocolVersion": "2025-03-26",
                    "capabilities": {},
                    "clientInfo": {"name": "pytest", "version": "1.0"},
                },
                req_id=1,
                headers=auth,
            )
            assert init_res.status_code == 200
            init_json = _parse_mcp_response(init_res)
            assert init_json["result"]["serverInfo"]["name"] == "KaimonoLogger"

            # List tools
            tools_res = await _mcp_rpc(client, "tools/list", {}, req_id=2, headers=auth)
            assert tools_res.status_code == 200
            tools_payload = _parse_mcp_response(tools_res)
            tool_names = {tool["name"] for tool in tools_payload["result"]["tools"]}
            assert {
                "list_shopping_items",
                "add_shopping_item",
                "complete_shopping_item",
                "list_consumables",
                "upsert_consumable",
                "update_consumable_status",
                "record_purchase",
                "list_purchase_logs",
                "get_consumable_detail",
                "start_using_consumable",
                "finish_using_consumable",
                "record_consumption_log",
                "list_stores",
                "list_store_tags",
                "upsert_store",
                "get_db_schema",
                "query_readonly_sql",
            }.issubset(tool_names)

            # Call upsert_consumable -> add_shopping_item -> record_purchase -> query_readonly_sql
            upsert_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "upsert_consumable",
                    "arguments": {
                        "name": "食器用洗剤",
                        "category": "キッチン",
                        "status": "low",
                        "remaining_note": "あと3日",
                        "typical_cycle_days": 30,
                    },
                },
                req_id=3,
                headers=auth,
            )
            assert upsert_res.status_code == 200
            item_data = json.loads(
                _parse_mcp_response(upsert_res)["result"]["content"][0]["text"]
            )
            item_id = item_data["id"]

            add_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "add_shopping_item",
                    "arguments": {
                        "item_id": item_id,
                        "quantity": "詰め替え2個",
                        "store_name": "イオン",
                    },
                },
                req_id=4,
                headers=auth,
            )
            assert add_res.status_code == 200
            shopping_data = json.loads(
                _parse_mcp_response(add_res)["result"]["content"][0]["text"]
            )
            assert shopping_data["name"] == "食器用洗剤"
            assert shopping_data["target_store_name"] == "イオン"

            purchase_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "record_purchase",
                    "arguments": {
                        "item_id": item_id,
                        "purchased_at": "2026-12-07",
                        "price": 298,
                        "store_name": "イオン",
                    },
                },
                req_id=5,
                headers=auth,
            )
            assert purchase_res.status_code == 200

            sql_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "query_readonly_sql",
                    "arguments": {
                        "sql": "SELECT item_name, price FROM purchase_logs WHERE item_id = "
                        f"{item_id}"
                    },
                },
                req_id=6,
                headers=auth,
            )
            assert sql_res.status_code == 200
            sql_data = json.loads(_parse_mcp_response(sql_res)["result"]["content"][0]["text"])
            assert sql_data["rows"] == [{"item_name": "食器用洗剤", "price": 298}]

            start_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "start_using_consumable",
                    "arguments": {"item_id": item_id, "started_at": "2026-12-07"},
                },
                req_id=7,
                headers=auth,
            )
            assert start_res.status_code == 200

            finish_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "finish_using_consumable",
                    "arguments": {"item_id": item_id, "finished_at": "2026-12-27"},
                },
                req_id=8,
                headers=auth,
            )
            assert finish_res.status_code == 200
            finish_data = json.loads(
                _parse_mcp_response(finish_res)["result"]["content"][0]["text"]
            )
            assert finish_data["duration_days"] == 20

            detail_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "get_consumable_detail",
                    "arguments": {"item_id": item_id},
                },
                req_id=9,
                headers=auth,
            )
            assert detail_res.status_code == 200
            detail_data = json.loads(
                _parse_mcp_response(detail_res)["result"]["content"][0]["text"]
            )
            assert detail_data["item"]["average_cycle_days"] == 20
            assert len(detail_data["purchases"]) == 1
            assert len(detail_data["consumption_logs"]) == 1

            store_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "upsert_store",
                    "arguments": {"name": "イオン", "store_tags": ["スーパー", "ドラッグストア"]},
                },
                req_id=10,
                headers=auth,
            )
            assert store_res.status_code == 200
            tags_res = await _mcp_rpc(
                client,
                "tools/call",
                {"name": "list_store_tags", "arguments": {}},
                req_id=11,
                headers=auth,
            )
            assert tags_res.status_code == 200
            filtered_res = await _mcp_rpc(
                client,
                "tools/call",
                {
                    "name": "list_shopping_items",
                    "arguments": {"store_name": "イオン"},
                },
                req_id=12,
                headers=auth,
            )
            assert filtered_res.status_code == 200
            filtered_items = [
                json.loads(block["text"])
                for block in _parse_mcp_response(filtered_res)["result"]["content"]
            ]
            assert [entry["name"] for entry in filtered_items] == ["食器用洗剤"]
