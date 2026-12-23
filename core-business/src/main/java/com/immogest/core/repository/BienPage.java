package com.immogest.core.repository;

import com.immogest.core.entity.Bien;
import java.util.List;

/** Internal result; E2 and REST endpoints must receive DTOs instead of entities. */
public record BienPage(List<Bien> items, long total, int page, int pageSize) {
    public BienPage {
        items = List.copyOf(items);
    }
}
