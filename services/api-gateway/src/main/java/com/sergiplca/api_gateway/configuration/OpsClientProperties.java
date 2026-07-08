package com.sergiplca.api_gateway.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@Data
@ConfigurationProperties(prefix = "app.ops-client")
public class OpsClientProperties {

    private String id;

    private String secret;

    private String scope;

    private Long expiration;
}
