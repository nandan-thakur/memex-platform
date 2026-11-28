"""Runtime configuration, loaded from environment variables."""

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="MEMEX_")

    host: str = "0.0.0.0"
    port: int = 8090

    # Same signing secret as the Java services: memex-ai validates user JWTs itself.
    jwt_secret: str = "dev-only-secret-change-me-0123456789abcdef0123456789abcdef"

    # Indexing pipeline: poll document-service's transactional outbox.
    document_service_url: str = "http://localhost:8081"
    internal_token: str = "dev-internal-token-change-me"
    poll_seconds: float = 2.0

    # Version-service, for version-to-version summaries (user JWT is forwarded).
    version_service_url: str = "http://localhost:8083"

    # Search-service, for the BM25 half of hybrid search (user JWT is forwarded).
    search_service_url: str = "http://localhost:8082"

    # Local dev vector store (sqlite). Prod swaps in pgvector.
    db_path: str = "./data/memex-ai.db"

    # Providers. "dev" needs no keys and no network: hashed-bag-of-words
    # embeddings and extractive answers, clearly marked in every response.
    # Real providers: "ollama" (local), "openai", "gemini" (free API tier),
    # "groq" (free tier, chat only - no embeddings API).
    embedding_provider: str = "dev"
    chat_provider: str = "dev"
    ollama_base_url: str = "http://localhost:11434"
    ollama_embed_model: str = "nomic-embed-text"
    ollama_chat_model: str = "llama3.1"
    openai_api_key: str = ""
    openai_embed_model: str = "text-embedding-3-small"
    openai_chat_model: str = "gpt-4o-mini"
    # Gemini free tier (aistudio.google.com API key), via its OpenAI-compatible endpoint.
    gemini_api_key: str = ""
    gemini_base_url: str = "https://generativelanguage.googleapis.com/v1beta/openai"
    gemini_chat_model: str = "gemini-3.5-flash-lite"
    gemini_embed_model: str = "gemini-embedding-2"
    # Groq free tier (console.groq.com API key). Chat only; pair with gemini embeddings.
    groq_api_key: str = ""
    groq_base_url: str = "https://api.groq.com/openai/v1"
    groq_chat_model: str = "openai/gpt-oss-120b"

    embedding_dim: int = 384
    chunk_target_chars: int = 800

    cors_origins: str = "http://localhost:4200"


settings = Settings()
