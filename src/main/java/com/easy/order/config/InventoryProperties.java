package com.easy.order.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.inventory")
@Getter
@Setter
public class InventoryProperties {

    private int lowStockThreshold = 10;
}
