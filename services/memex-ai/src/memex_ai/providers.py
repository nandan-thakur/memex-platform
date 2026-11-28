"""LLM and embedding providers.

The app talks to the EmbeddingProvider / ChatProvider protocols only. "dev"
implementations are deterministic and free (hashed bag-of-words vectors,
extractive answers) so the whole system runs with zero keys; "ollama" and
"openai" are the real thing, selected with MEMEX_EMBEDDING_PROVIDER /
MEMEX_CHAT_PROVIDER.
"""

from __future__ import annotations

import hashlib
import math
import re
from typing import AsyncIterator, Protocol

import httpx

from memex_ai.settings import settings

_WORD = re.compile(r"[a-z0-9]+")


def tokenize(text: str) -> list[str]:
    return _WORD.findall(text.lower())


class EmbeddingProvider(Protocol):
    name: str

    async def embed(self, texts: list[str]) -> list[list[float]]: ...


class ChatProvider(Protocol):
    name: str

    async def summarize(self, title: str, content: str) -> str: ...

    async def diff_summary(self, title: str, before: str, after: str) -> str: ...

    def stream_answer(self, question: str, chunks: list[dict]) -> AsyncIterator[str]: ...


# ---------------------------------------------------------------- dev: embeddings

class HashEmbedder:
    """Deterministic hashed bag-of-words (words + bigrams), L2-normalized.

    Lexical, not semantic: 'pod' and 'container' stay far apart. It exists so
    the chunk->embed->retrieve pipeline runs end-to-end with no keys; swap in
    Ollama or OpenAI for real semantics.
    """

    name = "dev-hash"

    async def embed(self, texts: list[str]) -> list[list[float]]:
        return [self._embed_one(t) for t in texts]

    def _embed_one(self, text: str) -> list[float]:
        vec = [0.0] * settings.embedding_dim
        tokens = tokenize(text)
        terms = tokens + [f"{a}_{b}" for a, b in zip(tokens, tokens[1:])]
        for term in terms:
            h = int.from_bytes(hashlib.md5(term.encode()).digest()[:8], "big")
            vec[h % settings.embedding_dim] += 1.0 if "_" not in term else 0.7
        norm = math.sqrt(sum(v * v for v in vec)) or 1.0
        return [v / norm for v in vec]


class OllamaEmbedder:
    name = "ollama"

    async def embed(self, texts: list[str]) -> list[list[float]]:
        async with httpx.AsyncClient(base_url=settings.ollama_base_url, timeout=60) as client:
            out = []
            for text in texts:
                res = await client.post("/api/embeddings", json={"model": settings.ollama_embed_model, "prompt": text})
                res.raise_for_status()
                out.append(res.json()["embedding"])
            return out


class OpenAICompatibleEmbedder:
    """Works against any OpenAI-compatible /embeddings endpoint (OpenAI,
    Gemini's compat layer)."""

    def __init__(self, name: str, base_url: str, api_key: str, model: str) -> None:
        self.name = name
        self.base_url = base_url
        self.api_key = api_key
        self.model = model

    async def embed(self, texts: list[str]) -> list[list[float]]:
        async with httpx.AsyncClient(base_url=self.base_url, timeout=60) as client:
            res = await client.post(
                "/embeddings",
                headers={"Authorization": f"Bearer {self.api_key}"},
                json={"model": self.model, "input": texts},
            )
            res.raise_for_status()
            return [row["embedding"] for row in res.json()["data"]]


# ---------------------------------------------------------------- dev: chat

_SENTENCE = re.compile(r"(?<=[.!?])\s+|\n+")


def _sentences(text: str) -> list[str]:
    return [s.strip() for s in _SENTENCE.split(text) if s.strip()]


