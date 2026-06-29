package com.easy.order.service;

import com.easy.order.dto.response.DailySalesReportResponse;

import java.time.LocalDate;

public interface AdminReportService {

    DailySalesReportResponse dailySales(LocalDate date);
}
