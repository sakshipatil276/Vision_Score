package com.bacl.selfie_score.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "trustingsocial.api")
public class TrustingSocialConfig {
    private String endpoint;
    
    @ToString.Exclude
    private String accessKeyId;
    
    @ToString.Exclude
    private String accessKeySecret;
}