class DevChat:
    """Extractive stand-in: scores sentences by query-term overlap. Every
    answer says what it is, so nobody mistakes it for a model."""

    name = "dev-extractive"

    async def summarize(self, title: str, content: str) -> str:
        sentences = _sentences(content)
        if not sentences:
            return f"[dev-extractive] '{title}' has no content yet."
        freq: dict[str, int] = {}
        for s in sentences:
            for w in set(tokenize(s)):
                freq[w] = freq.get(w, 0) + 1
        scored = sorted(
            sentences[:30],
            key=lambda s: sum(1.0 / freq.get(w, 1) for w in set(tokenize(s))),
            reverse=True,
        )[:3]
        ordered = [s for s in sentences if s in scored]
        return f"[dev-extractive summary of '{title}'] " + " ".join(ordered)

    async def diff_summary(self, title: str, before: str, after: str) -> str:
        import difflib

        old, new = before.splitlines(), after.splitlines()
        diff = list(difflib.unified_diff(old, new, lineterm=""))
        added = [l[1:] for l in diff if l.startswith("+") and not l.startswith("+++")]
        removed = [l[1:] for l in diff if l.startswith("-") and not l.startswith("---")]
        parts = [f"[dev-extractive diff summary of '{title}'] {len(added)} line(s) added, {len(removed)} removed."]
        if added:
            parts.append("Added: " + "; ".join(added[:3]))
        if removed:
            parts.append("Removed: " + "; ".join(removed[:3]))
        return " ".join(parts)

    async def stream_answer(self, question: str, chunks: list[dict]) -> AsyncIterator[str]:
        q_terms = set(tokenize(question))
        # idf-style weighting: a match on a rare query term (the actual topic)
        # beats matches on common words ("the", "was"), and position breaks ties.
        all_sentences = [s for c in chunks for s in _sentences(c["text"])]
        df: dict[str, int] = {}
        for s in all_sentences:
            for w in set(tokenize(s)):
                df[w] = df.get(w, 0) + 1
        weight = {t: 1.0 / df.get(t, 1) for t in q_terms}
        candidates: list[tuple[float, int, int, str]] = []
        for i, chunk in enumerate(chunks):
            for position, s in enumerate(_sentences(chunk["text"])):
                score = sum(weight[t] for t in q_terms & set(tokenize(s)))
                if score > 0:
                    candidates.append((score, -position, i, s))
        candidates.sort(reverse=True)
        picked: list[tuple[int, str]] = []
        seen: set[str] = set()
        for _, _, i, sentence in candidates:
            key = sentence.lower().strip()
            if key not in seen:
                seen.add(key)
                picked.append((i, sentence))
            if len(picked) == 4:
                break
        if not picked:
            yield "[dev-extractive] I could not find anything about that in the indexed documents."
            return
        yield "[dev-extractive answer] "
        for i, sentence in picked:
            yield f"{sentence} [{i + 1}] "


class OllamaChat:
    name = "ollama"

    async def summarize(self, title: str, content: str) -> str:
        prompt = f"Summarize this document in 3 sentences.\nTitle: {title}\n\n{content[:6000]}"
        return await self._complete(prompt)

    async def diff_summary(self, title: str, before: str, after: str) -> str:
        prompt = (
            f"Summarize what changed between these two versions of '{title}' in 3 bullet points."
            f"\n\nBEFORE:\n{before[:3000]}\n\nAFTER:\n{after[:3000]}"
        )
        return await self._complete(prompt)

    async def stream_answer(self, question: str, chunks: list[dict]) -> AsyncIterator[str]:
        context = "\n\n".join(f"[{i + 1}] {c['text']}" for i, c in enumerate(chunks))
        prompt = (
            "Answer using only the sources below, citing them as [1], [2], ... "
            "If the sources do not say, say so.\n\n"
            f"SOURCES:\n{context}\n\nQUESTION: {question}\nANSWER:"
        )
        async with httpx.AsyncClient(base_url=settings.ollama_base_url, timeout=120) as client:
            async with client.stream("POST", "/api/generate", json={
                "model": settings.ollama_chat_model, "prompt": prompt, "stream": True,
            }) as res:
                res.raise_for_status()
                async for line in res.aiter_lines():
                    if line:
                        import json

                        yield json.loads(line).get("response", "")

    async def _complete(self, prompt: str) -> str:
        async with httpx.AsyncClient(base_url=settings.ollama_base_url, timeout=120) as client:
            res = await client.post("/api/generate", json={
                "model": settings.ollama_chat_model, "prompt": prompt, "stream": False,
            })
            res.raise_for_status()
            return res.json()["response"]


