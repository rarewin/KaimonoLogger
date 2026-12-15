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


def test_batch_checkout_per_item_stores_and_notes(tmp_path: Path) -> None:
    with _make_client(tmp_path) as client:
        item_a = client.post(
            "/api/shopping",
            json={
                "name": "牛乳",
                "target_store_name": "スーパーA",
                "note": "特売品",
            },
        ).json()
        item_b = client.post(
            "/api/shopping",
            json={
                "name": "りんご",
                "note": "紅玉",
            },
        ).json()
        item_c = client.post(
            "/api/shopping",
            json={
                "name": "洗剤",
                "target_store_name": "スーパーA",
                "note": "メモあり",
            },
        ).json()

        checkout_res = client.post(
            "/api/shopping/checkout",
            json={
                "purchased_at": "2026-12-15",
                "default_store_name": "イオン",
                "items": [
                    {
                        "shopping_id": item_a["id"],
                        "price": 218,
                        "store_name": "ドラッグストアB",
                        "note": "明治おいしい牛乳 900ml",
                    },
                    {
                        "shopping_id": item_b["id"],
                        "price": 398,
                    },
                    {
                        "shopping_id": item_c["id"],
                        "price": 298,
                        "store_name": "",
                        "note": "",
                    },
                ],
            },
        )
        assert checkout_res.status_code == 200
        purchases = checkout_res.json()
        assert len(purchases) == 3

        assert purchases[0]["item_name"] == "牛乳"
        assert purchases[0]["store_name"] == "ドラッグストアB"
        assert purchases[0]["note"] == "明治おいしい牛乳 900ml"

        assert purchases[1]["item_name"] == "りんご"
        assert purchases[1]["store_name"] == "イオン"
        assert purchases[1]["note"] == "紅玉"

        assert purchases[2]["item_name"] == "洗剤"
        assert purchases[2]["store_name"] == "イオン"
        assert purchases[2]["note"] == ""

        # Clearing target_store_name without default_store_name records no store
        item_d = client.post(
            "/api/shopping",
            json={
                "name": "食パン",
                "target_store_name": "スーパーA",
            },
        ).json()
        checkout_no_store = client.post(
            "/api/shopping/checkout",
            json={
                "purchased_at": "2026-12-15",
                "default_store_name": None,
                "items": [{"shopping_id": item_d["id"], "store_name": ""}],
            },
        )
        assert checkout_no_store.status_code == 200
        cleared_purchase = checkout_no_store.json()[0]
        assert cleared_purchase["store_id"] is None
        assert cleared_purchase["store_name"] is None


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


def test_store_tags_and_store_attribute_filtering(tmp_path: Path) -> None:
    with _make_client(tmp_path) as client:
        # Initial tags + custom tag creation/deletion
        tags = client.get("/api/stores/tags").json()
        assert any(t["name"] == "ドラッグストア" for t in tags)
        custom_tag = client.post("/api/stores/tags", json={"name": "業務スーパー"}).json()
        assert custom_tag["name"] == "業務スーパー"

        # Register stores with type tags
        matsukiyo = client.post(
            "/api/stores",
            json={"name": "マツキヨ", "store_tags": ["ドラッグストア"]},
        ).json()
        cainz = client.post(
            "/api/stores",
            json={"name": "カインズ", "store_tags": ["ホームセンター"]},
        ).json()
        assert matsukiyo["store_tags"] == ["ドラッグストア"]

        # Item 1: generic item buyable at supermarket / drugstore / home center (no specific store)
        detergent = client.post(
            "/api/items",
            json={
                "name": "洗濯洗剤",
                "store_tags": ["スーパー", "ドラッグストア", "ホームセンター"],
            },
        ).json()
        # Item 2: specific store Matsukiyo (no explicit item tags)
        eyedrops = client.post(
            "/api/items",
            json={
                "name": "いつもの目薬",
                "default_store_id": matsukiyo["id"],
            },
        ).json()
        # Item 3: specific store Cainz even though it also has drugstore tag
        pet_sheet = client.post(
            "/api/items",
            json={
                "name": "ペットシート",
                "default_store_id": cainz["id"],
                "store_tags": ["ドラッグストア", "ホームセンター"],
            },
        ).json()
        assert set(detergent["store_tags"]) == {"スーパー", "ドラッグストア", "ホームセンター"}

        # Filter items by specific store Matsukiyo -> Matsukiyo-specific + generic drugstore items
        items_at_matsukiyo = client.get(
            "/api/items",
            params={"store_id": matsukiyo["id"]},
        ).json()
        assert {i["name"] for i in items_at_matsukiyo} == {"洗濯洗剤", "いつもの目薬"}
        assert pet_sheet["name"] not in {i["name"] for i in items_at_matsukiyo}

        # Filter items by tag "ドラッグストア" -> items with tag OR store having that tag
        items_drugstore = client.get("/api/items", params={"store_tag": "ドラッグストア"}).json()
        assert {i["name"] for i in items_drugstore} == {
            "洗濯洗剤",
            "いつもの目薬",
            "ペットシート",
        }

        # Shopping list inherits store_tags when linked to item
        s_detergent = client.post(
            "/api/shopping",
            json={"item_id": detergent["id"]},
        ).json()
        assert set(s_detergent["store_tags"]) == {"スーパー", "ドラッグストア", "ホームセンター"}
        client.post("/api/shopping", json={"item_id": eyedrops["id"]})
        client.post("/api/shopping", json={"item_id": pet_sheet["id"]})

        shopping_at_matsukiyo = client.get(
            "/api/shopping",
            params={"store_name": "マツキヨ"},
        ).json()
        assert {s["name"] for s in shopping_at_matsukiyo} == {"洗濯洗剤", "いつもの目薬"}

        del_tag = client.delete(f"/api/stores/tags/{custom_tag['id']}")
        assert del_tag.status_code == 204
