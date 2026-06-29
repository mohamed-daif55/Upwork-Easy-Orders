package com.easy.order.repository;

import com.easy.order.entity.Order;
import com.easy.order.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @Query("SELECT o FROM Order o LEFT JOIN FETCH o.items i LEFT JOIN FETCH i.product WHERE o.id = :id")
    Optional<Order> findByIdWithItems(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    Page<Order> findByUserId(Long userId, Pageable pageable);

    Page<Order> findByUserIdAndStatus(Long userId, OrderStatus status, Pageable pageable);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o
            WHERE o.status IN (com.easy.order.entity.OrderStatus.PAID, com.easy.order.entity.OrderStatus.FULFILLED)
            AND o.updatedAt >= :start AND o.updatedAt < :end
            """)
    BigDecimal sumRevenueBetween(@Param("start") Instant start, @Param("end") Instant end);

    @Query("""
            SELECT COUNT(o) FROM Order o
            WHERE o.status IN (com.easy.order.entity.OrderStatus.PAID, com.easy.order.entity.OrderStatus.FULFILLED)
            AND o.updatedAt >= :start AND o.updatedAt < :end
            """)
    long countPaidOrdersBetween(@Param("start") Instant start, @Param("end") Instant end);
}
