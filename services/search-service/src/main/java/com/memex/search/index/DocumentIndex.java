package com.memex.search.index;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.Term;
import org.apache.lucene.queryparser.classic.ParseException;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BoostQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.SearcherManager;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.search.uhighlight.Passage;
import org.apache.lucene.search.uhighlight.PassageFormatter;
import org.apache.lucene.search.uhighlight.UnifiedHighlighter;
import org.apache.lucene.store.FSDirectory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The inverted index. Local dev runs embedded Lucene; the EnglishAnalyzer
 * tokenizes and stems, BM25 ranks, and title matches weigh triple.
 * Everything the OpenSearch backend must also do is expressed in this class's
 * API, which keeps the prod swap a same-interface change.
 */
@Component
public class DocumentIndex {

    public record IndexDoc(UUID documentId, String title, String contentText,
                           String spaceName, String ownerName, Instant updatedAt) {}

    public record SearchHit(UUID documentId, String title, String titleHighlight, String snippet,
                            String spaceName, String ownerName, Instant updatedAt, float score) {}

    /** Escapes the text and marks matches: highlighted output is safe to render as HTML. */
    static final class EscapingMarkFormatter extends PassageFormatter {
        @Override
        public String format(Passage[] passages, String content) {
            StringBuilder sb = new StringBuilder();
            for (Passage p : passages) {
                int start = Math.max(0, p.getStartOffset());
                int end = Math.min(p.getEndOffset(), content.length());
                int pos = start;
                for (int i = 0; i < p.getNumMatches(); i++) {
                    int ms = p.getMatchStarts()[i];
                    int me = p.getMatchEnds()[i];
                    if (ms < start || me > end || ms < pos) continue;
                    sb.append(escape(content, pos, ms)).append("<mark>")
                      .append(escape(content, ms, me)).append("</mark>");
                    pos = me;
                }
                sb.append(escape(content, pos, end)).append(" … ");
            }
            return sb.toString().trim();
        }

        private static String escape(String s, int a, int b) {
            return s.substring(a, Math.min(b, s.length()))
                    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }

    private final Analyzer analyzer;
    private final IndexWriter writer;
    private final SearcherManager searcherManager;

    public DocumentIndex(@Value("${memex.index.dir}") String dir) throws IOException {
        this.analyzer = new EnglishAnalyzer();
        IndexWriterConfig config = new IndexWriterConfig(analyzer)
                .setOpenMode(IndexWriterConfig.OpenMode.CREATE_OR_APPEND);
        this.writer = new IndexWriter(FSDirectory.open(Path.of(dir)), config);
        this.searcherManager = new SearcherManager(writer, null);
    }

    public synchronized void upsert(IndexDoc doc) throws IOException {
        Document d = new Document();
        d.add(new StringField("id", doc.documentId().toString(), Field.Store.YES));
        d.add(new TextField("title", doc.title() == null ? "" : doc.title(), Field.Store.YES));
        d.add(new TextField("content", doc.contentText() == null ? "" : doc.contentText(), Field.Store.YES));
        d.add(new StringField("space", doc.spaceName() == null ? "" : doc.spaceName(), Field.Store.YES));
        d.add(new StringField("owner", doc.ownerName() == null ? "" : doc.ownerName(), Field.Store.YES));
        d.add(new StoredField("updatedAt", doc.updatedAt() == null ? 0L : doc.updatedAt().toEpochMilli()));
        writer.updateDocument(new Term("id", doc.documentId().toString()), d);
        writer.commit();
        searcherManager.maybeRefresh();
    }

    public synchronized void delete(UUID documentId) throws IOException {
        writer.deleteDocuments(new Term("id", documentId.toString()));
        writer.commit();
        searcherManager.maybeRefresh();
    }

    public List<SearchHit> search(String q, String space, String owner, int limit) throws IOException {
        Query text = textQuery(q);
        BooleanQuery.Builder b = new BooleanQuery.Builder().add(text, BooleanClause.Occur.MUST);
        if (space != null && !space.isBlank()) {
            b.add(new TermQuery(new Term("space", space)), BooleanClause.Occur.FILTER);
        }
        if (owner != null && !owner.isBlank()) {
            b.add(new TermQuery(new Term("owner", owner)), BooleanClause.Occur.FILTER);
        }
        IndexSearcher searcher = searcherManager.acquire();
        try {
            TopDocs top = searcher.search(b.build(), limit);
            UnifiedHighlighter highlighter = new UnifiedHighlighter(searcher, analyzer);
            highlighter.setFormatter(new EscapingMarkFormatter());
            String[] contentSnippets = highlighter.highlight("content", text, top, 2);
            String[] titleSnippets = highlighter.highlight("title", text, top, 1);
            List<SearchHit> hits = new ArrayList<>();
            var storedFields = searcher.storedFields();
            for (int i = 0; i < top.scoreDocs.length; i++) {
                ScoreDoc sd = top.scoreDocs[i];
                Document d = storedFields.document(sd.doc);
                hits.add(new SearchHit(
                        UUID.fromString(d.get("id")),
                        d.get("title"),
                        titleSnippets[i] == null || titleSnippets[i].isBlank() ? escapePlain(d.get("title")) : titleSnippets[i],
                        contentSnippets[i] == null ? "" : contentSnippets[i],
                        emptyToNull(d.get("space")),
                        d.get("owner"),
                        Instant.ofEpochMilli(d.getField("updatedAt") == null ? 0L : d.getField("updatedAt").numericValue().longValue()),
                        sd.score));
            }
            return hits;
        } finally {
            searcherManager.release(searcher);
        }
    }

    /** Title weighs triple: a phrase in the title is a stronger signal than in the body. */
    private Query textQuery(String q) {
        String safe = escapeQuery(q);
        return new BooleanQuery.Builder()
                .add(new BoostQuery(parse("title", safe), 3.0f), BooleanClause.Occur.SHOULD)
                .add(parse("content", safe), BooleanClause.Occur.SHOULD)
                .build();
    }

    private Query parse(String field, String safeQuery) {
        try {
            return new QueryParser(field, analyzer).parse(safeQuery);
        } catch (ParseException e) {
            return new TermQuery(new Term(field, safeQuery.toLowerCase()));
        }
    }

    private static String escapeQuery(String q) {
        return QueryParser.escape(q.trim());
    }

    private static String escapePlain(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    @PreDestroy
    public void close() throws IOException {
        searcherManager.close();
        writer.close();
        analyzer.close();
    }
}
