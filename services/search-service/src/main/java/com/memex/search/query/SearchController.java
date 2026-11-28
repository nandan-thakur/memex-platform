package com.memex.search.query;

import com.memex.search.index.DocumentIndex;
import java.io.IOException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final DocumentIndex index;

    public SearchController(DocumentIndex index) {
        this.index = index;
    }

    @GetMapping
    public List<DocumentIndex.SearchHit> search(@RequestParam String q,
                                                @RequestParam(required = false) String space,
                                                @RequestParam(required = false) String owner,
                                                @RequestParam(defaultValue = "20") int limit) throws IOException {
        if (q == null || q.isBlank()) return List.of();
        return index.search(q, space, owner, Math.min(limit, 50));
    }
}
