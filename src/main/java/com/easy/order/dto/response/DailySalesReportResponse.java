package com.easy.order.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySalesReportResponse(
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        LocalDate date,
        long orderCount,
        BigDecimal totalRevenue
) {
}
