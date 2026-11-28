# AI service (memex-ai)

Python (3.12 or newer) with FastAPI and uvicorn, managed with `uv`. Source: `services/memex-ai`. Port 8090.

## What it does

- Consumes document changes from document-service's outbox (consumer `ai`), splits documents into chunks (`chunking.py`) and stores embeddings (`indexer.py`, `store.py`).
- Semantic and hybrid search over those chunks.
- Retrieval-augmented question answering with citations (`rag.py`), and summaries of a document or a version change.

It is a separate service because LLM workloads (cost, streaming, retries, Python-native tooling) are different from the deterministic Spring services.

## Providers

Chosen by `MEMEX_EMBEDDING_PROVIDER` and `MEMEX_CHAT_PROVIDER`.

| Provider | Chat | Embeddings | Needs |
| --- | --- | --- | --- |
| `dev` (default) | yes | yes | nothing; deterministic and clearly marked, for demos and tests |
| `ollama` | yes | yes | a local Ollama server |
| `openai` | yes | yes | `MEMEX_OPENAI_API_KEY` |
| `gemini` | yes | yes | `MEMEX_GEMINI_API_KEY` (free tier) |
| `groq` | yes | no | `MEMEX_GROQ_API_KEY` (free tier) |

A free real setup is Gemini for embeddings plus Gemini or Groq for chat. Put keys in a git-ignored `.env`, never in the repo.

## Storage and auth

The local vector store is SQLite (`MEMEX_DB_PATH`); a production deployment would swap in pgvector. Requests carry the user's JWT, verified in `auth.py` with the shared secret.

## Run and test

```bash
cd services/memex-ai
uv sync
uv run python -m memex_ai.main    # :8090
uv run pytest
# or from the repo root
pnpm exec nx serve memex-ai
pnpm exec nx test memex-ai
```

Nx treats it as one project with `uv` run-commands (`install`, `test`, `build`, `serve`, `docker-build`).
