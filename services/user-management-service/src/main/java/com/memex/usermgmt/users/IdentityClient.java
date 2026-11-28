package com.memex.usermgmt.users;

import com.memex.common.security.AccessTokenVerifier.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/** Calls document-service /internal/users with the shared internal token plus the acting admin. */
@Component
public class IdentityClient {

    private static final Pattern MESSAGE = Pattern.compile("\"(?:message|detail)\"\\s*:\\s*\"([^\"]*)\"");

    private final RestClient http;
    private final String token;

    public IdentityClient(@Value("${memex.document-service.url}") String baseUrl,
                          @Value("${memex.internal.token}") String token) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.token = token;
    }

    public List<Map<String, Object>> list() {
        return call(() -> http.get().uri("/internal/users").header("X-Internal-Token", token)
                .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() {}));
    }

    public Map<String, Object> changeRole(Principal actor, UUID id, String role) {
        return call(() -> http.patch().uri("/internal/users/{id}/role", id).headers(h -> actorHeaders(h, actor))
                .body(Map.of("role", role)).retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {}));
    }

    public Map<String, Object> setDisabled(Principal actor, UUID id, boolean disabled) {
        return call(() -> http.patch().uri("/internal/users/{id}/disabled", id).headers(h -> actorHeaders(h, actor))
                .body(Map.of("disabled", disabled)).retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {}));
    }

    public List<Map<String, Object>> audit(int limit) {
        return call(() -> http.get().uri("/internal/audit?limit={l}", limit).header("X-Internal-Token", token)
                .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() {}));
    }

    private void actorHeaders(org.springframework.http.HttpHeaders h, Principal actor) {
        h.set("X-Internal-Token", token);
        h.set("X-Actor-Id", actor.userId());
        h.set("X-Actor-Email", actor.email() == null ? "unknown" : actor.email());
        h.set("Content-Type", "application/json");
    }

    private <T> T call(java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            if (status.value() == 403) status = HttpStatus.BAD_GATEWAY; // our token was refused: not the caller's fault
            Matcher m = MESSAGE.matcher(e.getResponseBodyAsString());
            throw new ResponseStatusException(status, m.find() ? m.group(1) : "identity service error");
        } catch (org.springframework.web.client.ResourceAccessException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "identity service unreachable");
        }
    }
}
