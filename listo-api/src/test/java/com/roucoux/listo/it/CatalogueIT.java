package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.JsonPath;
import com.roucoux.listo.domain.model.ScrapedRecipe;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipePagePort;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@DirtiesContext
class CatalogueIT extends ApplicationSupport {

    @LocalServerPort
    int port;

    @MockitoSpyBean
    ArticleRepositoryPort articles;

    @MockitoBean
    RecipePagePort pages;

    private final List<EventStream> streams = new ArrayList<>();

    private Person alex;
    private Person sam;

    private void household() throws Exception {
        alex = founderWithHousehold("Alex");
        sam = enrol(invitationOf(alex), "Sam");
    }

    @AfterEach
    void hangUp() {
        streams.forEach(EventStream::close);
    }

    private MockHttpServletResponse edit(Person person, String article, String body) throws Exception {
        return person.browser().patch_("/articles/" + article, body);
    }

    private MockHttpServletResponse remove(Person person, String article) throws Exception {
        return person.browser().delete_("/articles/" + article);
    }

    private String created(String name) throws Exception {
        var added = alex.browser().post_("/list/items", newAddition(UUID.randomUUID(), name, "drinks", "volume", 75));
        assertThat(added.getStatus()).isEqualTo(200);
        return Browser.read(added, "$.item.articleId");
    }

    private static List<String> names(MockHttpServletResponse answer, String path) throws Exception {
        return Browser.read(answer, path);
    }

    private static String code(MockHttpServletResponse answer) throws Exception {
        return Browser.read(answer, "$.code");
    }

    private static String type(EventStream.Message message) {
        return JsonPath.read(message.data(), "$.type");
    }

    @Test
    void correctsAnArticleAndTellsTheOtherPhones() throws Exception {
        household();
        String cider = created("Kombuca");
        var recipe = alex.browser()
                .post_(
                        "/recipes",
                        "{\"name\":\"Punch\",\"servings\":4,\"labels\":[],\"steps\":[],\"ingredients\":"
                                + "[{\"articleId\":\"" + cider + "\",\"measure\":\"volume\",\"amount\":10}]}");
        assertThat(recipe.getStatus()).isEqualTo(201);
        int revision = revision(alex);
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        var edited = edit(alex, cider, "{\"name\":\"kombucha\",\"aisle\":\"grocery\"}");

        assertThat(edited.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(edited, "$.name")).isEqualTo("Kombucha");
        assertThat(Browser.<String>read(edited, "$.aisle")).isEqualTo("grocery");
        assertThat(Browser.<String>read(edited, "$.unit")).isEqualTo("volume");
        var catalogue = events.next();
        assertThat(type(catalogue)).isEqualTo("catalogue-changed");
        assertThat(catalogue.data()).doesNotContain("storeId", "listId", "revision");
        var list = events.next();
        assertThat(type(list)).isEqualTo("list-changed");
        assertThat(JsonPath.<Integer>read(list.data(), "$.revision")).isEqualTo(revision + 1);
        assertThat(type(events.next())).isEqualTo("recipes-changed");
        assertThat(names(sam.browser().get_("/list"), "$.items[*].name")).containsExactly("Kombucha");
        assertThat(names(sam.browser().get_("/recipes"), "$[0].ingredients[*].name"))
                .containsExactly("Kombucha");
    }

    @Test
    void refusesTheNameOfAnotherArticleAndTheArticlesOfOthers() throws Exception {
        household();
        String cider = created("Kombucha");

        var taken = edit(alex, cider, "{\"name\":\"LAÏT\"}");
        assertThat(taken.getStatus()).isEqualTo(422);
        assertThat(code(taken)).isEqualTo("article-exists");
        assertThat(edit(alex, cider, "{\"name\":\"Kombuchâ\"}").getStatus()).isEqualTo(200);

        UUID household = UUID.randomUUID();
        UUID foreign = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(household)
                .update();
        jdbc.sql("insert into article (id, household_id, name, folded_name, aisle, unit, usual_quantity, uses)"
                        + " values (?, ?, 'Poiré', 'poire', 'drinks', 'volume', 75, 0)")
                .params(foreign, household)
                .update();
        for (String article : List.of(foreign.toString(), UUID.randomUUID().toString())) {
            for (var answer : List.of(edit(alex, article, "{\"name\":\"Kvas\"}"), remove(alex, article))) {
                assertThat(answer.getStatus()).isEqualTo(404);
                assertThat(code(answer)).isEqualTo("article-not-found");
            }
        }
        assertThat(count("select count(*) from article where name = 'Poiré' and removed_at is null"))
                .isEqualTo(1);
    }

