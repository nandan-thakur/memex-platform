"""The RAG pipeline as a LangGraph graph: retrieve -> grade -> (the endpoint
streams generation, since tokens belong to the HTTP response, not the graph)."""

from typing import TypedDict

from langgraph.graph import END, START, StateGraph

from memex_ai.providers import get_embedder
from memex_ai.store import store


class RagState(TypedDict, total=False):
    question: str
    chunks: list[dict]


async def retrieve(state: RagState) -> dict:
    [query_vec] = await get_embedder().embed([state["question"]])
    return {"chunks": store.search(query_vec, k=12)}


def grade(state: RagState) -> dict:
    """Keep the best chunk per document and drop weak matches."""
    best: dict[str, dict] = {}
    for chunk in state["chunks"]:
        if chunk["score"] > 0.01 and chunk["documentId"] not in best:
            best[chunk["documentId"]] = chunk
    return {"chunks": list(best.values())[:6]}


_graph = StateGraph(RagState)
_graph.add_node("retrieve", retrieve)
_graph.add_node("grade", grade)
_graph.add_edge(START, "retrieve")
_graph.add_edge("retrieve", "grade")
_graph.add_edge("grade", END)
rag_graph = _graph.compile()
