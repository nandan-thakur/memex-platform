package com.memex.document.config;

import com.memex.common.analytics.AnalyticsClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnalyticsConfig {

    /** Disabled (no-op) unless MEMEX_ANALYTICS_URL points at admin-dashboard-service. */
    @Bean
    AnalyticsClient analyticsClient(@Value("${memex.analytics.url:}") String url,
                                    @Value("${memex.internal.token}") String token) {
        return new AnalyticsClient(url, token, "document-service");
    }
}
