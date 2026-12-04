package io.github.dizuker.medrezeptetofhir;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties
public record ConfigProperties(String appVersion) {}
