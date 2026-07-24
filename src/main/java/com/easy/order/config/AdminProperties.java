package com.easy.order.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.admin")
@Getter
@Setter
public class AdminProperties {

    /**
     * When true, ensures a bootstrap admin account exists on startup.
     */
    private boolean bootstrapEnabled = true;

    private String email = "admin@example.com";

    private String password = "password123";

    private String name = "Admin";
}
