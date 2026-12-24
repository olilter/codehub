package com.codehub.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "codehub")
public class CodeHubProperties {
    private String repoRoot;
    private Jwt jwt = new Jwt();

    @Data
    public static class Jwt {
        private String secret;
        private int expireHours = 72;
    }
}