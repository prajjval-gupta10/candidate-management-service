package com.candidatehub.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable pagination envelope decoupled from Spring Data's internal Page serialization.
 */
@Schema(description = "Paginated API response wrapper")
public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    public static <T> PagedResponse<T> of(Page<?> pageMeta, List<T> content) {
        return new PagedResponse<>(
                List.copyOf(content),
                pageMeta.getNumber(),
                pageMeta.getSize(),
                pageMeta.getTotalElements(),
                pageMeta.getTotalPages(),
                pageMeta.isFirst(),
                pageMeta.isLast()
        );
    }
}