class OpenAICompatibleChat:
    """Works against any OpenAI-compatible /chat/completions endpoint
    (OpenAI, Groq, Gemini's compat layer)."""

    def __init__(self, name: str, base_url: str, api_key: str, model: str) -> None:
        self.name = name
        self.base_url = base_url
        self.api_key = api_key
        self.model = model

    async def summarize(self, title: str, content: str) -> str:
        return await self._complete(f"Summarize this document in 3 sentences.\nTitle: {title}\n\n{content[:6000]}")

    async def diff_summary(self, title: str, before: str, after: str) -> str:
        return await self._complete(
            f"Summarize what changed between these two versions of '{title}' in 3 bullet points."
            f"\n\nBEFORE:\n{before[:3000]}\n\nAFTER:\n{after[:3000]}"
        )

    async def stream_answer(self, question: str, chunks: list[dict]) -> AsyncIterator[str]:
        import json

        context = "\n\n".join(f"[{i + 1}] {c['text']}" for i, c in enumerate(chunks))
        messages = [
            {"role": "system", "content": "Answer using only the provided sources, citing them as [1], [2], ..."},
            {"role": "user", "content": f"SOURCES:\n{context}\n\nQUESTION: {question}"},
        ]
        async with httpx.AsyncClient(base_url=self.base_url, timeout=120) as client:
            async with client.stream("POST", "/chat/completions",
                headers={"Authorization": f"Bearer {self.api_key}"},
                json={"model": self.model, "messages": messages, "stream": True},
            ) as res:
                res.raise_for_status()
                async for line in res.aiter_lines():
                    if line.startswith("data: ") and line != "data: [DONE]":
                        delta = json.loads(line[6:])["choices"][0]["delta"]
                        if delta.get("content"):
                            yield delta["content"]

    async def _complete(self, prompt: str) -> str:
        async with httpx.AsyncClient(base_url=self.base_url, timeout=120) as client:
            res = await client.post("/chat/completions",
                headers={"Authorization": f"Bearer {self.api_key}"},
                json={"model": self.model, "messages": [{"role": "user", "content": prompt}]},
            )
            res.raise_for_status()
            return res.json()["choices"][0]["message"]["content"]


def get_embedder() -> EmbeddingProvider:
    """embedding_provider: dev | ollama | openai | gemini (Groq has no embeddings API)."""
    factories = {
        "dev": lambda: HashEmbedder(),
        "ollama": lambda: OllamaEmbedder(),
        "openai": lambda: OpenAICompatibleEmbedder(
            "openai", "https://api.openai.com/v1", settings.openai_api_key, settings.openai_embed_model),
        "gemini": lambda: OpenAICompatibleEmbedder(
            "gemini", settings.gemini_base_url, settings.gemini_api_key, settings.gemini_embed_model),
    }
    return factories[settings.embedding_provider]()


def get_chat() -> ChatProvider:
    """chat_provider: dev | ollama | openai | gemini | groq."""
    factories = {
        "dev": lambda: DevChat(),
        "ollama": lambda: OllamaChat(),
        "openai": lambda: OpenAICompatibleChat(
            "openai", "https://api.openai.com/v1", settings.openai_api_key, settings.openai_chat_model),
        "gemini": lambda: OpenAICompatibleChat(
            "gemini", settings.gemini_base_url, settings.gemini_api_key, settings.gemini_chat_model),
        "groq": lambda: OpenAICompatibleChat(
            "groq", settings.groq_base_url, settings.groq_api_key, settings.groq_chat_model),
    }
    return factories[settings.chat_provider]()
