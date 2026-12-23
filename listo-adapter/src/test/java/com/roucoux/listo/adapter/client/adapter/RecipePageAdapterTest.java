package com.roucoux.listo.adapter.client.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.PageUnreachableException;
import com.roucoux.listo.domain.exception.business.PageWithoutRecipeException;
import com.roucoux.listo.domain.model.ScrapedRecipe;
import java.io.IOException;
import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLSocketFactory;
import org.junit.jupiter.api.Test;

class RecipePageAdapterTest {

    private static final TargetRule ANYWHERE = new TargetRule() {
        @Override
        public boolean allowsPort(String scheme, int port) {
            return true;
        }

        @Override
        public boolean allows(InetAddress address) {
            return true;
        }
    };

    private final RecipePageAdapter adapter = new RecipePageAdapter(
            new PageFetcher(
                    ANYWHERE,
                    host -> new InetAddress[] {InetAddress.getByName("127.0.0.1")},
                    (SSLSocketFactory) SSLSocketFactory.getDefault(),
                    Duration.ofSeconds(1),
                    Duration.ofSeconds(2),
                    100_000),
            new RecipeMarkup(),
            2,
            Duration.ofMillis(200));

    @Test
    void readsTheRecipeOfAPage() throws IOException {
        String page = "<script type=\"application/ld+json\">{\"@type\":\"Recipe\",\"name\":\"Riz\","
                + "\"recipeYield\":2,\"totalTime\":\"PT20M\",\"recipeIngredient\":[\"200 g de riz\"],"
                + "\"recipeInstructions\":\"Cuire.\"}</script>";
        try (LocalSite site = new LocalSite((path, out) -> LocalSite.html(out, page))) {
            ScrapedRecipe recipe = adapter.read(site.url("www.Recettes.test", "/riz#avis"));

            assertThat(recipe)
                    .isEqualTo(new ScrapedRecipe(
                            "Riz",
                            2,
                            20,
                            "recettes.test",
                            site.url("www.Recettes.test", "/riz"),
                            List.of("200 g de riz"),
                            List.of("Cuire.")));
            assertThat(adapter.read(site.url("recettes.test", "/" + "a".repeat(2100) + "#x"))
                            .sourceUrl())
                    .endsWith("#x");
        }
    }

    @Test
    void saysOnlyThatThePageCannotBeReadOrHoldsNoRecipe() throws IOException {
        assertThatThrownBy(() -> adapter.read("nonsense"))
                .isInstanceOf(PageUnreachableException.class)
                .hasNoCause();
        try (LocalSite site = new LocalSite((path, out) -> LocalSite.html(out, "<p>Nothing</p>"))) {
            assertThatThrownBy(() -> adapter.read(site.url("recettes.test", "/")))
                    .isInstanceOf(PageWithoutRecipeException.class);
        }
    }

    @Test
    void readsNoMoreThanTwoPagesAtOnce() throws Exception {
        String page = "<script type=\"application/ld+json\">{\"@type\":\"Recipe\",\"name\":\"Riz\","
                + "\"recipeIngredient\":[\"riz\"]}</script>";
        CountDownLatch held = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        try (LocalSite site = new LocalSite((path, out) -> {
            if (path.equals("/slow")) {
                held.countDown();
                release.await();
            }
            LocalSite.html(out, page);
        })) {
            String slow = site.url("recettes.test", "/slow");
            var first = CompletableFuture.supplyAsync(() -> adapter.read(slow));
            var second = CompletableFuture.supplyAsync(() -> adapter.read(slow));
            assertThat(held.await(1, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> adapter.read(site.url("recettes.test", "/")))
                    .isInstanceOf(PageUnreachableException.class);

            release.countDown();
            assertThat(first.get().name()).isEqualTo("Riz");
            assertThat(second.get().name()).isEqualTo("Riz");
            assertThat(adapter.read(site.url("recettes.test", "/")).name()).isEqualTo("Riz");
        }
    }
}
