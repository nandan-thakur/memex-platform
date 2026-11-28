package com.memex.version.versions;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents/{documentId}/versions")
public class VersionController {

    private final VersionService service;
    private final DiffEngine diffEngine;

    public VersionController(VersionService service, DiffEngine diffEngine) {
        this.service = service;
        this.diffEngine = diffEngine;
    }

    public record RecordPayload(@NotBlank String title, String contentText, @NotBlank String authorName) {}

    public record VersionSummary(int versionNo, String title, String authorName, Instant createdAt,
                                 boolean snapshot, int added, int removed) {}

    public record VersionDetail(int versionNo, String title, String authorName, Instant createdAt,
                                String contentText, List<DiffEngine.Op> opsVsPrevious) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VersionSummary record(@PathVariable UUID documentId, @RequestBody RecordPayload payload,
                                 Authentication auth) {
        DocumentVersion v = service.record(documentId, userId(auth), role(auth),
                payload.authorName(), payload.title(),
                payload.contentText() == null ? "" : payload.contentText());
        return summary(v);
    }

    @GetMapping
    public List<VersionSummary> list(@PathVariable UUID documentId, Authentication auth) {
        service.requireReadable(documentId, userId(auth), role(auth));
        return service.list(documentId, userId(auth), role(auth)).stream().map(this::summary).toList();
    }

    @GetMapping("/{versionNo}")
    public VersionDetail detail(@PathVariable UUID documentId, @PathVariable int versionNo, Authentication auth) {
        service.requireReadable(documentId, userId(auth), role(auth));
        DocumentVersion meta = service.getMeta(documentId, versionNo);
        String content = service.reconstruct(documentId, versionNo);
        return new VersionDetail(meta.getVersionNo(), meta.getTitle(), meta.getAuthorName(), meta.getCreatedAt(),
                content, service.opsVsPrevious(documentId, versionNo));
    }

    private VersionSummary summary(DocumentVersion v) {
        int added = 0, removed = 0;
        if (v.getOps() != null) {
            for (DiffEngine.Op op : diffEngine.fromJson(v.getOps())) {
                if (op.t() == '+') added++;
                if (op.t() == '-') removed++;
            }
        }
        return new VersionSummary(v.getVersionNo(), v.getTitle(), v.getAuthorName(), v.getCreatedAt(),
                v.getSnapshot() != null, added, removed);
    }

    private static UUID userId(Authentication auth) {
        return UUID.fromString(auth.getName());
    }

    private static String role(Authentication auth) {
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_")).map(a -> a.substring(5)).findFirst().orElse("VIEWER");
    }
}
