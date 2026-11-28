"""Memex AI sidecar: RAG, semantic search and summarization for the Memex knowledge hub."""

import asyncio
import html
import json
from contextlib import asynccontextmanager
from typing import Annotated

import httpx
from fastapi import Depends, FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import StreamingResponse
from pydantic import BaseModel

from memex_ai.auth import current_user
from memex_ai.indexer import poll_loop
from memex_ai.providers import get_chat, get_embedder
from memex_ai.rag import rag_graph
from memex_ai.settings import settings
from memex_ai.store import store


@asynccontextmanager
async def lifespan(app: FastAPI):
    task = asyncio.create_task(poll_loop())
    yield
    task.cancel()


app = FastAPI(title="memex-ai", version="0.1.0", lifespan=lifespan)
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins.split(","),
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["Authorization", "Content-Type"],
)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP", "service": "memex-ai"}


@app.get("/api/search/semantic")
async def semantic_search(q: str, user: Annotated[dict, Depends(current_user)]) -> dict:
    [query_vec] = await get_embedder().embed([q])
    chunks = [c for c in store.search(query_vec, k=12) if c["score"] > 0.01]
    best: dict[str, dict] = {}
    for chunk in chunks:
        best.setdefault(chunk["documentId"], chunk)
    return {
        "provider": get_embedder().name,
        "results": [
            {"documentId": c["documentId"], "title": c["title"],
             "snippet": c["text"][:240], "score": round(c["score"], 4)}
            for c in list(best.values())[:8]
        ],
    }


@app.get("/api/search/hybrid")
async def hybrid_search(q: str, request: Request,
                        user: Annotated[dict, Depends(current_user)]) -> dict:
    """Reciprocal-rank fusion of BM25 (search-service) and vector results."""
    [query_vec] = await get_embedder().embed([q])
    semantic = store.search(query_vec, k=12)
    bm25: list[dict] = []
    async with httpx.AsyncClient(base_url=settings.search_service_url, timeout=15) as client:
        try:
            res = await client.get("/api/search", params={"q": q},
                                   headers={"Authorization": request.headers["authorization"]})
            if res.is_success:
                bm25 = res.json()
        except Exception:
            pass  # BM25 half offline: still return the vector half

    rrf: dict[str, dict] = {}

    def add(doc_id: str, rank: int, found_by: str, title: str, snippet_html: str) -> None:
        entry = rrf.setdefault(doc_id, {"documentId": doc_id, "title": title,
                                        "snippetHtml": "", "foundBy": [], "score": 0.0})
        entry["score"] += 1.0 / (60 + rank)
        if found_by not in entry["foundBy"]:
            entry["foundBy"].append(found_by)
        if not entry["snippetHtml"]:
            entry["snippetHtml"] = snippet_html

    for rank, hit in enumerate(bm25):
        add(hit["documentId"], rank, "bm25", hit["title"], hit.get("snippet") or "")
    best_sem: dict[str, dict] = {}
    for chunk in semantic:
        best_sem.setdefault(chunk["documentId"], chunk)
    for rank, chunk in enumerate(best_sem.values()):
        add(chunk["documentId"], rank, "semantic", chunk["title"],
            html.escape(chunk["text"][:240]))

    fused = sorted(rrf.values(), key=lambda e: e["score"], reverse=True)
    return {"embedder": get_embedder().name, "results": fused[:10]}


class AskBody(BaseModel):
    question: str


@app.post("/api/ai/ask")
async def ask(body: AskBody, user: Annotated[dict, Depends(current_user)]) -> StreamingResponse:
    state = await rag_graph.ainvoke({"question": body.question})
    chunks = state["chunks"]
    chat = get_chat()

    async def events():
        sources = [{"n": i + 1, "documentId": c["documentId"], "title": c["title"],
                    "snippet": c["text"][:200]} for i, c in enumerate(chunks)]
        yield f"event: sources\ndata: {json.dumps(sources)}\n\n"
        async for token in chat.stream_answer(body.question, chunks):
            yield f"event: token\ndata: {json.dumps(token)}\n\n"
        yield f"event: done\ndata: {json.dumps({'provider': chat.name})}\n\n"

    return StreamingResponse(events(), media_type="text/event-stream")


@app.post("/api/ai/documents/{document_id}/summary")
async def summarize_document(document_id: str,
                             user: Annotated[dict, Depends(current_user)]) -> dict:
    async with httpx.AsyncClient(base_url=settings.document_service_url, timeout=15) as client:
        res = await client.get(f"/internal/documents/{document_id}/index-doc",
                               headers={"X-Internal-Token": settings.internal_token})
        if res.status_code == 404:
            return {"error": "document not found"}
        res.raise_for_status()
        doc = res.json()
    chat = get_chat()
    return {"summary": await chat.summarize(doc["title"], doc.get("contentText") or ""),
            "provider": chat.name, "title": doc["title"]}


class VersionSummaryBody(BaseModel):
    documentId: str
    fromVersion: int
    toVersion: int


@app.post("/api/ai/versions/summary")
async def summarize_versions(body: VersionSummaryBody, request: Request,
                             user: Annotated[dict, Depends(current_user)]) -> dict:
    auth = request.headers["authorization"]
    async with httpx.AsyncClient(base_url=settings.version_service_url, timeout=15) as client:
        before = (await client.get(f"/api/documents/{body.documentId}/versions/{body.fromVersion}",
                                   headers={"Authorization": auth})).json()
        after = (await client.get(f"/api/documents/{body.documentId}/versions/{body.toVersion}",
                                  headers={"Authorization": auth})).json()
    chat = get_chat()
    return {
        "summary": await chat.diff_summary(
            after.get("title", ""), before.get("contentText", ""), after.get("contentText", "")),
        "provider": chat.name,
        "fromVersion": body.fromVersion,
        "toVersion": body.toVersion,
    }


def main() -> None:
    import uvicorn

    uvicorn.run(app, host=settings.host, port=settings.port)


if __name__ == "__main__":
    main()
