# Build context is the memex-ai repo root:
#   docker build -t memex-ai .
FROM ghcr.io/astral-sh/uv:python3.13-bookworm-slim
WORKDIR /app
COPY pyproject.toml uv.lock README.md ./
COPY src ./src
RUN uv sync --frozen --no-dev --no-editable
EXPOSE 8090
# Config is environment-driven (MEMEX_* variables); see src/memex_ai/settings.py.
# The dev vector store is sqlite under MEMEX_DB_PATH; mount /app/data to keep it.
CMD ["uv", "run", "--no-dev", "--no-sync", "uvicorn", "memex_ai.main:app", "--host", "0.0.0.0", "--port", "8090"]
