package com.memex.document.docs;

import com.memex.document.auth.Role;
import com.memex.document.outbox.OutboxEvent;
import com.memex.document.outbox.OutboxEventRepository;
import com.memex.document.auth.User;
import com.memex.document.auth.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Access rules, applied here rather than only in annotations:
 * - VIEWER: read everything, write nothing
 * - EDITOR: read everything, create, and modify/delete what they own
 * - ADMIN: everything
 */
@Service
public class DocumentService {

    private final DocumentRepository documents;
    private final SpaceRepository spaces;
    private final UserRepository users;
    private final OutboxEventRepository outbox;

    public DocumentService(DocumentRepository documents, SpaceRepository spaces, UserRepository users,
                           OutboxEventRepository outbox) {
        this.documents = documents;
        this.spaces = spaces;
        this.users = users;
        this.outbox = outbox;
    }

    public User currentUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user gone"));
    }

    @Transactional(readOnly = true)
    public List<Document> list(UUID spaceId) {
        return spaceId == null ? documents.findAllByOrderByUpdatedAtDesc()
                : documents.findBySpaceIdOrderByUpdatedAtDesc(spaceId);
    }

    @Transactional(readOnly = true)
    public Document get(UUID id) {
        return documents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "document not found"));
    }

    @Transactional
    public Document create(User actor, String title, String contentJson, String contentText, UUID spaceId) {
        requireWriter(actor);
        Space space = spaceId == null ? null : spaces.findById(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "space not found"));
        Document saved = documents.save(new Document(title, contentJson, contentText, space, actor));
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, saved.getId()));
        return saved;
    }

    @Transactional
    public Document update(User actor, UUID id, long expectedVersion,
                           String title, String contentJson, String contentText, UUID spaceId) {
        requireWriter(actor);
        Document doc = get(id);
        requireOwnerOrAdmin(actor, doc);
        if (doc.getVersion() != expectedVersion) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "document was changed by someone else; reload and reapply your edits");
        }
        Space space = spaceId == null ? null : spaces.findById(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "space not found"));
        doc.update(title, contentJson, contentText, space);
        Document saved = documents.save(doc);
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, saved.getId()));
        return saved;
    }

    @Transactional
    public void delete(User actor, UUID id) {
        requireWriter(actor);
        Document doc = get(id);
        requireOwnerOrAdmin(actor, doc);
        documents.delete(doc);
        outbox.save(new OutboxEvent(OutboxEvent.DOC_DELETE, doc.getId()));
    }

    @Transactional(readOnly = true)
    public List<Space> listSpaces() {
        return spaces.findAllByOrderByCreatedAtAsc();
    }

    @Transactional
    public Space createSpace(User actor, String name) {
        requireWriter(actor);
        return spaces.save(new Space(name, actor));
    }

    private void requireWriter(User actor) {
        if (actor.getRole() == Role.VIEWER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "viewers cannot modify content");
        }
    }

    private void requireOwnerOrAdmin(User actor, Document doc) {
        if (actor.getRole() != Role.ADMIN && !doc.getOwner().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not your document");
        }
    }
}
