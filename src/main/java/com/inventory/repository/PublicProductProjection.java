package com.inventory.repository;

public interface PublicProductProjection {
    String getId();
    String getName();
    String getDescription();
    Double getPrice();
    String getCategoryId();
    String getCategoryName();
    Long getApplianceTypeId();
    String getApplianceTypeName();
    String getImagePath();
}
