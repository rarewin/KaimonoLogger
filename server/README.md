# KaimonoLogger Server

買い物リスト・消耗品在庫・購入ログを管理するローカルサーバです。Androidアプリ向けのREST APIと、AIクライアント（Gemini / Antigravity / Muse など）向けのMCPサーバ（Streamable HTTP / stdio）を単一プロセスで提供します。

## セットアップ

```bash
cd server
uv sync
cp .env.example .env
```

`.env`（または環境変数）を設定して起動します。

## 環境変数

| 変数名 | デフォルト | 説明 |
| :--- | :--- | :--- |
| `KAIMONO_DB_PATH` | `data/kaimono.db` | SQLiteデータベースファイルのパス |
| `KAIMONO_API_TOKEN` | `""`（空） | Bearer認証トークン。空の場合は認証なし（VPN専用想定でも設定推奨） |
| `KAIMONO_HOST` | `0.0.0.0` | バインドアドレス |
| `KAIMONO_PORT` | `8000` | 待受ポート |

## 起動方法

### HTTPサーバ（REST API + Streamable HTTP MCP）

```bash
uv run kaimono-server
```

- Health check: `GET /health`（認証不要）
- REST API: `/api/stores`, `/api/items`, `/api/shopping`, `/api/purchases`
- OpenAPI docs: `/docs`（`KAIMONO_API_TOKEN` 設定時はBearer認証が必要）
- MCP Streamable HTTP: `/mcp`

### stdio MCPサーバ（同一マシン上のAIクライアント向け）

```bash
uv run kaimono-mcp
```

## systemd 常駐設定例

`/etc/systemd/system/kaimono-server.service`:

```ini
[Unit]
Description=KaimonoLogger Server
After=network-online.target

[Service]
Type=simple
User=<your-user>
WorkingDirectory=/path/to/KaimonoLogger/server
EnvironmentFile=/path/to/KaimonoLogger/server/.env
ExecStart=/path/to/uv run kaimono-server
Restart=on-failure
RestartSec=5

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now kaimono-server
```

## MCPクライアント接続設定例

VPN内のローカルサーバへ直接接続できるのは、端末・ローカル環境で動作するCLI／エージェントクライアント（`agy`、`Gemini CLI`、`Muse Code` など）です。

> [!NOTE]
> Web版・スマホアプリ版の Gemini や Meta Muse アプリから接続する場合は、クラウド側からエンドポイントへアクセスするため、VPN内アドレスではなく公開HTTPS URL（Cloudflare Tunnel / Tailscale Funnel 等）と適切な認証方式が必要になります。

### Antigravity（`agy`）

設定ファイル: `~/.gemini/config/mcp_config.json`

VPN経由（Streamable HTTP）:

```json
{
  "mcpServers": {
    "kaimono-logger": {
      "url": "http://100.64.0.10:8000/mcp",
      "headers": {
        "Authorization": "Bearer YOUR_SECRET_TOKEN"
      }
    }
  }
}
```

サーバ同一マシン（stdio）:

```json
{
  "mcpServers": {
    "kaimono-logger": {
      "command": "/path/to/uv",
      "args": ["run", "--directory", "/path/to/KaimonoLogger/server", "kaimono-mcp"],
      "env": {
        "KAIMONO_DB_PATH": "/path/to/KaimonoLogger/server/data/kaimono.db"
      }
    }
  }
}
```

### Gemini CLI（`gemini`）

設定ファイル: `~/.gemini/settings.json`（グローバル）または `.gemini/settings.json`（プロジェクト単位）

Streamable HTTP には `url`（旧SSE用）ではなく **`httpUrl`** を指定します。

```json
{
  "mcpServers": {
    "kaimono-logger": {
      "httpUrl": "http://100.64.0.10:8000/mcp",
      "headers": {
        "Authorization": "Bearer YOUR_SECRET_TOKEN"
      }
    }
  }
}
```

### Muse Code（`muse`）

設定ファイル: `~/.config/muse/settings.json`

ルートに `"schema_version": 1` が必須で、キー名は `mcp_servers` になります。`"mode": "optional"` を付けておくと VPN 未接続時でも起動がブロックされません（同一マシンなら `command` / `args` の stdio も設定可）。

```json
{
  "schema_version": 1,
  "mcp_servers": {
    "kaimono-logger": {
      "transport": "streamable_http",
      "url": "http://100.64.0.10:8000/mcp",
      "headers": {
        "Authorization": "Bearer YOUR_SECRET_TOKEN"
      },
      "mode": "optional"
    }
  }
}
```

## テスト・Lint

```bash
uv run pytest -v
uv run ruff check src tests
```
