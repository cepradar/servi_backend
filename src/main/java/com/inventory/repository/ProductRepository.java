package com.inventory.repository;

import com.inventory.model.CategoryProduct;
import com.inventory.model.Product;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, String> {
    List<Product> findByCategory(CategoryProduct category);
    boolean existsByImagePathAndIdNot(String imagePath, String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    java.util.Optional<Product> findByIdForUpdate(@Param("id") String id);

    @Query("""
            select p.id as id,
                   p.name as name,
                   p.description as description,
                   p.price as price,
                   c.id as categoryId,
                   c.name as categoryName,
                   a.id as applianceTypeId,
                   a.nombre as applianceTypeName,
                   p.imagePath as imagePath
            from Product p
            join p.category c
            left join p.categoriaElectrodomestico a
            where p.activo = true
              and (:search = ''
                   or lower(coalesce(p.name, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(p.description, '')) like lower(concat('%', :search, '%')))
              and (:categoryId is null or c.id = :categoryId)
              and (:applianceTypeId is null or a.id = :applianceTypeId)
            """)
    Page<PublicProductProjection> findPublicProducts(
            @Param("search") String search,
            @Param("categoryId") String categoryId,
            @Param("applianceTypeId") Long applianceTypeId,
            Pageable pageable);

    @Query("""
            select p.id as id,
                   p.name as name,
                   p.description as description,
                   p.price as price,
                   c.id as categoryId,
                   c.name as categoryName,
                   a.id as applianceTypeId,
                   a.nombre as applianceTypeName,
                   p.imagePath as imagePath
            from Product p
            join p.category c
            left join p.categoriaElectrodomestico a
            where p.activo = true and p.id = :id
            """)
    java.util.Optional<PublicProductProjection> findPublicProductById(@Param("id") String id);

    @Query("""
            select c from CategoryProduct c
            where c.name is not null
                          and exists (
                                  select p.id from Product p
                                  where p.category = c and p.activo = true
                          )
            order by c.name
            """)
    List<CategoryProduct> findCategoriesWithActiveProducts();

    @Query("""
            select a from CategoriaElectrodomestico a
            where a.activo = true
                          and exists (
                                  select p.id from Product p
                                  where p.categoriaElectrodomestico = a and p.activo = true
                          )
            order by a.nombre
            """)
    List<com.inventory.model.CategoriaElectrodomestico> findApplianceTypesWithActiveProducts();
}