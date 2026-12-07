"""Tests for REST API endpoints, Bearer auth, and domain workflows."""

from datetime import date, timedelta
from pathlib import Path

from fastapi.testclient import TestClient

from kaimono_server.config import Settings
from kaimono_server.main import create_app


def _make_client(tmp_path: Path, token: str = "") -> TestClient:
    app = create_app(Settings(db_path=tmp_path / "api_test.db", api_token=token))
    return TestClient(app)


def test_bearer_auth_behavior(tmp_path: Path) -> None:
    with _make_client(tmp_path, token="secret-token") as client:
        assert client.get("/health").status_code == 200
        assert client.get("/api/stores").status_code == 401
        assert (
            client.get("/api/stores", headers={"Authorization": "Bearer wrong"}).status_code == 401
        )
        ok = client.get("/api/stores", headers={"Authorization": "Bearer secret-token"})
        assert ok.status_code == 200
        assert ok.json() == []

    with _make_client(tmp_path, token="") as open_client:
        assert open_client.get("/api/stores").status_code == 200


def test_stores_items_purchases_and_restock_workflow(tmp_path: Path) -> None:
    with _make_client(tmp_path) as client:
        store_res = client.post("/api/stores", json={"name": "近所のスーパー", "memo": "火曜特売"})
        assert store_res.status_code == 201
        store = store_res.json()
        assert client.post("/api/stores", json={"name": "近所のスーパー"}).status_code == 409

        soon = (date.today() + timedelta(days=3)).isoformat()
        far = (date.today() + timedelta(days=30)).isoformat()

        detergent = client.post(
            "/api/items",
            json={
                "name": "洗濯洗剤",
                "category": "日用品",
                "status": "low",
                "remaining_note": "あと1週間くらい",
                "estimated_runout_date": soon,
                "typical_cycle_days": 45,
                "default_store_id": store["id"],
            },
        ).json()
        client.post(
            "/api/items",
            json={
                "name": "電池",
                "category": "日用品",
                "status": "in_stock",
                "estimated_runout_date": far,
            },
        )

        expiring = client.get("/api/items", params={"expiring_within_days": 5}).json()
        assert [item["name"] for item in expiring] == ["洗濯洗剤"]

        # Record purchase -> should restock item and compute next estimated_runout_date
        purchase_res = client.post(
            "/api/purchases",
            json={
                "item_id": detergent["id"],
                "purchased_at": "2026-12-01",
                "price": 398,
                "quantity": "1本",
                "store_name": "ドラッグストア",
                "restock_item": True,
            },
        )
        assert purchase_res.status_code == 201
        purchase = purchase_res.json()
        assert purchase["store_name"] == "ドラッグストア"

        updated_detergent = client.get(f"/api/items/{detergent['id']}").json()
        assert updated_detergent["status"] == "in_stock"
        assert updated_detergent["remaining_note"] == ""
        assert updated_detergent["estimated_runout_date"] == "2027-01-15"
        assert updated_detergent["last_purchased_at"] == "2026-12-01"
        assert updated_detergent["last_price"] == 398
        assert updated_detergent["last_store_name"] == "ドラッグストア"

        # Update stock note explicitly
        stock_res = client.patch(
            f"/api/items/{detergent['id']}/stock",
            json={"status": "low", "remaining_note": "残り1/4"},
        )
        assert stock_res.status_code == 200
        assert stock_res.json()["status"] == "low"
        assert stock_res.json()["remaining_note"] == "残り1/4"


