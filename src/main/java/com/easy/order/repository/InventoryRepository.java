package com.easy.order.repository;

import com.easy.order.entity.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByProduct_Id(Long productId);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.reservedQuantity = i.reservedQuantity + :quantity
            WHERE i.product.id = :productId AND (i.quantity - i.reservedQuantity) >= :quantity
            """)
    int reserve(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.reservedQuantity = i.reservedQuantity - :quantity
            WHERE i.product.id = :productId AND i.reservedQuantity >= :quantity
            """)
    int release(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.quantity = i.quantity - :quantity,
                i.reservedQuantity = i.reservedQuantity - :quantity
            WHERE i.product.id = :productId AND i.reservedQuantity >= :quantity
            """)
    int fulfill(@Param("productId") Long productId, @Param("quantity") int quantity);
}
