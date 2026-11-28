"""Outbox consumer: polls document-service, embeds changed documents, acks.

Same contract as search-service's poller (consumer name 'ai'), and the same
guarantee: events survive until every configured consumer acks them, so an
ai-side crash replays instead of losing changes.
"""

from __future__ import annotations

import asyncio
import logging

import httpx

from memex_ai.chunking import chunk_text
from memex_ai.providers import get_embedder
from memex_ai.settings import settings
from memex_ai.store import store

log = logging.getLogger("memex-ai.indexer")

CONSUMER = "ai"
_LAST_ID_KEY = "outbox_last_id"


async def _embed_and_store(client: httpx.AsyncClient, document_id: str) -> None:
    try:
        res = await client.get(
            f"/internal/documents/{document_id}/index-doc",
            headers={"X-Internal-Token": settings.internal_token},
        )
        res.raise_for_status()
        doc = res.json()
    except Exception:
        store.delete_document(document_id)  # deleted between event and fetch
        return
    chunks = chunk_text(doc.get("contentText") or "")
    if not chunks:
        store.delete_document(document_id)
        return
    embeddings = await get_embedder().embed(chunks)
    store.upsert_document(document_id, doc["title"], chunks, embeddings)


async def _backfill(client: httpx.AsyncClient) -> None:
    res = await client.get("/internal/documents/index-all",
                           headers={"X-Internal-Token": settings.internal_token})
    res.raise_for_status()
    docs = res.json()
    for doc in docs:
        chunks = chunk_text(doc.get("contentText") or "")
        if chunks:
            embeddings = await get_embedder().embed(chunks)
            store.upsert_document(doc["documentId"], doc["title"], chunks, embeddings)
    log.info("ai backfill: embedded %d documents (%d chunks total)", len(docs), store.count_chunks())


async def poll_loop() -> None:
    await asyncio.sleep(2)  # let the app boot first
    last = store.get_meta(_LAST_ID_KEY)
    async with httpx.AsyncClient(base_url=settings.document_service_url, timeout=15) as client:
        while True:
            if last is None:
                try:
                    await _backfill(client)
                    store.set_meta(_LAST_ID_KEY, "0")
                    last = "0"
                except Exception as e:
                    log.warning("backfill deferred: %s", e)
                    await asyncio.sleep(settings.poll_seconds)
                    continue
            try:
                res = await client.get(
                    f"/internal/outbox?afterId={last}",
                    headers={"X-Internal-Token": settings.internal_token},
                )
                res.raise_for_status()
                events = res.json()
                for event in events:
                    if event["type"] == "DOC_DELETE":
                        store.delete_document(str(event["documentId"]))
                    else:
                        await _embed_and_store(client, str(event["documentId"]))
                    last = str(event["id"])
                if events:
                    await client.post("/internal/outbox/ack",
                                      headers={"X-Internal-Token": settings.internal_token},
                                      json={"consumer": CONSUMER, "through": int(last)})
                    store.set_meta(_LAST_ID_KEY, last)
            except Exception as e:
                log.warning("poll failed, retrying: %s", e)
            await asyncio.sleep(settings.poll_seconds)
