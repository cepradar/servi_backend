package com.inventory.dto;

import com.inventory.repository.PublicProductProjection;
import org.springframework.data.domain.Page;

import java.util.List;

public class PublicProductPageDto {

    private final List<PublicProductDto> content;
    private final int page;
    private final int size;
    private final int totalPages;
    private final long totalElements;

    public PublicProductPageDto(Page<PublicProductProjection> products) {
        this.content = products.getContent().stream().map(PublicProductDto::new).toList();
        this.page = products.getNumber();
        this.size = products.getSize();
        this.totalPages = products.getTotalPages();
        this.totalElements = products.getTotalElements();
    }

    public List<PublicProductDto> getContent() { return content; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public int getTotalPages() { return totalPages; }
    public long getTotalElements() { return totalElements; }
}
