package com.easy.order.service.impl;

import com.easy.order.dto.response.DailySalesReportResponse;
import com.easy.order.repository.OrderRepository;
import com.easy.order.service.AdminReportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Service
public class AdminReportServiceImpl implements AdminReportService {

    private final OrderRepository orderRepository;

    public AdminReportServiceImpl(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DailySalesReportResponse dailySales(LocalDate date) {
        Instant start = date.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        BigDecimal revenue = orderRepository.sumRevenueBetween(start, end);
        long count = orderRepository.countPaidOrdersBetween(start, end);

        return new DailySalesReportResponse(date, count, revenue);
    }
}