    @Test
    void removesAnArticleFromTheCatalogueAndNowhereElse() throws Exception {
        household();
        String cider = created("Kombucha");
        String item = itemId(alex, "Kombucha");
        take(alex, item, true);
        alex.browser().post_("/list/completion", completion(listId(alex)));
        assertThat(add(alex, "Lait", 1).getStatus()).isEqualTo(200);
        assertThat(alex.browser()
                        .post_("/list/items", addition(UUID.randomUUID(), cider, 75))
                        .getStatus())
                .isEqualTo(200);
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        assertThat(remove(alex, cider).getStatus()).isEqualTo(204);
        assertThat(remove(sam, cider).getStatus()).isEqualTo(204);

        assertThat(type(events.next())).isEqualTo("catalogue-changed");
        assertThat(edit(alex, cider, "{\"name\":\"Kvas\"}").getStatus()).isEqualTo(404);
        assertThat(names(alex.browser().get_("/articles"), "$[*].name")).doesNotContain("Kombucha");
        assertThat(names(alex.browser().get_("/list"), "$.items[*].name")).containsExactly("Lait", "Kombucha");
        assertThat(names(alex.browser().get_("/lists"), "$[0].items[*].name")).containsExactly("Kombucha");
        String again = itemId(alex, "Kombucha");
        assertThat(alex.browser()
                        .patch_("/list/items/" + again, "{\"quantity\":150}")
                        .getStatus())
                .isEqualTo(200);
        assertThat(take(alex, again, true).getStatus()).isEqualTo(200);
        assertThat(take(alex, again, false).getStatus()).isEqualTo(200);
        assertThat(count("select count(*) from article where name = 'Kombucha' and removed_at is not null"))
                .isEqualTo(1);
    }

    @Test
    void neitherSuggestsNorRecognisesARemovedArticle() throws Exception {
        household();
        String cider = created("Kombucha");
        for (int shopping = 0; shopping < 2; shopping++) {
            if (shopping > 0) {
                alex.browser().post_("/list/items", addition(UUID.randomUUID(), cider, 75));
            }
            take(alex, itemId(alex, "Kombucha"), true);
            alex.browser().post_("/list/completion", completion(listId(alex)));
        }
        assertThat(names(alex.browser().get_("/articles/usual"), "$[*].name")).containsExactly("Kombucha");
        when(pages.read(anyString()))
                .thenReturn(new ScrapedRecipe(
                        "Punch", 4, 5, "example.org", "https://example.org/punch", List.of("Kombucha"), List.of()));

        remove(alex, cider);

        assertThat(names(alex.browser().get_("/articles/usual"), "$[*].name")).isEmpty();
        var imported = alex.browser().post_("/recipes/imports", "{\"url\":\"https://example.org/punch\"}");
        assertThat(imported.getStatus()).isEqualTo(200);
        assertThat(names(imported, "$.ingredients[*].articleId")).isEmpty();
    }

    @Test
    void bringsARemovedArticleBackWithItsUnitAndCreatesAnotherOneOtherwise() throws Exception {
        household();
        String cider = created("Kombucha");
        remove(alex, cider);

        var back = alex.browser()
                .post_("/list/items", newAddition(UUID.randomUUID(), "kombuchâ", "grocery", "volume", 75));
        assertThat(Browser.<String>read(back, "$.item.articleId")).isEqualTo(cider);
        assertThat(Browser.<String>read(back, "$.item.name")).isEqualTo("Kombuchâ");
        assertThat(Browser.<String>read(back, "$.item.aisle")).isEqualTo("grocery");
        assertThat(names(alex.browser().get_("/articles"), "$[*].name")).contains("Kombuchâ");

        remove(alex, cider);
        var other =
                alex.browser().post_("/list/items", newAddition(UUID.randomUUID(), "Kombucha", "drinks", "piece", 1));
        assertThat(other.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(other, "$.item.articleId")).isNotEqualTo(cider);
        assertThat(count("select count(*) from article where folded_name = 'kombucha'"))
                .isEqualTo(2);
        assertThat(count("select count(*) from article where folded_name = 'kombucha' and removed_at is null"))
                .isEqualTo(1);
    }

    @Test
    void givesOneNameToOneOfTwoArticlesCorrectedAtOnce() throws Exception {
        household();
        String cider = created("Kombucha");
        String juice = created("Kvas");
        doAnswer(Race.meeting()).when(articles).findArticleNamed(any(), any());

        var answers = Race.between(
                () -> edit(alex, cider, "{\"name\":\"Poiré\"}"), () -> edit(sam, juice, "{\"name\":\"poire\"}"));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(200, 422);
        assertThat(count("select count(*) from article where folded_name = 'poire'"))
                .isEqualTo(1);
    }

    @Test
    void removesOnceForTwoPhonesAtOnce() throws Exception {
        household();
        String cider = created("Kombucha");
        doAnswer(Race.meeting()).when(articles).findKeptArticlesById(any(), any());
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        var answers = Race.between(() -> remove(alex, cider), () -> remove(sam, cider));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(204, 204);
        assertThat(type(events.next())).isEqualTo("catalogue-changed");
        add(alex, "Lait", 1);
        assertThat(type(events.next())).isEqualTo("item-added");
    }

    @Test
    void refusesToCorrectAnArticleThatIsBeingRemoved() throws Exception {
        household();
        String cider = created("Kombucha");
        AtomicReference<Future<?>> running = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> edit(sam, cider, "{\"name\":\"Poiré\"}"), running, thread))
                    .when(articles)
                    .removeArticle(any(), any());

            assertThat(remove(alex, cider).getStatus()).isEqualTo(204);
            var edited = (MockHttpServletResponse) running.get().get(10, TimeUnit.SECONDS);

            assertThat(edited.getStatus()).isEqualTo(404);
        }
        assertThat(count("select count(*) from article where name = 'Kombucha' and removed_at is not null"))
                .isEqualTo(1);
    }
}
