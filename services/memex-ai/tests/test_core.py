"""Unit tests for the deterministic dev pipeline: chunking, hashing embedder,
cosine, RRF fusion and the extractive dev chat. Everything here runs with no
keys and no network, by design."""

import asyncio
import math
import os

os.environ["MEMEX_DB_PATH"] = ":memory:"  # never touch a real data dir

from memex_ai.chunking import chunk_text
from memex_ai.providers import DevChat, HashEmbedder, tokenize
from memex_ai.settings import settings
from memex_ai.store import cosine


# ------------------------------------------------------------------ chunking

def test_chunking_packs_paragraphs_up_to_target():
    para = "word " * 100  # 500 chars; two never fit one 800-char chunk (500+500+1 > 800)
    chunks = chunk_text(f"{para}\n{para}\n{para}")
    assert len(chunks) == 3
    assert all(len(c) <= settings.chunk_target_chars * 2 for c in chunks)
    small = ("word " * 50).strip()  # 249 chars; three of these fit one 800-char chunk
    assert chunk_text(f"{small}\n{small}\n{small}") == [f"{small}\n{small}\n{small}"]


def test_chunking_splits_oversized_paragraph_on_sentence_boundary():
    sentences = ["Sentence number %d ends here." % i for i in range(60)]
    text = " ".join(sentences)  # one huge paragraph, no newlines
    chunks = chunk_text(text)
    assert len(chunks) > 1
    assert all(c.endswith(".") or c is chunks[-1] or len(c) >= settings.chunk_target_chars for c in chunks)
    # nothing lost: every sentence survives in some chunk
    joined = " ".join(chunks)
    for s in sentences:
        assert s in joined


def test_chunking_ignores_blank_lines_and_never_returns_empty_chunks():
    assert chunk_text("") == []
    assert chunk_text("\n\n  \n") == []
    chunks = chunk_text("alpha\n\n\nbeta\n\n")
    assert chunks == ["alpha\nbeta"]


# ------------------------------------------------------------------ embedder

def test_hash_embedder_is_deterministic_and_normalized():
    emb = HashEmbedder()
    a, b = asyncio.run(emb.embed(["memex keeps every note forever"] * 2))
    assert a == b
    assert len(a) == settings.embedding_dim
    assert math.isclose(math.sqrt(sum(v * v for v in a)), 1.0, rel_tol=1e-9)


def test_hash_embedder_shared_terms_raise_similarity():
    emb = HashEmbedder()
    base, similar, disjoint = asyncio.run(emb.embed([
        "docker containers package an application into portable images",
        "docker containers run the application anywhere as portable images",
        "the quantum chip experiment surprised physicists",
    ]))
    assert cosine(base, similar) > cosine(base, disjoint)


def test_tokenize_lowercases_and_strips_punctuation():
    assert tokenize("Hello, World! Foo_bar 123") == ["hello", "world", "foo", "bar", "123"]


# ------------------------------------------------------------------ cosine

def test_cosine_bounds_and_degenerate_vectors():
    assert math.isclose(cosine([1.0, 0.0], [1.0, 0.0]), 1.0)
    assert math.isclose(cosine([1.0, 0.0], [0.0, 1.0]), 0.0)
    assert math.isclose(cosine([1.0, 2.0], [-1.0, -2.0]), -1.0)
    assert cosine([0.0, 0.0], [1.0, 1.0]) == 0.0  # zero vector: no crash, no signal


# ------------------------------------------------------------------ RRF fusion

