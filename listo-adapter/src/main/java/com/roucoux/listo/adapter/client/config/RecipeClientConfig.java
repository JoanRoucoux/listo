package com.roucoux.listo.adapter.client.config;

import com.roucoux.listo.adapter.client.adapter.PageFetcher;
import com.roucoux.listo.adapter.client.adapter.PublicTargets;
import com.roucoux.listo.adapter.client.adapter.RecipeMarkup;
import com.roucoux.listo.adapter.client.adapter.RecipePageAdapter;
import com.roucoux.listo.domain.port.out.RecipePagePort;
import java.net.InetAddress;
import java.time.Duration;
import javax.net.ssl.SSLSocketFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RecipeClientConfig {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private static final Duration OVERALL_TIMEOUT = Duration.ofSeconds(10);

    private static final int MAX_BYTES = 3 * 1024 * 1024;

    private static final int PAGES_AT_ONCE = 2;

    private static final Duration PATIENCE = Duration.ofSeconds(2);

    @Bean
    RecipePagePort recipePagePort() {
        PageFetcher pages = new PageFetcher(
                new PublicTargets(),
                InetAddress::getAllByName,
                (SSLSocketFactory) SSLSocketFactory.getDefault(),
                CONNECT_TIMEOUT,
                OVERALL_TIMEOUT,
                MAX_BYTES);
        return new RecipePageAdapter(pages, new RecipeMarkup(), PAGES_AT_ONCE, PATIENCE);
    }
}
