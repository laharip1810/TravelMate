package com.travelmate.dto;

import org.springframework.data.domain.Page;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

public final class CommonDtos {
    private CommonDtos() {
    }

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages,
                                  boolean last) {
        public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
            return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(),
                    page.getSize(), page.getTotalElements(), page.getTotalPages(), page.isLast());
        }
    }

    public record MessageResponse(String message) {
    }

    public record NameCount(String name, long count) implements Serializable {
    }

    public record CurrencyAmount(String currency, BigDecimal amount) {
    }
}
