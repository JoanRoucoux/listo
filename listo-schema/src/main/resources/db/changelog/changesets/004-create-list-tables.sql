--liquibase formatted sql

--changeset listo:004-create-list-tables
--rollback DROP TABLE applied_mutation;
--rollback DROP TABLE list_item;
--rollback DROP TABLE shopping_list;
--rollback DROP TABLE article;
--rollback DROP TABLE starter_article;

CREATE TABLE starter_article (
    name           VARCHAR(60)  NOT NULL,
    folded_name    VARCHAR(120) NOT NULL,
    aisle          VARCHAR(20)  NOT NULL,
    unit           VARCHAR(10)  NOT NULL,
    pack_word      VARCHAR(20),
    usual_quantity INT          NOT NULL,
    uses           INT          NOT NULL,
    CONSTRAINT starter_article_pkey PRIMARY KEY (name),
    CONSTRAINT starter_article_folded_name_key UNIQUE (folded_name)
);

CREATE TABLE article (
    id             UUID         NOT NULL,
    household_id   UUID         NOT NULL,
    name           VARCHAR(60)  NOT NULL,
    folded_name    VARCHAR(120) NOT NULL,
    aisle          VARCHAR(20)  NOT NULL,
    unit           VARCHAR(10)  NOT NULL,
    pack_word      VARCHAR(20),
    usual_quantity INT          NOT NULL,
    uses           INT          NOT NULL,
    CONSTRAINT article_pkey PRIMARY KEY (id),
    CONSTRAINT article_household_folded_name_key UNIQUE (household_id, folded_name),
    CONSTRAINT article_household_fkey FOREIGN KEY (household_id) REFERENCES household (id)
);

CREATE TABLE shopping_list (
    id          UUID        NOT NULL,
    store_id    UUID        NOT NULL,
    revision    BIGINT      NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    started_at  TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    CONSTRAINT shopping_list_pkey PRIMARY KEY (id),
    CONSTRAINT shopping_list_store_fkey FOREIGN KEY (store_id) REFERENCES store (id)
);

CREATE UNIQUE INDEX shopping_list_active_key ON shopping_list (store_id) WHERE finished_at IS NULL;

CREATE INDEX shopping_list_store_idx ON shopping_list (store_id);

CREATE TABLE list_item (
    id         UUID        NOT NULL,
    list_id    UUID        NOT NULL,
    article_id UUID        NOT NULL,
    quantity   INT         NOT NULL,
    added_by   UUID        NOT NULL,
    added_at   TIMESTAMPTZ NOT NULL,
    taken_by   UUID,
    taken_at   TIMESTAMPTZ,
    CONSTRAINT list_item_pkey PRIMARY KEY (id),
    CONSTRAINT list_item_list_article_key UNIQUE (list_id, article_id),
    CONSTRAINT list_item_list_fkey FOREIGN KEY (list_id) REFERENCES shopping_list (id),
    CONSTRAINT list_item_article_fkey FOREIGN KEY (article_id) REFERENCES article (id),
    CONSTRAINT list_item_added_by_fkey FOREIGN KEY (added_by) REFERENCES member (id),
    CONSTRAINT list_item_taken_by_fkey FOREIGN KEY (taken_by) REFERENCES member (id)
);

CREATE TABLE applied_mutation (
    household_id UUID        NOT NULL,
    mutation_id  UUID        NOT NULL,
    article_id   UUID        NOT NULL,
    applied_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT applied_mutation_pkey PRIMARY KEY (household_id, mutation_id),
    CONSTRAINT applied_mutation_household_fkey FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT applied_mutation_article_fkey FOREIGN KEY (article_id) REFERENCES article (id)
);

