package com.incubyte.ticketbooking.repository;

import com.incubyte.ticketbooking.entity.Event;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class EventSpecifications {

    private EventSpecifications() {
    }

    public static Specification<Event> filterUpcomingEvents(
            LocalDateTime now,
            String name,
            String venue,
            String category,
            LocalDateTime startDate,
            LocalDateTime endDate,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.greaterThan(root.get("eventDateTime"), now));

            addContainsPredicate(predicates, cb, root.get("name"), name);
            addContainsPredicate(predicates, cb, root.get("venue"), venue);
            addContainsPredicate(predicates, cb, root.get("category"), category);

            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("eventDateTime"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("eventDateTime"), endDate));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("ticketPrice"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("ticketPrice"), maxPrice));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addContainsPredicate(
            List<Predicate> predicates,
            CriteriaBuilder cb,
            Path<String> field,
            String value
    ) {
        if (value != null && !value.isBlank()) {
            String pattern = "%" + value.trim().toLowerCase() + "%";
            predicates.add(cb.like(cb.lower(field), pattern));
        }
    }
}
