package com.memex.document.internalapi;

import com.memex.document.auth.Role;
import com.memex.document.docs.DocumentRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Service-to-service endpoints. Not user-facing: callers authenticate with the
 * shared internal token, and the access rules here mirror DocumentService so
 * other services (version, search) can make the same decision without a join.
 */
@RestController
@RequestMapping("/internal")
public class InternalController {

    private final DocumentRepository documents;
    private final String internalToken;

    public InternalController(DocumentRepository documents,
                              @Value("${memex.internal.token}") String internalToken) {
        this.documents = documents;
        this.internalToken = internalToken;
    }

    public record AccessView(boolean canRead, boolean canWrite) {}

    @GetMapping("/documents/{id}/access")
    public AccessView access(@PathVariable UUID id, @RequestParam UUID userId, @RequestParam String role,
                             @RequestHeader("X-Internal-Token") String token) {
        if (!internalToken.equals(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "bad internal token");
        }
        var doc = documents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "document not found"));
        Role r = Role.valueOf(role);
        boolean canRead = true; // every signed-in role reads everything
        boolean canWrite = r != Role.VIEWER && (r == Role.ADMIN || doc.getOwner().getId().equals(userId));
        return new AccessView(canRead, canWrite);
    }
}
