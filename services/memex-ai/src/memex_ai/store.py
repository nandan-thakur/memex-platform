"""Vector store. Dev uses sqlite + cosine in Python (tiny corpora); prod swaps
in pgvector behind the same methods (see README)."""

from __future__ import annotations

import json
import sqlite3
import threading
from pathlib import Path

from memex_ai.settings import settings

_SCHEMA = """
create table if not exists chunks (
  document_id text not null,
  chunk_no integer not null,
  title text not null,
  text text not null,
  embedding text not null,
  primary key (document_id, chunk_no)
);
create table if not exists meta (key text primary key, value text not null);
"""


def cosine(a: list[float], b: list[float]) -> float:
    dot = sum(x * y for x, y in zip(a, b))
    na = sum(x * x for x in a) ** 0.5 or 1.0
    nb = sum(x * x for x in b) ** 0.5 or 1.0
    return dot / (na * nb)


class SqliteVectorStore:
    def __init__(self, path: str | None = None) -> None:
        db = path or settings.db_path
        Path(db).parent.mkdir(parents=True, exist_ok=True)
        self._lock = threading.Lock()
        self._conn = sqlite3.connect(db, check_same_thread=False)
        with self._lock:
            self._conn.executescript(_SCHEMA)

    def upsert_document(self, document_id: str, title: str, chunks: list[str],
                        embeddings: list[list[float]]) -> None:
        with self._lock:
            self._conn.execute("delete from chunks where document_id = ?", (document_id,))
            self._conn.executemany(
                "insert into chunks (document_id, chunk_no, title, text, embedding) values (?,?,?,?,?)",
                [(document_id, i, title, text, json.dumps(vec))
                 for i, (text, vec) in enumerate(zip(chunks, embeddings))],
            )
            self._conn.commit()

    def delete_document(self, document_id: str) -> None:
        with self._lock:
            self._conn.execute("delete from chunks where document_id = ?", (document_id,))
            self._conn.commit()

    def search(self, query: list[float], k: int = 8) -> list[dict]:
        with self._lock:
            rows = self._conn.execute(
                "select document_id, chunk_no, title, text, embedding from chunks"
            ).fetchall()
        scored = [
            {"documentId": r[0], "chunkNo": r[1], "title": r[2], "text": r[3],
             "score": cosine(query, json.loads(r[4]))}
            for r in rows
        ]
        scored.sort(key=lambda c: c["score"], reverse=True)
        return scored[:k]

    def count_chunks(self) -> int:
        with self._lock:
            return self._conn.execute("select count(*) from chunks").fetchone()[0]

    def get_meta(self, key: str) -> str | None:
        with self._lock:
            row = self._conn.execute("select value from meta where key = ?", (key,)).fetchone()
        return row[0] if row else None

    def set_meta(self, key: str, value: str) -> None:
        with self._lock:
            self._conn.execute(
                "insert into meta (key, value) values (?, ?) on conflict(key) do update set value = excluded.value",
                (key, value),
            )
            self._conn.commit()


store = SqliteVectorStore()