def test_shopping_complete_and_batch_checkout(tmp_path: Path) -> None:
    with _make_client(tmp_path) as client:
        item = client.post(
            "/api/items",
            json={
                "name": "牛乳",
                "status": "out_of_stock",
                "typical_cycle_days": 7,
                "default_store_name": "スーパーA",
            },
        ).json()

        # Add linked item (inherits name and default_store) + ad-hoc item
        s1 = client.post(
            "/api/shopping",
            json={"item_id": item["id"], "quantity": "2本", "priority": 1},
        ).json()
        assert s1["name"] == "牛乳"
        assert s1["target_store_name"] == "スーパーA"

        s2 = client.post(
            "/api/shopping",
            json={"name": "りんご", "quantity": "3個"},
        ).json()

        listed = client.get("/api/shopping").json()
        assert [entry["name"] for entry in listed] == ["牛乳", "りんご"]

        # Complete s1 with purchase log
        comp = client.post(
            f"/api/shopping/{s1['id']}/complete",
            json={
                "record_purchase": True,
                "purchased_at": "2026-12-07",
                "price": 420,
                "remove_from_list": False,
            },
        )
        assert comp.status_code == 200
        comp_body = comp.json()
        assert comp_body["shopping_item"]["is_checked"] is True
        assert comp_body["purchase"]["price"] == 420
        assert comp_body["purchase"]["store_name"] == "スーパーA"

        # Linked item was restocked
        refreshed_item = client.get(f"/api/items/{item['id']}").json()
        assert refreshed_item["status"] == "in_stock"
        assert refreshed_item["estimated_runout_date"] == "2026-12-14"

        # Default listing hides checked items
        assert [e["name"] for e in client.get("/api/shopping").json()] == ["りんご"]
        assert len(client.get("/api/shopping", params={"include_checked": True}).json()) == 2

        # Batch checkout s2
        checkout_res = client.post(
            "/api/shopping/checkout",
            json={
                "purchased_at": "2026-12-07",
                "default_store_name": "八百屋",
                "items": [{"shopping_id": s2["id"], "price": 500}],
            },
        )
        assert checkout_res.status_code == 200
        assert checkout_res.json()[0]["item_name"] == "りんご"
        assert checkout_res.json()[0]["store_name"] == "八百屋"

        # s2 removed by checkout, s1 remains checked until cleared
        remaining = client.get("/api/shopping", params={"include_checked": True}).json()
        assert [e["id"] for e in remaining] == [s1["id"]]
        cleared = client.delete("/api/shopping/checked").json()
        assert cleared["deleted_count"] == 1


def test_consumption_logs_and_item_detail(tmp_path: Path) -> None:
    with _make_client(tmp_path) as client:
        item = client.post(
            "/api/items",
            json={
                "name": "シャンプー",
                "category": "バス用品",
                "status": "in_stock",
                "typical_cycle_days": 30,
            },
        ).json()
        item_id = item["id"]

        client.post(
            "/api/purchases",
            json={
                "item_id": item_id,
                "purchased_at": "2026-11-01",
                "price": 780,
                "store_name": "マツキヨ",
            },
        )

        # Start using -> records open log and computes runout date
        started = client.post(
            f"/api/items/{item_id}/start-using",
            json={"started_at": "2026-11-05", "note": "開封"},
        )
        assert started.status_code == 201
        started_log = started.json()
        assert started_log["started_at"] == "2026-11-05"
        assert started_log["finished_at"] is None

        mid_item = client.get(f"/api/items/{item_id}").json()
        assert mid_item["current_started_at"] == "2026-11-05"
        assert mid_item["estimated_runout_date"] == "2026-12-05"

        # Finish using -> closes open log and calculates duration_days
        finished = client.post(
            f"/api/items/{item_id}/finish-using",
            json={"finished_at": "2026-12-05", "note": "使い切り", "status_after": "out_of_stock"},
        )
        assert finished.status_code == 200
        finished_log = finished.json()
        assert finished_log["id"] == started_log["id"]
        assert finished_log["duration_days"] == 30

        # Manual period creation + update + delete
        manual = client.post(
            f"/api/items/{item_id}/consumption-logs",
            json={"started_at": "2026-10-01", "finished_at": "2026-10-21"},
        )
        assert manual.status_code == 201
        manual_id = manual.json()["id"]

        patched = client.patch(
            f"/api/items/consumption-logs/{manual_id}",
            json={"note": "先月分"},
        )
        assert patched.status_code == 200
        assert patched.json()["note"] == "先月分"

        # Invalid period rejected
        bad = client.post(
            f"/api/items/{item_id}/consumption-logs",
            json={"started_at": "2026-12-10", "finished_at": "2026-12-01"},
        )
        assert bad.status_code == 400

        # Detail endpoint bundles item (with average_cycle_days=25), purchases, and logs
        detail_res = client.get(f"/api/items/{item_id}/detail")
        assert detail_res.status_code == 200
        detail = detail_res.json()
        assert detail["item"]["status"] == "out_of_stock"
        assert detail["item"]["current_started_at"] is None
        assert detail["item"]["last_finished_at"] == "2026-12-05"
        assert detail["item"]["average_cycle_days"] == 25
        assert len(detail["purchases"]) == 1
        assert len(detail["consumption_logs"]) == 2

        del_res = client.delete(f"/api/items/consumption-logs/{manual_id}")
        assert del_res.status_code == 204
        assert len(client.get(f"/api/items/{item_id}/consumption-logs").json()) == 1
