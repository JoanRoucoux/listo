package com.roucoux.listo.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IngredientLineTest {

    private static final String TABLE = """
            200 g de farine | weight | 200 | Farine
            200g de farine | weight | 200 | Farine
            200 gr de sucre | weight | 200 | Sucre
            150 grammes de beurre | weight | 150 | Beurre
            1 gramme de safran | weight | 1 | Safran
            1 kg de pommes de terre | weight | 1000 | Pommes de terre
            1,5 kg de carottes | weight | 1500 | Carottes
            2 kilos de tomates | weight | 2000 | Tomates
            500 mg de levure | weight | 0.5 | Levure
            25 cl de crème liquide | volume | 25 | Crème liquide
            250 ml de lait | volume | 25 | Lait
            15 ml d'huile d'olive | volume | 1.5 | Huile d'olive
            2 dl de vin blanc | volume | 20 | Vin blanc
            1 l de bouillon de légumes | volume | 100 | Bouillon de légumes
            1L d’eau | volume | 100 | Eau
            1,5 litre de lait | volume | 150 | Lait
            2 litres d'eau | volume | 200 | Eau
            10 centilitres de rhum | volume | 10 | Rhum
            1/2 citron | piece | 0.5 | Citron
            3/4 l de lait | volume | 75 | Lait
            ½ citron vert | piece | 0.5 | Citron vert
            ¼ de concombre | piece | 0.25 | Concombre
            ¾ de sachet de levure | pack | 0.75 | Levure
            ⅓ de botte de persil | pack | 0.33 | Persil
            1½ oignon | piece | 1.5 | Oignon
            1 1/2 oignon | piece | 1.5 | Oignon
            2 à 3 pommes | piece | 3 | Pommes
            2-3 carottes | piece | 3 | Carottes
            3 ou 4 tomates | piece | 4 | Tomates
            200 à 250 g de riz | weight | 250 | Riz
            2 c. à soupe d'huile | tablespoon | 2 | Huile
            2 c à soupe de miel | tablespoon | 2 | Miel
            1 c. à s. de moutarde | tablespoon | 1 | Moutarde
            3 càs de sauce soja | tablespoon | 3 | Sauce soja
            1 cs de vinaigre | tablespoon | 1 | Vinaigre
            2 c.à.s. de crème | tablespoon | 2 | Crème
            2 cuillères à soupe de sucre | tablespoon | 2 | Sucre
            1 cuillère à soupe d’huile de sésame | tablespoon | 1 | Huile de sésame
            1 cuillerée à soupe de farine | tablespoon | 1 | Farine
            1 cuil. à soupe de paprika | tablespoon | 1 | Paprika
            2 cuillères de miel | tablespoon | 2 | Miel
            1 c. à café de cumin | teaspoon | 1 | Cumin
            1 c à café de sel | teaspoon | 1 | Sel
            2 c. à c. de curry | teaspoon | 2 | Curry
            1 càc de cannelle | teaspoon | 1 | Cannelle
            1 cc de vanille | teaspoon | 1 | Vanille
            1 cuillère à café de gingembre moulu | teaspoon | 1 | Gingembre moulu
            1 cuillerée à café de levure | teaspoon | 1 | Levure
            3 gousses d'ail | clove | 3 | Ail
            1 kg 100 % boeuf | weight | 1000 | 100 % boeuf
            1 kg 100% boeuf | weight | 1000 | 100% boeuf
            1 gousse d’ail | clove | 1 | Ail
            1 gousse de vanille | clove | 1 | Vanille
            une pincée de sel | pinch | 1 | Sel
            2 pincées de muscade | pinch | 2 | Muscade
            pincée de poivre | pinch | - | Poivre
            1 boîte de tomates concassées | pack | 1 | Tomates concassées
            2 boites de pois chiches | pack | 2 | Pois chiches
            1 boîte de 400 g de tomates pelées | pack | 1 | Tomates pelées
            1 sachet de sucre vanillé | pack | 1 | Sucre vanillé
            1 botte de coriandre | pack | 1 | Coriandre
            1 tête d'ail | pack | 1 | Ail
            2 pots de yaourt nature | pack | 2 | Yaourt nature
            1 paquet de pâtes | pack | 1 | Pâtes
            4 tranches de jambon | piece | 4 | Jambon
            6 feuilles de gélatine | piece | 6 | Gélatine
            3 brins de thym | piece | 3 | Thym
            des feuilles de basilic | piece | - | Feuilles de basilic
            2 oignons | piece | 2 | Oignons
            6 œufs | piece | 6 | Œufs
            un citron | piece | 1 | Citron
            une courgette | piece | 1 | Courgette
            un demi citron | piece | 0.5 | Citron
            une demi-botte de radis | pack | 0.5 | Radis
            2 gros oignons | piece | 2 | Gros oignons
            2 grandes tortillas | piece | 2 | Grandes tortillas
            1 laitue | piece | 1 | Laitue
            environ 300 g de courge | weight | 300 | Courge
            - 100 g de lardons | weight | 100 | Lardons
            • 2 avocats | piece | 2 | Avocats
            sel | piece | - | Sel
            sel, poivre | piece | - | Sel
            poivre du moulin | piece | - | Poivre du moulin
            de la coriandre fraîche | piece | - | Coriandre fraîche
            du parmesan | piece | - | Parmesan
            de l'huile d'olive | piece | - | Huile d'olive
            quelques brins de ciboulette | piece | - | Brins de ciboulette
            un peu de beurre | piece | - | Beurre
            2 oignons jaunes, émincés | piece | 2 | Oignons jaunes
            100 g de chocolat (noir de préférence) | weight | 100 | Chocolat
            200 g de poulet (blanc (sans peau)), en dés | weight | 200 | Poulet
            50 g de gruyère râpé; facultatif | weight | 50 | Gruyère râpé
            farine (pour le moule) | piece | - | Farine
            1 citron (bio | piece | 1 | Citron
            200 g | piece | 1 | 200 g
            3 gousses | piece | 1 | 3 gousses
            1/0 citron | piece | - | 1/0 citron
            1⁄2 citron | piece | 0.5 | Citron
            2 x 125 g de mozzarella | weight | 250 | Mozzarella
            3 x 20 cl de crème | volume | 60 | Crème
            2 x mozzarella | piece | 2 | Mozzarella
            1 cuillère à soupe rase de maïzena | tablespoon | 1 | Maïzena
            2 cuillères à soupe bombées de sucre | tablespoon | 2 | Sucre
            1 c. à café rase de sel | teaspoon | 1 | Sel
            1 kg 500 de boeuf | weight | 1500 | Boeuf
            2 kg 250 g de farine | weight | 2250 | Farine
            une dizaine de feuilles de menthe | piece | 10 | Menthe
            une douzaine d'huîtres | piece | 12 | Huîtres
            une demi-douzaine d'oeufs | piece | 6 | Oeufs
            999999999 g de sel | weight | - | Sel
            (facultatif) | piece | - | (facultatif)
            """;

    @Test
    void readsFrenchIngredientLines() {
        var rows = TABLE.strip().split("\n");

        assertThat(rows).hasSizeGreaterThanOrEqualTo(80);
        assertThat(rows).allSatisfy(row -> {
            var cells = row.split(" \\| ");
            IngredientLine line = IngredientLine.parse(cells[0]);
            assertThat(line.measure().code()).as(row).isEqualTo(cells[1]);
            assertThat(line.name()).as(row).isEqualTo(cells[3]);
            if (cells[2].equals("-")) {
                assertThat(line.amount()).as(row).isNull();
            } else {
                assertThat(line.amount()).as(row).isEqualByComparingTo(new BigDecimal(cells[2]));
            }
        });
    }

    @Test
    void exposesTheSingularWordOfAPack() {
        Map.of(
                        "2 boites de pois chiches", PackWord.BOITE,
                        "1 boîte de maïs", PackWord.BOITE,
                        "2 sachets de levure", PackWord.SACHET,
                        "1 botte de radis", PackWord.BOTTE,
                        "2 têtes d'ail", PackWord.TETE,
                        "1 tete d'ail", PackWord.TETE,
                        "2 pots de crème", PackWord.POT,
                        "1 paquet de pâtes", PackWord.PAQUET,
                        "2 bouteilles de cidre", PackWord.BOUTEILLE,
                        "1 barquette de fraises", PackWord.BARQUETTE)
                .forEach((text, word) -> assertThat(IngredientLine.parse(text))
                        .as(text)
                        .extracting(IngredientLine::measure, IngredientLine::packWord)
                        .containsExactly(Measure.PACK, word));
        assertThat(IngredientLine.parse("2 filets de poisson"))
                .extracting(IngredientLine::measure, IngredientLine::packWord)
                .containsExactly(Measure.PIECE, null);
        assertThat(IngredientLine.parse("3 gousses d'ail").packWord()).isNull();
    }

    @Test
    void keepsAnAbsurdlyLongLineWithinTheLengthOfAnArticleName() {
        IngredientLine line = IngredientLine.parse("200 g de " + "farine ".repeat(20_000));

        assertThat(line.name()).hasSizeLessThanOrEqualTo(60).startsWith("Farine");
        assertThat(IngredientLine.parse("a".repeat(200)).name()).hasSize(60);
    }

    @Test
    void keepsEverySeasoningOfALineWithoutAQuantity() {
        assertThat(names("sel, poivre")).containsExactly("Sel", "Poivre");
        assertThat(names("Sel, poivre du moulin, muscade")).containsExactly("Sel", "Poivre du moulin", "Muscade");
        assertThat(names("persil, ciselé")).containsExactly("Persil");
        assertThat(names("beurre, pour le moule")).containsExactly("Beurre");
        assertThat(names("200 g de beurre, sel")).containsExactly("Beurre");
        assertThat(names("un citron, poivre")).containsExactly("Citron");
        assertThat(names("sel (fin, poivre)")).containsExactly("Sel");
    }

    private static List<String> names(String line) {
        return IngredientLine.parseAll(line).stream().map(IngredientLine::name).toList();
    }
}