def test_hybrid_fuses_semantic_half_and_scores_rrf():
    """search-service is unreachable from tests, so hybrid returns the vector
    half only - which exercises the same RRF path (score 1/(60+rank))."""
    from httpx import ASGITransport, AsyncClient

    from memex_ai.auth import current_user
    from memex_ai.main import app
    from memex_ai.store import SqliteVectorStore
    import memex_ai.main as main_module

    test_store = SqliteVectorStore(":memory:")
    texts = [
        "Photosynthesis converts sunlight into chemical energy in plants.",
        "The mitochondria is the powerhouse of the cell.",
        "Docker packages applications into portable containers.",
    ]
    emb = HashEmbedder()
    vecs = asyncio.run(emb.embed(texts))
    for i, text in enumerate(texts):
        test_store.upsert_document(f"doc-{i}", f"Doc {i}", [text], [vecs[i]])

    async def run():
        app.dependency_overrides[current_user] = lambda: {"sub": "u", "role": "EDITOR"}
        main_module.store = test_store
        import memex_ai.rag as rag_module
        rag_module.store = test_store
        transport = ASGITransport(app=app)
        async with AsyncClient(transport=transport, base_url="http://test") as client:
            res = await client.get("/api/search/hybrid", params={"q": "photosynthesis sunlight"},
                                   headers={"Authorization": "Bearer x"})
        return res

    res = asyncio.run(run())
    app.dependency_overrides.clear()
    assert res.status_code == 200
    body = res.json()
    assert body["embedder"] == "dev-hash"
    results = body["results"]
    assert results[0]["documentId"] == "doc-0"  # the photosynthesis doc wins
    assert results[0]["score"] == 1.0 / 60      # rank 0, one list only
    assert results[0]["foundBy"] == ["semantic"]
    assert math.isclose(results[1]["score"], 1.0 / 61)
    assert all(r["score"] >= results[i + 1]["score"] for i, r in enumerate(results[:-1]))


# ------------------------------------------------------------------ dev chat

def _answer(question: str, chunks: list[dict]) -> str:
    async def collect() -> str:
        parts = []
        async for token in DevChat().stream_answer(question, chunks):
            parts.append(token)
        return "".join(parts)
    return asyncio.run(collect())


def test_dev_chat_dedupes_repeated_sentences():
    duplicate = "The mitochondria is the powerhouse of the cell."
    chunks = [
        {"text": f"{duplicate} Other cell facts here."},
        {"text": f"{duplicate} Repeated content everywhere."},
    ]
    answer = _answer("what is the powerhouse of the cell", chunks)
    assert answer.count(duplicate) == 1


def test_dev_chat_prefers_rare_term_matches():
    common = "the"
    chunks = [
        {"text": f"Photosynthesis is rare and specific. {common} {common}."},
        {"text": f"The the the the the. Generic filler sentence here."},
    ]
    answer = _answer("photosynthesis", chunks)
    first_sentence = answer.split("[1]")[0]
    assert "Photosynthesis" in first_sentence


def test_dev_chat_says_when_nothing_matches():
    answer = _answer("zzzqqq", [{"text": "completely unrelated content"}])
    assert "could not find anything" in answer


def test_dev_chat_marks_itself():
    answer = _answer("cell", [{"text": "The cell is the basic unit of life."}])
    assert answer.startswith("[dev-extractive answer] ")


# ------------------------------------------------------------------ provider registry

def test_provider_factories_cover_every_option(monkeypatch):
    from memex_ai import providers
    from memex_ai.settings import settings as s

    monkeypatch.setattr(s, "openai_api_key", "k")
    monkeypatch.setattr(s, "gemini_api_key", "k")
    monkeypatch.setattr(s, "groq_api_key", "k")

    for name in ("dev", "ollama", "openai", "gemini"):
        monkeypatch.setattr(s, "embedding_provider", name)
        assert providers.get_embedder().name == ("dev-hash" if name == "dev" else name)
    for name in ("dev", "ollama", "openai", "gemini", "groq"):
        monkeypatch.setattr(s, "chat_provider", name)
        assert providers.get_chat().name == ("dev-extractive" if name == "dev" else name)


def test_free_tier_wiring_uses_the_right_endpoints(monkeypatch):
    from memex_ai import providers
    from memex_ai.settings import settings as s

    monkeypatch.setattr(s, "chat_provider", "groq")
    chat = providers.get_chat()
    assert chat.base_url == s.groq_base_url
    assert chat.model == s.groq_chat_model

    monkeypatch.setattr(s, "embedding_provider", "gemini")
    emb = providers.get_embedder()
    assert emb.base_url == s.gemini_base_url
    assert emb.model == s.gemini_embed_model
