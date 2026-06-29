package com.easy.order.repository;

import com.easy.order.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySku(String sku);

    Optional<Product> findBySku(String sku);

    @Query(
            value = """
                    SELECT p FROM Product p
                    LEFT JOIN FETCH p.inventory
                    WHERE (:category IS NULL OR p.category = :category)
                    """,
            countQuery = """
                    SELECT COUNT(p) FROM Product p
                    WHERE (:category IS NULL OR p.category = :category)
                    """
    )
    Page<Product> findAllWithInventory(@Param("category") String category, Pageable pageable);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.inventory WHERE p.id = :id")
    Optional<Product> findByIdWithInventory(@Param("id") Long id);

    @Query("""
            SELECT p FROM Product p
            JOIN FETCH p.inventory i
            WHERE p.active = true AND (i.quantity - i.reservedQuantity) <= :threshold
            ORDER BY (i.quantity - i.reservedQuantity) ASC
            """)
    List<Product> findLowStock(@Param("threshold") int threshold);
}
