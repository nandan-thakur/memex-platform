"""Memex AI sidecar: RAG, semantic search and summarization for the Memex knowledge hub."""

from fastapi import FastAPI

from memex_ai.settings import settings

app = FastAPI(title="memex-ai", version="0.0.1")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP", "service": "memex-ai"}


def main() -> None:
    import uvicorn

    uvicorn.run(app, host=settings.host, port=settings.port)


if __name__ == "__main__":
    main()
