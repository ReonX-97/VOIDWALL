package com.secure.gateway.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Entity representing a Gateway Route configuration
 */
public class RouteEntity {

    private String id;
    private String uri;
    private List<String> predicates = new ArrayList<>();
    private List<String> filters = new ArrayList<>();
    private int order = 0;
    private boolean enabled = true;

    public RouteEntity() {}

    public RouteEntity(String id, String uri) {
        this.id = id;
        this.uri = uri;
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }

    public List<String> getPredicates() {
        return predicates;
    }

    public void setPredicates(List<String> predicates) {
        this.predicates = predicates;
    }

    public List<String> getFilters() {
        return filters;
    }

    public void setFilters(List<String> filters) {
        this.filters = filters;
    }

    public int getOrder() {
        return order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}