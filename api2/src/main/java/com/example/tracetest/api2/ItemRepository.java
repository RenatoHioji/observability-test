package com.example.tracetest.api2;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.SpanAttribute;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ItemRepository {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Item> ITEM_ROW_MAPPER = (rs, rowNum) -> new Item(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("category"),
            rs.getBigDecimal("price"),
            rs.getObject("created_at", OffsetDateTime.class)
    );

    public ItemRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @WithSpan("api2.db.findAllItems")
    public List<Item> findAll() {
        Span span = Span.current();
        span.setAttribute("app.layer", "repository");
        span.setAttribute("db.table", "items");
        span.addEvent("executing_select_all_items");

        List<Item> items = jdbcTemplate.query(
                "SELECT id, name, category, price, created_at FROM items ORDER BY id",
                ITEM_ROW_MAPPER
        );

        span.setAttribute("items.count", items.size());
        span.addEvent("db_query_completed");
        return items;
    }

    @WithSpan("api2.db.findItemById")
    public Optional<Item> findById(@SpanAttribute("item.id") Long id) {
        Span span = Span.current();
        span.setAttribute("app.layer", "repository");
        span.setAttribute("db.table", "items");
        span.addEvent("executing_select_item_by_id");

        List<Item> results = jdbcTemplate.query(
                "SELECT id, name, category, price, created_at FROM items WHERE id = ?",
                ITEM_ROW_MAPPER,
                id
        );

        Optional<Item> item = results.stream().findFirst();
        span.setAttribute("item.found", item.isPresent());
        item.ifPresent(found -> span.setAttribute("item.category", found.category()));
        span.addEvent("db_query_completed");
        return item;
    }

    @WithSpan("api2.db.insertItem")
    public Item create(
            @SpanAttribute("item.name") String name,
            @SpanAttribute("item.category") String category,
            BigDecimal price
    ) {
        Span span = Span.current();
        span.setAttribute("app.layer", "repository");
        span.setAttribute("db.table", "items");
        span.addEvent("executing_insert_item");

        Item created = jdbcTemplate.queryForObject(
                "INSERT INTO items (name, category, price) VALUES (?, ?, ?) RETURNING id, name, category, price, created_at",
                ITEM_ROW_MAPPER,
                name,
                category,
                price
        );

        if (created != null) {
            span.setAttribute("item.id", created.id());
        }
        span.addEvent("db_insert_completed");
        return created;
    }

    public record Item(Long id, String name, String category, BigDecimal price, OffsetDateTime createdAt) {
    }
}
