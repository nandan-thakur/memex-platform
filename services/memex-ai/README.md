# memex-ai

AI sidecar for **Memex**, a knowledge and documentation hub for engineering teams. Hosts the agentic features: semantic search embeddings, RAG-based Q&A with citations, summarization, and (stretch) an automatic documentation agent.

## Stack

- Python 3.15, FastAPI + uvicorn
- LangGraph for agent orchestration, langchain-core for abstractions
- uv for dependency and project management

## Why a separate service

The heavy lifting in the agentic stack (retrieval, orchestration, guardrails, streaming) is Python-native. Keeping it out of the Spring services lets memex-api stay lean and mirrors how real platforms split deterministic services from LLM workloads.

## Layout

- `src/memex_ai/main.py` - FastAPI app, `/health` live
- `src/memex_ai/settings.py` - env-driven config (`MEMEX_` prefix)
- RAG pipelines, embedding workers and LangGraph graphs land here in Phase 5

## Run

```bash
uv sync
uv run python -m memex_ai.main    # serves on :8090
curl localhost:8090/health
```

## Decision notes

- **uv over pip/poetry:** the current recommended Python project manager; fast, lockfile-native, and handles Python versions itself.
- **FastAPI + LangGraph:** matches the agentic platform stack this project is modeled on, and LangGraph gives explicit, inspectable agent graphs rather than opaque chains.
- **Sidecar, not embedded (LangChain4j):** a separate service keeps LLM concerns (cost, streaming, retries) isolated and is the architecture the target roles ask about.
