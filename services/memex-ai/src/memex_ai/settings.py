"""Runtime configuration, loaded from environment variables."""

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="MEMEX_")

    host: str = "0.0.0.0"
    port: int = 8090


settings = Settings()
