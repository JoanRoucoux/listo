--liquibase formatted sql

--changeset listo:015-add-pasta
--rollback DELETE FROM starter_article WHERE folded_name IN ('spaghettis', 'coquillettes', 'penne', 'macaronis', 'fusilli', 'torsades', 'tagliatelles', 'farfalles', 'plaques de lasagnes', 'vermicelles', 'nouilles', 'gnocchis', 'raviolis', 'tortellinis');

INSERT INTO starter_article (name, folded_name, aisle, unit, pack_word, usual_quantity, uses)
VALUES
    ('Spaghettis', 'spaghettis', 'grocery', 'weight', NULL, 500, 0),
    ('Coquillettes', 'coquillettes', 'grocery', 'weight', NULL, 500, 0),
    ('Penne', 'penne', 'grocery', 'weight', NULL, 500, 0),
    ('Macaronis', 'macaronis', 'grocery', 'weight', NULL, 500, 0),
    ('Fusilli', 'fusilli', 'grocery', 'weight', NULL, 500, 0),
    ('Torsades', 'torsades', 'grocery', 'weight', NULL, 500, 0),
    ('Tagliatelles', 'tagliatelles', 'grocery', 'weight', NULL, 500, 0),
    ('Farfalles', 'farfalles', 'grocery', 'weight', NULL, 500, 0),
    ('Plaques de lasagnes', 'plaques de lasagnes', 'grocery', 'weight', NULL, 500, 0),
    ('Vermicelles', 'vermicelles', 'grocery', 'weight', NULL, 500, 0),
    ('Nouilles', 'nouilles', 'grocery', 'weight', NULL, 500, 0),
    ('Gnocchis', 'gnocchis', 'fresh', 'weight', NULL, 500, 0),
    ('Raviolis', 'raviolis', 'fresh', 'weight', NULL, 300, 0),
    ('Tortellinis', 'tortellinis', 'fresh', 'weight', NULL, 300, 0);

INSERT INTO article (id, household_id, name, folded_name, aisle, unit, pack_word, usual_quantity, uses)
SELECT gen_random_uuid(), h.id, s.name, s.folded_name, s.aisle, s.unit, s.pack_word, s.usual_quantity, s.uses
FROM household h
CROSS JOIN starter_article s
WHERE s.folded_name IN (
    'spaghettis',
    'coquillettes',
    'penne',
    'macaronis',
    'fusilli',
    'torsades',
    'tagliatelles',
    'farfalles',
    'plaques de lasagnes',
    'vermicelles',
    'nouilles',
    'gnocchis',
    'raviolis',
    'tortellinis')
  AND NOT EXISTS (SELECT 1 FROM article a WHERE a.household_id = h.id AND a.folded_name IN (s.folded_name, rtrim(s.folded_name, 's')));
