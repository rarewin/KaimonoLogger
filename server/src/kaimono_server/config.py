"""Application configuration."""

from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Server configuration loaded from environment variables or .env."""

    model_config = SettingsConfigDict(
        env_prefix="KAIMONO_",
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    db_path: Path = Path("data/kaimono.db")
    api_token: str = ""
    host: str = "0.0.0.0"
    port: int = 8000