INSERT INTO starter_article (name, folded_name, aisle, unit, pack_word, usual_quantity, uses)
VALUES
    ('Bananes', 'bananes', 'fruits-vegetables', 'piece', NULL, 6, 1),
    ('Pommes', 'pommes', 'fruits-vegetables', 'piece', NULL, 6, 0),
    ('Poires', 'poires', 'fruits-vegetables', 'piece', NULL, 4, 0),
    ('Citrons', 'citrons', 'fruits-vegetables', 'piece', NULL, 2, 0),
    ('Oranges', 'oranges', 'fruits-vegetables', 'piece', NULL, 6, 0),
    ('Clémentines', 'clementines', 'fruits-vegetables', 'piece', NULL, 12, 0),
    ('Fraises', 'fraises', 'fruits-vegetables', 'weight', NULL, 250, 0),
    ('Melon', 'melon', 'fruits-vegetables', 'piece', NULL, 1, 0),
    ('Avocats', 'avocats', 'fruits-vegetables', 'piece', NULL, 2, 0),
    ('Tomates', 'tomates', 'fruits-vegetables', 'weight', NULL, 500, 0),
    ('Concombre', 'concombre', 'fruits-vegetables', 'piece', NULL, 1, 0),
    ('Courgettes', 'courgettes', 'fruits-vegetables', 'piece', NULL, 3, 0),
    ('Poivrons', 'poivrons', 'fruits-vegetables', 'piece', NULL, 3, 0),
    ('Carottes', 'carottes', 'fruits-vegetables', 'weight', NULL, 1000, 0),
    ('Pommes de terre', 'pommes de terre', 'fruits-vegetables', 'weight', NULL, 2000, 0),
    ('Oignons', 'oignons', 'fruits-vegetables', 'weight', NULL, 1000, 0),
    ('Ail', 'ail', 'fruits-vegetables', 'pack', 'tête', 1, 0),
    ('Salade', 'salade', 'fruits-vegetables', 'pack', 'sachet', 1, 0),
    ('Épinards', 'epinards', 'fruits-vegetables', 'pack', 'sachet', 1, 0),
    ('Champignons', 'champignons', 'fruits-vegetables', 'weight', NULL, 250, 0),
    ('Brocoli', 'brocoli', 'fruits-vegetables', 'piece', NULL, 1, 0),
    ('Chou-fleur', 'chou-fleur', 'fruits-vegetables', 'piece', NULL, 1, 0),
    ('Haricots verts', 'haricots verts', 'fruits-vegetables', 'weight', NULL, 500, 0),
    ('Poireaux', 'poireaux', 'fruits-vegetables', 'piece', NULL, 3, 0),
    ('Persil', 'persil', 'fruits-vegetables', 'pack', 'botte', 1, 0),
    ('Lait', 'lait', 'fresh', 'volume', NULL, 100, 1),
    ('Œufs', 'oeufs', 'fresh', 'piece', NULL, 6, 1),
    ('Beurre', 'beurre', 'fresh', 'weight', NULL, 250, 1),
    ('Yaourts', 'yaourts', 'fresh', 'piece', NULL, 8, 1),
    ('Crème fraîche', 'creme fraiche', 'fresh', 'volume', NULL, 20, 0),
    ('Crème entière', 'creme entiere', 'fresh', 'volume', NULL, 40, 0),
    ('Fromage blanc', 'fromage blanc', 'fresh', 'pack', 'pot', 1, 0),
    ('Emmental râpé', 'emmental rape', 'fresh', 'weight', NULL, 200, 0),
    ('Comté', 'comte', 'fresh', 'weight', NULL, 250, 0),
    ('Camembert', 'camembert', 'fresh', 'pack', 'boîte', 1, 0),
    ('Mozzarella', 'mozzarella', 'fresh', 'pack', 'sachet', 1, 0),
    ('Parmesan', 'parmesan', 'fresh', 'weight', NULL, 100, 0),
    ('Jambon blanc', 'jambon blanc', 'fresh', 'pack', 'paquet', 1, 0),
    ('Lardons', 'lardons', 'fresh', 'pack', 'paquet', 1, 0),
    ('Blancs de poulet', 'blancs de poulet', 'fresh', 'weight', NULL, 500, 0),
    ('Steaks hachés', 'steaks haches', 'fresh', 'weight', NULL, 500, 0),
    ('Viande hachée', 'viande hachee', 'fresh', 'weight', NULL, 500, 0),
    ('Saucisses', 'saucisses', 'fresh', 'piece', NULL, 6, 0),
    ('Saumon fumé', 'saumon fume', 'fresh', 'weight', NULL, 150, 0),
    ('Pâte feuilletée', 'pate feuilletee', 'fresh', 'pack', 'paquet', 1, 0),
    ('Pâtes', 'pates', 'grocery', 'weight', NULL, 500, 1),
    ('Riz', 'riz', 'grocery', 'weight', NULL, 1000, 0),
    ('Semoule', 'semoule', 'grocery', 'weight', NULL, 500, 0),
    ('Lentilles', 'lentilles', 'grocery', 'weight', NULL, 500, 0),
    ('Pois chiches', 'pois chiches', 'grocery', 'pack', 'boîte', 1, 0),
    ('Farine', 'farine', 'grocery', 'weight', NULL, 1000, 0),
    ('Sucre', 'sucre', 'grocery', 'weight', NULL, 1000, 0),
    ('Sel', 'sel', 'grocery', 'weight', NULL, 500, 0),
    ('Poivre', 'poivre', 'grocery', 'pack', 'pot', 1, 0),
    ('Huile d’olive', 'huile d''olive', 'grocery', 'volume', NULL, 75, 0),
    ('Huile de tournesol', 'huile de tournesol', 'grocery', 'volume', NULL, 100, 0),
    ('Vinaigre', 'vinaigre', 'grocery', 'volume', NULL, 75, 0),
    ('Moutarde', 'moutarde', 'grocery', 'pack', 'pot', 1, 0),
    ('Mayonnaise', 'mayonnaise', 'grocery', 'pack', 'pot', 1, 0),
    ('Ketchup', 'ketchup', 'grocery', 'pack', 'pot', 1, 0),
    ('Coulis de tomate', 'coulis de tomate', 'grocery', 'pack', 'boîte', 2, 0),
    ('Sauce tomate', 'sauce tomate', 'grocery', 'pack', 'pot', 1, 0),
    ('Thon en boîte', 'thon en boite', 'grocery', 'pack', 'boîte', 2, 0),
    ('Maïs', 'mais', 'grocery', 'pack', 'boîte', 1, 0),
    ('Soupe', 'soupe', 'grocery', 'pack', 'paquet', 1, 0),
    ('Café', 'cafe', 'grocery', 'weight', NULL, 250, 1),
    ('Thé', 'the', 'grocery', 'pack', 'boîte', 1, 0),
    ('Chocolat noir', 'chocolat noir', 'grocery', 'pack', 'paquet', 1, 0),
    ('Céréales', 'cereales', 'grocery', 'weight', NULL, 500, 0),
    ('Biscuits', 'biscuits', 'grocery', 'pack', 'paquet', 1, 0),
    ('Confiture', 'confiture', 'grocery', 'weight', NULL, 350, 0),
    ('Miel', 'miel', 'grocery', 'weight', NULL, 250, 0),
    ('Pâte à tartiner', 'pate a tartiner', 'grocery', 'weight', NULL, 350, 0),
    ('Compotes', 'compotes', 'grocery', 'pack', 'paquet', 1, 0),
    ('Chips', 'chips', 'grocery', 'pack', 'sachet', 1, 0),
    ('Glaces', 'glaces', 'frozen', 'pack', 'boîte', 1, 0),
    ('Petits pois', 'petits pois', 'frozen', 'weight', NULL, 750, 0),
    ('Légumes pour poêlée', 'legumes pour poelee', 'frozen', 'weight', NULL, 750, 0),
    ('Frites', 'frites', 'frozen', 'weight', NULL, 1000, 0),
    ('Pizzas', 'pizzas', 'frozen', 'pack', 'boîte', 2, 0),
    ('Poisson pané', 'poisson pane', 'frozen', 'pack', 'boîte', 1, 0),
    ('Filets de poisson', 'filets de poisson', 'frozen', 'weight', NULL, 400, 0),
    ('Crevettes décortiquées', 'crevettes decortiquees', 'frozen', 'weight', NULL, 200, 0),
    ('Fruits rouges', 'fruits rouges', 'frozen', 'weight', NULL, 450, 0),
    ('Papier toilette', 'papier toilette', 'hygiene', 'piece', NULL, 12, 1),
    ('Dentifrice', 'dentifrice', 'hygiene', 'piece', NULL, 1, 0),
    ('Brosses à dents', 'brosses a dents', 'hygiene', 'piece', NULL, 2, 0),
    ('Shampooing', 'shampooing', 'hygiene', 'piece', NULL, 1, 0),
    ('Gel douche', 'gel douche', 'hygiene', 'piece', NULL, 1, 0),
    ('Savon', 'savon', 'hygiene', 'piece', NULL, 1, 0),
    ('Déodorant', 'deodorant', 'hygiene', 'piece', NULL, 1, 0),
    ('Mouchoirs', 'mouchoirs', 'hygiene', 'pack', 'paquet', 1, 0),
    ('Cotons', 'cotons', 'hygiene', 'pack', 'paquet', 1, 0),
    ('Protections périodiques', 'protections periodiques', 'hygiene', 'pack', 'paquet', 1, 0),
    ('Couches', 'couches', 'hygiene', 'pack', 'paquet', 1, 0),
    ('Pain', 'pain', 'bakery', 'piece', NULL, 1, 1),
    ('Baguette', 'baguette', 'bakery', 'piece', NULL, 2, 0),
    ('Pain de mie', 'pain de mie', 'bakery', 'pack', 'paquet', 1, 0),
    ('Croissants', 'croissants', 'bakery', 'piece', NULL, 4, 0),
    ('Pains au chocolat', 'pains au chocolat', 'bakery', 'piece', NULL, 4, 0),
    ('Brioche', 'brioche', 'bakery', 'piece', NULL, 1, 0),
    ('Biscottes', 'biscottes', 'bakery', 'pack', 'paquet', 1, 0),
    ('Eau', 'eau', 'drinks', 'volume', NULL, 900, 0),
    ('Eau gazeuse', 'eau gazeuse', 'drinks', 'volume', NULL, 600, 0),
    ('Jus d’orange', 'jus d''orange', 'drinks', 'volume', NULL, 100, 0),
    ('Jus de pomme', 'jus de pomme', 'drinks', 'volume', NULL, 100, 0),
    ('Sirop', 'sirop', 'drinks', 'volume', NULL, 75, 0),
    ('Soda', 'soda', 'drinks', 'volume', NULL, 150, 0),
    ('Bière', 'biere', 'drinks', 'volume', NULL, 150, 0),
    ('Vin rouge', 'vin rouge', 'drinks', 'volume', NULL, 75, 0),
    ('Cidre', 'cidre', 'drinks', 'volume', NULL, 75, 0),
    ('Liquide vaisselle', 'liquide vaisselle', 'cleaning', 'piece', NULL, 1, 1),
    ('Lessive', 'lessive', 'cleaning', 'piece', NULL, 1, 0),
    ('Pastilles lave-vaisselle', 'pastilles lave-vaisselle', 'cleaning', 'pack', 'boîte', 1, 0),
    ('Éponges', 'eponges', 'cleaning', 'piece', NULL, 3, 0),
    ('Essuie-tout', 'essuie-tout', 'cleaning', 'piece', NULL, 4, 0),
    ('Sacs poubelle', 'sacs poubelle', 'cleaning', 'pack', 'paquet', 1, 0),
    ('Nettoyant multi-usage', 'nettoyant multi-usage', 'cleaning', 'piece', NULL, 1, 0),
    ('Eau de Javel', 'eau de javel', 'cleaning', 'piece', NULL, 1, 0),
    ('Nettoyant sol', 'nettoyant sol', 'cleaning', 'piece', NULL, 1, 0),
    ('Papier aluminium', 'papier aluminium', 'cleaning', 'pack', 'boîte', 1, 0);

INSERT INTO article (id, household_id, name, folded_name, aisle, unit, pack_word, usual_quantity, uses)
SELECT gen_random_uuid(), h.id, s.name, s.folded_name, s.aisle, s.unit, s.pack_word, s.usual_quantity, s.uses
FROM household h
CROSS JOIN starter_article s;

INSERT INTO shopping_list (id, store_id, revision, created_at)
SELECT gen_random_uuid(), id, 0, now()
FROM store;
