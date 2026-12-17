package com.example.tracetest.api1;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.SpanAttribute;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class ItemService {

    private final RestClient api2RestClient;

    public ItemService(RestClient api2RestClient) {
        this.api2RestClient = api2RestClient;
    }

    @WithSpan("api1.listItems")
    public Map<?, ?> listItems(@SpanAttribute("client.source") String clientSource) {
        Span span = Span.current();
        span.setAttribute("app.layer", "service");
        span.setAttribute("downstream.service", "api2");
        span.addEvent("calling_api2_list_items");

        Map<?, ?> response = api2RestClient.get()
                .uri("/internal/items")
                .header("X-Client-Source", clientSource)
                .retrieve()
                .body(Map.class);

        if (response != null && response.get("count") instanceof Number count) {
            span.setAttribute("items.count", count.longValue());
        }
        span.addEvent("api2_response_received");
        return response;
    }

    @WithSpan("api1.getItemById")
    public Map<?, ?> getItemById(
            @SpanAttribute("item.id") Long id,
            @SpanAttribute("client.source") String clientSource
    ) {
        Span span = Span.current();
        span.setAttribute("app.layer", "service");
        span.setAttribute("downstream.service", "api2");
        span.addEvent("calling_api2_get_item");

        Map<?, ?> response = api2RestClient.get()
                .uri("/internal/items/{id}", id)
                .header("X-Client-Source", clientSource)
                .retrieve()
                .body(Map.class);

        span.addEvent("api2_response_received");
        return response;
    }

    @WithSpan("api1.createItem")
    public Map<?, ?> createItem(
            ItemController.CreateItemRequest request,
            @SpanAttribute("client.source") String clientSource
    ) {
        Span span = Span.current();
        span.setAttribute("app.layer", "service");
        span.setAttribute("downstream.service", "api2");
        span.setAttribute("item.name", request.name());
        span.setAttribute("item.category", request.category());
        span.addEvent("calling_api2_create_item");

        Map<?, ?> response = api2RestClient.post()
                .uri("/internal/items")
                .header("X-Client-Source", clientSource)
                .body(request)
                .retrieve()
                .body(Map.class);

        span.addEvent("api2_response_received");
        return response;
    }
}
