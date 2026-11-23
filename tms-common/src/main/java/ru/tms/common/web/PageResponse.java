package ru.tms.common.web;

import org.springframework.data.domain.Page;

import java.io.Serializable;
import java.util.List;
import java.util.function.Function;

/** Страница результатов в ответе API (параметры page и size). */
public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages)
        implements Serializable {

    public static <E, D> PageResponse<D> of(Page<E> page, Function<E, D> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
