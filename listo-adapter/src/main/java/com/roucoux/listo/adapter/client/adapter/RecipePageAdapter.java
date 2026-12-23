package com.roucoux.listo.adapter.client.adapter;

import com.roucoux.listo.domain.exception.business.PageUnreachableException;
import com.roucoux.listo.domain.exception.business.PageWithoutRecipeException;
import com.roucoux.listo.domain.model.ScrapedRecipe;
import com.roucoux.listo.domain.port.out.RecipePagePort;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public class RecipePageAdapter implements RecipePagePort {

    private static final int MAX_ADDRESS = 2000;

    private final PageFetcher pages;
    private final RecipeMarkup markup;
    private final Semaphore places;
    private final Duration patience;

    public RecipePageAdapter(PageFetcher pages, RecipeMarkup markup, int atOnce, Duration patience) {
        this.places = new Semaphore(atOnce);
        this.patience = patience;
        this.pages = pages;
        this.markup = markup;
    }

    @Override
    public ScrapedRecipe read(String url) {
        enter();
        try {
            return scraped(url);
        } finally {
            places.release();
        }
    }

    private void enter() {
        try {
            if (!places.tryAcquire(patience.toNanos(), TimeUnit.NANOSECONDS)) {
                throw new PageUnreachableException();
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new PageUnreachableException();
        }
    }

    private ScrapedRecipe scraped(String url) {
        PageFetcher.Page page = fetched(url);
        RecipeMarkup.Content content =
                markup.read(page.html(), page.deadline()).orElseThrow(PageWithoutRecipeException::new);
        return new ScrapedRecipe(
                content.name(),
                content.servings(),
                content.minutes(),
                site(page.address()),
                source(page.address(), url.strip()),
                content.ingredients(),
                content.steps());
    }

    private PageFetcher.Page fetched(String url) {
        try {
            return pages.fetch(url);
        } catch (IOException | RuntimeException refused) {
            throw new PageUnreachableException();
        }
    }

    private static String site(URI address) {
        String host = address.getHost().toLowerCase(Locale.ROOT);
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    private static String source(URI address, String asked) {
        String reached = address.toASCIIString();
        int fragment = reached.indexOf('#');
        String source = fragment < 0 ? reached : reached.substring(0, fragment);
        return source.length() > MAX_ADDRESS ? asked : source;
    }
}
