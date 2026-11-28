# memex-ai

AI sidecar for **Memex**, a knowledge and documentation hub for engineering teams. Hosts the agentic features: semantic search embeddings, RAG-based Q&A with citations, summarization, and (stretch) an automatic documentation agent.

## Stack

- Python 3.15, FastAPI + uvicorn
- LangGraph for agent orchestration, langchain-core for abstractions
- uv for dependency and project management

## Why a separate service

The heavy lifting in the agentic stack (retrieval, orchestration, guardrails, streaming) is Python-native. Keeping it out of the Spring services lets the Spring services stay lean and mirrors how real platforms split deterministic services from LLM workloads.

## Layout

- `src/memex_ai/main.py` - FastAPI app, `/health` live
- `src/memex_ai/settings.py` - env-driven config (`MEMEX_` prefix)
- RAG pipelines, embedding workers and LangGraph graphs land here in Phase 5

## LLM and embedding providers

Selected with `MEMEX_EMBEDDING_PROVIDER` / `MEMEX_CHAT_PROVIDER`:

| provider | chat | embeddings | needs |
| --- | --- | --- | --- |
| `dev` (default) | yes | yes | nothing - deterministic, key-free, clearly marked |
| `ollama` | yes | yes | a local Ollama server |
| `openai` | yes | yes | `MEMEX_OPENAI_API_KEY` |
| `gemini` | yes | yes | `MEMEX_GEMINI_API_KEY` (free tier from aistudio.google.com) |
| `groq` | yes | no | `MEMEX_GROQ_API_KEY` (free tier from console.groq.com) |

A free, key-only setup is `MEMEX_EMBEDDING_PROVIDER=gemini` plus either
`MEMEX_CHAT_PROVIDER=gemini` or `MEMEX_CHAT_PROVIDER=groq` (Groq has no
embeddings API). Model names are env-overridable (`MEMEX_GEMINI_CHAT_MODEL`,
`MEMEX_GROQ_CHAT_MODEL`, ...) since free-tier lineups change.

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
