package com.secure.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.secure.gateway.model.RouteEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionRepository;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Custom Route Definition Repository that loads routes from Redis
 */
@Component
public class RedisRouteDefinitionRepository implements RouteDefinitionRepository {

    private static final Logger log = LoggerFactory.getLogger(RedisRouteDefinitionRepository.class);
    private static final String ROUTE_KEY_PREFIX = "gateway:route:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisRouteDefinitionRepository(
            ReactiveStringRedisTemplate redisTemplate,
            ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Flux<RouteDefinition> getRouteDefinitions() {
        log.debug("Loading route definitions from Redis");

        String pattern = ROUTE_KEY_PREFIX + "*";

        return redisTemplate.keys(pattern)
                .flatMap(key -> redisTemplate.opsForValue().get(key)
                        .map(json -> {
                            try {
                                RouteEntity entity = objectMapper.readValue(json, RouteEntity.class);

                                // Only return enabled routes
                                if (!entity.isEnabled()) {
                                    log.debug("Skipping disabled route: {}", entity.getId());
                                    return null;
                                }

                                return convertToRouteDefinition(entity);
                            } catch (Exception e) {
                                log.error("Error parsing route from key: {}", key, e);
                                return null;
                            }
                        })
                        .filter(Objects::nonNull))
                .doOnComplete(() -> log.info("Loaded routes from Redis"))
                .doOnError(e -> log.error("Error loading routes from Redis", e));
    }

    @Override
    public Mono<Void> save(Mono<RouteDefinition> route) {
        return route.flatMap(routeDef -> {
            try {
                RouteEntity entity = convertToRouteEntity(routeDef);
                String json = objectMapper.writeValueAsString(entity);
                String key = ROUTE_KEY_PREFIX + routeDef.getId();

                return redisTemplate.opsForValue().set(key, json)
                        .doOnSuccess(success -> log.info("Route saved: {}", routeDef.getId()))
                        .then();
            } catch (Exception e) {
                log.error("Error saving route: {}", routeDef.getId(), e);
                return Mono.error(e);
            }
        });
    }

    @Override
    public Mono<Void> delete(Mono<String> routeId) {
        return routeId.flatMap(id -> {
            String key = ROUTE_KEY_PREFIX + id;
            return redisTemplate.delete(key)
                    .doOnSuccess(count -> log.info("Route deleted: {} (count: {})", id, count))
                    .then();
        });
    }

    /**
     * Convert RouteEntity to Spring Cloud Gateway RouteDefinition
     */
    private RouteDefinition convertToRouteDefinition(RouteEntity entity) {
        RouteDefinition definition = new RouteDefinition();
        definition.setId(entity.getId());
        definition.setUri(URI.create(entity.getUri()));
        definition.setOrder(entity.getOrder());

        // Convert predicates
        List<PredicateDefinition> predicates = new ArrayList<>();
        for (String pred : entity.getPredicates()) {
            PredicateDefinition predicateDefinition = new PredicateDefinition();

            // Parse predicate format: "Path=/nasa-api/**"
            String[] parts = pred.split("=", 2);
            if (parts.length == 2) {
                predicateDefinition.setName(parts[0]);
                predicateDefinition.addArg("pattern", parts[1]);
            }
            predicates.add(predicateDefinition);
        }
        definition.setPredicates(predicates);

        // Convert filters
        List<FilterDefinition> filters = new ArrayList<>();
        for (String filter : entity.getFilters()) {
            FilterDefinition filterDefinition = new FilterDefinition();

            // Parse filter format: "StripPrefix=1"
            String[] parts = filter.split("=", 2);
            if (parts.length == 2) {
                filterDefinition.setName(parts[0]);
                filterDefinition.addArg("parts", parts[1]);
            } else {
                filterDefinition.setName(filter);
            }
            filters.add(filterDefinition);
        }
        definition.setFilters(filters);

        return definition;
    }

    /**
     * Convert Spring Cloud Gateway RouteDefinition to RouteEntity
     */
    private RouteEntity convertToRouteEntity(RouteDefinition definition) {
        RouteEntity entity = new RouteEntity();
        entity.setId(definition.getId());
        entity.setUri(definition.getUri().toString());
        entity.setOrder(definition.getOrder());

        // Convert predicates
        List<String> predicates = new ArrayList<>();
        for (PredicateDefinition pred : definition.getPredicates()) {
            String predStr = pred.getName() + "=" + pred.getArgs().getOrDefault("pattern", "");
            predicates.add(predStr);
        }
        entity.setPredicates(predicates);

        // Convert filters
        List<String> filters = new ArrayList<>();
        for (FilterDefinition filt : definition.getFilters()) {
            String filtStr = filt.getName();
            if (filt.getArgs().containsKey("parts"))
                filtStr += "=" + filt.getArgs().get("parts");

            filters.add(filtStr);
        }
        entity.setFilters(filters);
        entity.setEnabled(true);

        return entity;
    }
}