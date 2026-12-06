package com.inventory.dto;

import com.inventory.repository.PublicProductProjection;

import java.math.BigDecimal;

public class PublicProductDto {

    private final String id;
    private final String name;
    private final String description;
    private final BigDecimal price;
    private final String categoryId;
    private final String categoryName;
    private final Long applianceTypeId;
    private final String applianceTypeName;
    private final String imageUrl;

    public PublicProductDto(PublicProductProjection product) {
        this.id = product.getId();
        this.name = product.getName();
        this.description = product.getDescription();
        this.price = BigDecimal.valueOf(product.getPrice());
        this.categoryId = product.getCategoryId();
        this.categoryName = product.getCategoryName();
        this.applianceTypeId = product.getApplianceTypeId();
        this.applianceTypeName = product.getApplianceTypeName();
        this.imageUrl = product.getImagePath() == null
                ? null
                : "/api/public/productos/" + product.getId() + "/imagen";
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public String getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public Long getApplianceTypeId() { return applianceTypeId; }
    public String getApplianceTypeName() { return applianceTypeName; }
    public String getImageUrl() { return imageUrl; }
}
