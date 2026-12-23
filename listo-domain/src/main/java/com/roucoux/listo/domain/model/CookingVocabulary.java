package com.roucoux.listo.domain.model;

import java.util.List;
import java.util.Map;

public final class CookingVocabulary {

    public static final Map<Aisle, List<String>> EXPRESSIONS = Map.of(
            Aisle.FRUITS_VEGETABLES,
            listed("""
                    ail, échalote, oignon, poireau, carotte, pomme de terre, champignon de paris, patate douce, navet, céleri,
                    fenouil, courgette, aubergine, poivron, tomate, concombre, courge, butternut, potiron,
                    potimarron, chou, chou-fleur, chou fleur, brocoli, épinard, salade, laitue, roquette,
                    endive, radis, betterave, asperge, artichaut, haricot vert, champignon, avocat,
                    pomme, poire, banane, citron, orange, clémentine, fraise, framboise, myrtille, mûre,
                    cerise, abricot, pêche, prune, raisin, melon, pastèque, ananas, mangue, kiwi, figue,
                    rhubarbe, basilic, persil, coriandre, menthe, ciboulette, aneth, estragon, cerfeuil,
                    gingembre, citronnelle
                    """),
            Aisle.FRESH,
            listed("""
                    lait, crème, beurre, noix de beurre, oeuf, yaourt, fromage, fromage blanc,
                    petit suisse, mascarpone, ricotta, mozzarella, parmesan, gruyère, emmental, comté,
                    feta, reblochon, roquefort, gorgonzola, camembert,
                    boeuf, veau, porc, agneau, poulet, dinde, canard, pintade, lapin, lardon, jambon,
                    saucisse, chorizo, merguez, poitrine fumée, viande hachée, foie gras,
                    poisson, saumon, cabillaud, colin, merlu, lieu, truite, dorade, sole, pavé de thon,
                    crevette, gambas, moule, huître, noix de saint-jacques, noix de saint jacques,
                    saint-jacques, noix de veau, calamar, encornet, surimi,
                    pâte brisée, pâte feuilletée, pâte sablée, pâte à pizza, pâte filo, pâte à filo,
                    feuille de brick, brick, crème anglaise, crème pâtissière, tofu
                    """),
            Aisle.GROCERY,
            listed("""
                    farine, maïzena, fécule de maïs, fécule de pomme de terre, semoule, levure,
                    bicarbonate, gélatine, agar-agar, chapelure,
                    sucre, cassonade, vergeoise, miel, sirop d'érable, sirop d'agave, caramel,
                    chocolat, cacao, pépite de chocolat, praliné, extrait de vanille, vanille,
                    gousse de vanille, fleur d'oranger, eau de fleur d'oranger, colorant,
                    sel, fleur de sel, poivre, muscade, noix de muscade, cannelle, cumin, curry,
                    curcuma, paprika, piment, safran, clou de girofle, anis étoilé, badiane, cardamome,
                    ras el hanout, quatre épices, herbes de provence, origan, laurier,
                    coriandre moulue, gingembre moulu, gingembre en poudre, ail en poudre,
                    oignon en poudre, oignon frit, graine de sésame, graine de coriandre,
                    huile, vinaigre, moutarde, mayonnaise, ketchup, sauce soja, sauce tomate,
                    sauce worcestershire, nuoc-mâm, tabasco, pesto, harissa, bouillon, fond, fumet,
                    lentille, pois chiche, pois cassé, haricot rouge, haricot blanc, quinoa, boulgour,
                    pâtes, spaghetti, tagliatelle, penne, macaroni, coquillette, fusilli, linguine,
                    lasagne, gnocchi, vermicelle, nouille, riz, couscous, polenta,
                    tomate pelée, tomate concassée, tomate séchée, concentré de tomate,
                    purée de tomate, coulis, compote, confiture, olive, câpre, cornichon, maïs,
                    thon au naturel, thon en boîte, miette de thon, sardine, anchois,
                    lait de coco, lait d'amande, lait concentré, lait en poudre, crème de coco,
                    crème de marron, beurre de cacahuète, beurre de cacao,
                    noix, noix de cajou, noix de coco râpée, noix de pécan, noisette, amande,
                    pistache, pignon, cacahuète, raisin sec, pruneau, abricot sec
                    """),
            Aisle.FROZEN,
            listed("crème glacée, glace à la vanille, sorbet"),
            Aisle.BAKERY,
            listed("""
                    pain, pain de mie, pain de campagne, baguette, brioche, biscotte,
                    chapelure de pain
                    """),
            Aisle.DRINKS,
            listed("""
                    vin, vin blanc, vin rouge, vin rosé, vin jaune, cidre, bière, rhum, cognac,
                    armagnac, calvados, kirsch, porto, madère, marsala, vermouth, whisky, vodka,
                    pastis, liqueur, cointreau, grand marnier, amaretto, crème de cassis
                    """));

    public static final List<String> FOLLOWED_BY_ANY_COMPLEMENT = listed("""
            farine, semoule, compote, coulis, confiture, huile, vinaigre, sucre, riz, chocolat, vin, liqueur, rhum, bouillon, fond,
            fumet, levure, fromage, saucisse, jambon, poulet, boeuf, porc, veau, agneau, dinde,
            canard, lapin, saumon
            """);

    private CookingVocabulary() {}

    private static List<String> listed(String words) {
        return List.of(words.strip().split("\\s*,\\s*"));
    }
}
