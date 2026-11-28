package com.memex.version.versions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

/**
 * Snapshot boundary + byte-exact reconstruction across a history long enough
 * to span more than one snapshot (SNAPSHOT_EVERY = 10: snapshots at v1, v11).
 * Access decisions are document-service's job, so the client is mocked.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:version-service-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class VersionServiceTest {

    @Autowired VersionService versions;
    @Autowired DocumentVersionRepository repository;
    @MockitoBean DocumentAccessClient accessClient;

    private final UUID documentId = UUID.randomUUID();
    private final UUID authorId = UUID.randomUUID();
    private final List<String> contents = new ArrayList<>();

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        contents.clear();
        when(accessClient.access(any(), any(), any()))
                .thenReturn(new DocumentAccessClient.Access(true, true));
        for (int i = 1; i <= 12; i++) {
            StringBuilder text = new StringBuilder("intro\n");
            for (int line = 1; line <= i; line++) {
                text.append("line ").append(line).append(" of v").append(i).append('\n');
            }
            text.append("outro v").append(i);
            contents.add(text.toString());
        }
    }

    @Test
    void snapshotsOnlyAtTheBoundaryVersions() {
        for (int i = 0; i < contents.size(); i++) {
            versions.record(documentId, authorId, "EDITOR", "Author", "Doc", contents.get(i));
        }
        List<DocumentVersion> all = repository.findByDocumentIdOrderByVersionNoDesc(documentId);
        assertEquals(12, all.size());
        for (DocumentVersion v : all) {
            boolean boundary = v.getVersionNo() == 1 || v.getVersionNo() == 11;
            assertEquals(boundary, v.getSnapshot() != null,
                    "v" + v.getVersionNo() + " snapshot presence");
            assertEquals(!boundary, v.getOps() != null,
                    "v" + v.getVersionNo() + " ops presence");
        }
    }

    @Test
    void reconstructsEveryVersionExactly() {
        for (int i = 0; i < contents.size(); i++) {
            versions.record(documentId, authorId, "EDITOR", "Author", "Doc", contents.get(i));
        }
        for (int i = 0; i < contents.size(); i++) {
            assertEquals(contents.get(i), versions.reconstruct(documentId, i + 1),
                    "reconstruction of v" + (i + 1));
        }
    }

    @Test
    void opsVsPreviousMatchesTheActualChange() {
        versions.record(documentId, authorId, "EDITOR", "Author", "Doc", "a\nb\nc");
        versions.record(documentId, authorId, "EDITOR", "Author", "Doc", "a\nx\nc");
        var ops = versions.opsVsPrevious(documentId, 2);
        assertTrue(ops.stream().anyMatch(op -> op.t() == '-' && op.s().equals("b")));
        assertTrue(ops.stream().anyMatch(op -> op.t() == '+' && op.s().equals("x")));
        // v1 diffs against the empty document: all insertions
        var firstOps = versions.opsVsPrevious(documentId, 1);
        assertTrue(firstOps.stream().allMatch(op -> op.t() == '+'));
    }

    @Test
    void writeAccessIsEnforced() {
        when(accessClient.access(any(), any(), any()))
                .thenReturn(new DocumentAccessClient.Access(true, false));
        var ex = assertThrows(ResponseStatusException.class,
                () -> versions.record(documentId, authorId, "VIEWER", "Viewer", "Doc", "text"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void readAccessIsEnforcedOnListing() {
        versions.record(documentId, authorId, "EDITOR", "Author", "Doc", "text");
        when(accessClient.access(any(), any(), any()))
                .thenReturn(new DocumentAccessClient.Access(false, false));
        var ex = assertThrows(ResponseStatusException.class,
                () -> versions.list(documentId, authorId, "VIEWER"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void unknownVersionYieldsNotFound() {
        versions.record(documentId, authorId, "EDITOR", "Author", "Doc", "text");
        var ex = assertThrows(ResponseStatusException.class,
                () -> versions.getMeta(documentId, 99));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertNull(repository.findByDocumentIdOrderByVersionNoDesc(UUID.randomUUID())
                .stream().findFirst().orElse(null));
    }
}
