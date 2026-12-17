package com.example.tracetest.api1;

import io.opentelemetry.api.trace.Span;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/items")
public class ItemController {

    private static final Logger log = LoggerFactory.getLogger(ItemController.class);
    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllItems(
            @RequestHeader(value = "X-Client-Source", required = false) String clientSourceHeader,
            @RequestHeader(value = "User-Agent", required = false) String userAgent
    ) {
        String clientSource = resolveClientSource(clientSourceHeader, userAgent);
        String traceId = currentTraceId();
        tagRootSpan(clientSource, "list_items");
        log.info("API 1 received GET /api/items (source={}) -> forwarding to API 2", clientSource);

        Map<?, ?> api2Response = itemService.listItems(clientSource);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "api1");
        response.put("clientSource", clientSource);
        response.put("traceId", traceId);
        response.put("api2Response", api2Response);

        return ResponseEntity.ok()
                .header("X-Trace-Id", traceId)
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getItemById(
            @PathVariable Long id,
            @RequestHeader(value = "X-Client-Source", required = false) String clientSourceHeader,
            @RequestHeader(value = "User-Agent", required = false) String userAgent
    ) {
        String clientSource = resolveClientSource(clientSourceHeader, userAgent);
        String traceId = currentTraceId();
        tagRootSpan(clientSource, "get_item_by_id");
        Span.current().setAttribute("item.id", id);
        log.info("API 1 received GET /api/items/{} (source={}) -> forwarding to API 2", id, clientSource);

        Map<?, ?> api2Response = itemService.getItemById(id, clientSource);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "api1");
        response.put("clientSource", clientSource);
        response.put("traceId", traceId);
        response.put("api2Response", api2Response);

        return ResponseEntity.ok()
                .header("X-Trace-Id", traceId)
                .body(response);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createItem(
            @RequestBody CreateItemRequest request,
            @RequestHeader(value = "X-Client-Source", required = false) String clientSourceHeader,
            @RequestHeader(value = "User-Agent", required = false) String userAgent
    ) {
        String clientSource = resolveClientSource(clientSourceHeader, userAgent);
        String traceId = currentTraceId();
        tagRootSpan(clientSource, "create_item");
        Span.current().setAttribute("item.category", request.category());
        log.info("API 1 received POST /api/items (name={}, source={}) -> forwarding to API 2", request.name(), clientSource);

        Map<?, ?> api2Response = itemService.createItem(request, clientSource);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "api1");
        response.put("clientSource", clientSource);
        response.put("traceId", traceId);
        response.put("api2Response", api2Response);

        return ResponseEntity.ok()
                .header("X-Trace-Id", traceId)
                .body(response);
    }

    private void tagRootSpan(String clientSource, String operation) {
        Span span = Span.current();
        span.setAttribute("client.source", clientSource);
        span.setAttribute("business.operation", operation);
    }

    private String resolveClientSource(String header, String userAgent) {
        if (header != null && !header.isBlank()) {
            return header.trim().toLowerCase();
        }
        if (userAgent != null && userAgent.toLowerCase().contains("insomnia")) {
            return "insomnia";
        }
        return "direct";
    }

    private String currentTraceId() {
        String traceId = MDC.get("trace_id");
        return traceId != null ? traceId : "no-active-trace";
    }

    public record CreateItemRequest(String name, String category, BigDecimal price) {
    }
}
