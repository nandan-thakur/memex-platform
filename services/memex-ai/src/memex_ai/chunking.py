"""Paragraph-aware chunking: pack whole paragraphs into ~chunk_target_chars."""

from memex_ai.settings import settings


def chunk_text(text: str) -> list[str]:
    paragraphs = [p.strip() for p in text.split("\n") if p.strip()]
    chunks: list[str] = []
    current = ""
    for para in paragraphs:
        if current and len(current) + len(para) + 1 > settings.chunk_target_chars:
            chunks.append(current)
            current = para
        else:
            current = f"{current}\n{para}" if current else para
        while len(current) > settings.chunk_target_chars * 2:
            # A single huge paragraph still gets split, on a sentence boundary if possible.
            cut = current.rfind(". ", 0, settings.chunk_target_chars)
            cut = cut + 1 if cut > 0 else settings.chunk_target_chars
            chunks.append(current[:cut].strip())
            current = current[cut:].strip()
    if current:
        chunks.append(current)
    return chunks
