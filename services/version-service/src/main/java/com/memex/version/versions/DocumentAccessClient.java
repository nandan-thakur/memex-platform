package com.memex.version.versions;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/**
 * Access decisions live with the data: version-service asks document-service
 * whether this user may read or write the document. The internal endpoint is
 * authenticated with a shared token, never with a user JWT.
 */
@Component
public class DocumentAccessClient {

    public record Access(boolean canRead, boolean canWrite) {}

    private final RestClient client;
    private final String internalToken;

    public DocumentAccessClient(
            @Value("${memex.document-service.base-url}") String baseUrl,
            @Value("${memex.internal.token}") String internalToken) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
        this.internalToken = internalToken;
    }

    public Access access(UUID documentId, UUID userId, String role) {
        try {
            return client.get()
                    .uri("/internal/documents/{id}/access?userId={userId}&role={role}", documentId, userId, role)
                    .header("X-Internal-Token", internalToken)
                    .retrieve()
                    .onStatus(s -> s.value() == 404, (req, res) -> {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "document not found");
                    })
                    .body(Access.class);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "document-service unavailable, cannot check access");
        }
    }
}
