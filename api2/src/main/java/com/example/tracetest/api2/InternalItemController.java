package com.example.tracetest.api2;

import io.opentelemetry.api.trace.Span;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/items")
public class InternalItemController {

    private static final Logger log = LoggerFactory.getLogger(InternalItemController.class);
    private final ItemRepository itemRepository;

    public InternalItemController(ItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllItems(
            @RequestHeader(value = "X-Client-Source", defaultValue = "unknown") String clientSource
    ) {
        String traceId = currentTraceId();
        tagServerSpan(clientSource, "list_items");
        log.info("API 2 received GET /internal/items (source={}) -> querying PostgreSQL", clientSource);

        List<ItemRepository.Item> items = itemRepository.findAll();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "api2");
        response.put("traceId", traceId);
        response.put("count", items.size());
        response.put("items", items);

        return ResponseEntity.ok()
                .header("X-Trace-Id", traceId)
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getItemById(
            @PathVariable Long id,
            @RequestHeader(value = "X-Client-Source", defaultValue = "unknown") String clientSource
    ) {
        String traceId = currentTraceId();
        tagServerSpan(clientSource, "get_item_by_id");
        Span.current().setAttribute("item.id", id);
        log.info("API 2 received GET /internal/items/{} (source={}) -> querying PostgreSQL", id, clientSource);

        ItemRepository.Item item = itemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found: " + id));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "api2");
        response.put("traceId", traceId);
        response.put("item", item);

        return ResponseEntity.ok()
                .header("X-Trace-Id", traceId)
                .body(response);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createItem(
            @RequestBody CreateItemRequest request,
            @RequestHeader(value = "X-Client-Source", defaultValue = "unknown") String clientSource
    ) {
        String traceId = currentTraceId();
        tagServerSpan(clientSource, "create_item");
        Span.current().setAttribute("item.category", request.category());
        log.info("API 2 received POST /internal/items (name={}, source={}) -> inserting into PostgreSQL", request.name(), clientSource);

        ItemRepository.Item created = itemRepository.create(
                request.name(),
                request.category(),
                request.price()
        );

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "api2");
        response.put("traceId", traceId);
        response.put("item", created);

        return ResponseEntity.ok()
                .header("X-Trace-Id", traceId)
                .body(response);
    }

    private void tagServerSpan(String clientSource, String operation) {
        Span span = Span.current();
        span.setAttribute("client.source", clientSource);
        span.setAttribute("business.operation", operation);
    }

    private String currentTraceId() {
        String traceId = MDC.get("trace_id");
        return traceId != null ? traceId : "no-active-trace";
    }

    public record CreateItemRequest(String name, String category, BigDecimal price) {
    }
}
