package com.memex.document.docs;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }

    public record DocumentPayload(
            @NotBlank @Size(max = 200) String title,
            @NotBlank String contentJson,
            String contentText,
            UUID spaceId) {}

    public record UpdatePayload(
            long version,
            // Blank is fine: untitled documents stay saveable; the UI renders them as "Untitled".
            @Size(max = 200) String title,
            @NotBlank String contentJson,
            String contentText,
            UUID spaceId) {}

    public record SpacePayload(@NotBlank @Size(max = 80) String name) {}

    public record DocumentView(UUID id, String title, String contentJson, String contentText,
                               UUID spaceId, String ownerName, UUID ownerId,
                               long version, Instant createdAt, Instant updatedAt) {
        static DocumentView of(Document d) {
            return new DocumentView(d.getId(), d.getTitle(), d.getContentJson(), d.getContentText(),
                    d.getSpace() == null ? null : d.getSpace().getId(),
                    d.getOwner().getDisplayName(), d.getOwner().getId(),
                    d.getVersion(), d.getCreatedAt(), d.getUpdatedAt());
        }
    }

    public record SpaceView(UUID id, String name, String ownerName, Instant createdAt) {
        static SpaceView of(Space s) {
            return new SpaceView(s.getId(), s.getName(), s.getOwner().getDisplayName(), s.getCreatedAt());
        }
    }

    @GetMapping("/api/documents")
    public List<DocumentView> list(@RequestParam(required = false) UUID spaceId) {
        return service.list(spaceId).stream().map(DocumentView::of).toList();
    }

    @GetMapping("/api/documents/{id}")
    public DocumentView get(@PathVariable UUID id) {
        return DocumentView.of(service.get(id));
    }

    @PostMapping("/api/documents")
    public ResponseEntity<DocumentView> create(@Valid @RequestBody DocumentPayload payload, Authentication auth) {
        Document doc = service.create(currentUserId(auth), payload.title(), payload.contentJson(),
                payload.contentText() == null ? "" : payload.contentText(), payload.spaceId());
        return ResponseEntity.status(HttpStatus.CREATED).body(DocumentView.of(doc));
    }

    @PutMapping("/api/documents/{id}")
    public DocumentView update(@PathVariable UUID id, @Valid @RequestBody UpdatePayload payload, Authentication auth) {
        Document doc = service.update(currentUserId(auth), id, payload.version(), payload.title(),
                payload.contentJson(), payload.contentText() == null ? "" : payload.contentText(), payload.spaceId());
        return DocumentView.of(doc);
    }

    @DeleteMapping("/api/documents/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication auth) {
        service.delete(currentUserId(auth), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/spaces")
    public List<SpaceView> listSpaces() {
        return service.listSpaces().stream().map(SpaceView::of).toList();
    }

    @PostMapping("/api/spaces")
    public ResponseEntity<SpaceView> createSpace(@Valid @RequestBody SpacePayload payload, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SpaceView.of(service.createSpace(currentUserId(auth), payload.name())));
    }

    private com.memex.document.auth.User currentUserId(Authentication auth) {
        return service.currentUser(UUID.fromString(auth.getName()));
    }
}
