package com.roucoux.listo.domain.service;

import static com.roucoux.listo.domain.model.Aisle.BAKERY;
import static com.roucoux.listo.domain.model.Aisle.DRINKS;
import static com.roucoux.listo.domain.model.Aisle.FRESH;
import static com.roucoux.listo.domain.model.Aisle.FROZEN;
import static com.roucoux.listo.domain.model.Aisle.FRUITS_VEGETABLES;
import static com.roucoux.listo.domain.model.Aisle.GROCERY;
import static com.roucoux.listo.domain.model.Aisle.HYGIENE;
import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.Unit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class CookingAislesTest {

    private static final Map<String, Aisle> CATALOGUE = Map.ofEntries(
            Map.entry("Lait", FRESH),
            Map.entry("Beurre", FRESH),
            Map.entry("Œufs", FRESH),
            Map.entry("Crème fraîche", FRESH),
            Map.entry("Blancs de poulet", FRESH),
            Map.entry("Pâtes", GROCERY),
            Map.entry("Riz", GROCERY),
            Map.entry("Farine", GROCERY),
            Map.entry("Sucre", GROCERY),
            Map.entry("Sel", GROCERY),
            Map.entry("Huile d’olive", GROCERY),
            Map.entry("Vinaigre", GROCERY),
            Map.entry("Miel", GROCERY),
            Map.entry("Coulis de tomate", GROCERY),
            Map.entry("Compotes", GROCERY),
            Map.entry("Tomates", FRUITS_VEGETABLES),
            Map.entry("Ail", FRUITS_VEGETABLES),
            Map.entry("Pommes", FRUITS_VEGETABLES),
            Map.entry("Citrons", FRUITS_VEGETABLES),
            Map.entry("Persil", FRUITS_VEGETABLES),
            Map.entry("Eau", DRINKS),
            Map.entry("Sirop", DRINKS),
            Map.entry("Cidre", DRINKS),
            Map.entry("Vin rouge", DRINKS));

    private static Article article(String name, Aisle aisle) {
        return new Article(UUID.randomUUID(), UUID.randomUUID(), name, aisle, Unit.PIECE, null, 1, 0);
    }

    private static Aisle suggested(Map<String, Aisle> catalogue, String ingredient) {
        List<Article> articles = catalogue.entrySet().stream()
                .map(entry -> article(entry.getKey(), entry.getValue()))
                .toList();
        return new ArticleRecognition(articles).aisle(ingredient).orElse(null);
    }

    static Stream<Arguments> ingredients() {
        return Stream.of(
                        Map.entry(
                                FRESH,
                                List.of(
                                        "Crème",
                                        "CRÈME LIQUIDE",
                                        "Crème anglaise",
                                        "Lait",
                                        "Lait entier",
                                        "Pâte brisée",
                                        "Pâtes feuilletées",
                                        "Pâte sablée",
                                        "Pâte à pizza",
                                        "Noix de Saint-Jacques",
                                        "Noix de saint jacques",
                                        "Noix de beurre",
                                        "Noisette de beurre",
                                        "Mascarpone",
                                        "Ricotta",
                                        "Gruyère râpé",
                                        "Fromage de chèvre",
                                        "Feta",
                                        "Jaunes d’œufs",
                                        "Blanc d'œuf",
                                        "Bœuf haché",
                                        "Cuisses de poulet",
                                        "Escalopes de dinde",
                                        "Filet de cabillaud",
                                        "Pavé de thon",
                                        "Rôti de porc",
                                        "Magret de canard",
                                        "Chorizo",
                                        "Moules",
                                        "Crevettes roses",
                                        "Saumon frais")),
                        Map.entry(
                                GROCERY,
                                List.of(
                                        "Muscade",
                                        "Noix de muscade",
                                        "Noix",
                                        "Noix de cajou",
                                        "Lait de coco",
                                        "Lait d'amande",
                                        "Lait concentré sucré",
                                        "Crème de marrons",
                                        "Crème de coco",
                                        "Beurre de cacahuète",
                                        "Beurre de cacahuètes",
                                        "Beurre de cacao",
                                        "Pâtes",
                                        "Spaghettis",
                                        "Farine de sarrasin",
                                        "Sucre glace",
                                        "Sucre en poudre",
                                        "Levure chimique",
                                        "Bicarbonate",
                                        "Cannelle moulue",
                                        "Cumin",
                                        "Herbes de Provence",
                                        "Feuilles de laurier",
                                        "Coriandre moulue",
                                        "Gingembre en poudre",
                                        "Ail en poudre",
                                        "Fleur de sel",
                                        "Huile de sésame",
                                        "Vinaigre balsamique",
                                        "Vinaigre de vin blanc",
                                        "Vinaigre de cidre",
                                        "Lentilles corail",
                                        "Haricots rouges",
                                        "Tomates pelées",
                                        "Concentré de tomate",
                                        "Tomates séchées",
                                        "Thon au naturel",
                                        "Bouillon de volaille",
                                        "Sauce soja",
                                        "Sirop d'érable",
                                        "Eau de fleur d’oranger",
                                        "Extrait de vanille",
                                        "Compote de pommes")),
                        Map.entry(
                                FRUITS_VEGETABLES,
                                List.of(
                                        "Échalotes",
                                        "ECHALOTE",
                                        "Gousse d’ail",
                                        "Bouquet de basilic",
                                        "Brins de ciboulette",
                                        "Feuilles de menthe",
                                        "Coriandre",
                                        "Gingembre frais",
                                        "Aubergines",
                                        "Poireau",
                                        "Petite courgette",
                                        "Butternut",
                                        "Framboises",
                                        "Zeste de citron vert",
                                        "Champignons de Paris")),
                        Map.entry(BAKERY, List.of("Chapelure de pain", "Pain de campagne", "Baguettes")),
                        Map.entry(
                                FROZEN,
                                List.of("Épinards surgelés", "Framboises surgelées", "Crème glacée", "Sorbet citron")),
                        Map.entry(
                                DRINKS,
                                List.of(
                                        "Vin blanc",
                                        "Vin blanc sec",
                                        "Rhum ambré",
                                        "Crème de cassis",
                                        "Cognac",
                                        "Bière brune")))
                .flatMap(aisle -> aisle.getValue().stream().map(name -> Arguments.of(name, aisle.getKey())));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("ingredients")
    void suggestsTheAisleOfAUsualIngredient(String ingredient, Aisle aisle) {
        assertThat(suggested(CATALOGUE, ingredient)).isEqualTo(aisle);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Pâte",
                "Pâté de campagne",
                "Pâtes de fruits",
                "Thon",
                "Crème de soin",
                "Lait de toilette",
                "Noix de coco fraîche entière",
                "Tarte aux fraises",
                "Gâteau au yaourt",
                "Fécule mystère",
                "Levain",
                "Thym séché",
                "Romarin séché",
                "Ail moulu"
            })
    void suggestsNothingWhenInDoubt(String ingredient) {
        assertThat(suggested(Map.of(), ingredient)).isNull();
    }

    @Test
    void letsTheCatalogueOfTheHouseholdWin() {
        assertThat(suggested(Map.of("Lait de coco", FRESH), "Lait de coco bio")).isEqualTo(FRESH);
        assertThat(suggested(Map.of("Muscade", HYGIENE), "Muscade")).isEqualTo(HYGIENE);
        assertThat(suggested(Map.of("Crème", FROZEN), "Crème liquide")).isEqualTo(FROZEN);
        assertThat(suggested(Map.of("Lait", HYGIENE), "Lait entier")).isEqualTo(HYGIENE);
        assertThat(suggested(Map.of("Lait", FRESH), "Lait de coco")).isEqualTo(GROCERY);
    }

    @Test
    void readsAnArticleNamedAfterTheIngredientAsItsFlavour() {
        assertThat(suggested(Map.of("Fraises", FRUITS_VEGETABLES), "Confiture de fraises"))
                .isEqualTo(GROCERY);
        assertThat(suggested(Map.of("Poulet", FRESH), "Bouillon de poulet")).isEqualTo(GROCERY);
        assertThat(suggested(Map.of("Citrons", FRUITS_VEGETABLES), "Sorbet citron"))
                .isEqualTo(FROZEN);
        assertThat(suggested(Map.of("Poulet", HYGIENE), "Cuisses de poulet")).isEqualTo(HYGIENE);
    }
}
