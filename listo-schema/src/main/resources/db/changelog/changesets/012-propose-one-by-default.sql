--liquibase formatted sql

--changeset listo:012-propose-one-by-default
--rollback SELECT 1;

UPDATE starter_article SET usual_quantity = 1 WHERE unit IN ('piece', 'pack');

UPDATE article SET usual_quantity = 1 WHERE unit IN ('piece', 'pack');

UPDATE article a
SET usual_quantity = one.quantity
FROM starter_article s
JOIN (VALUES ('pommes de terre', 1000), ('eau', 150), ('eau gazeuse', 100), ('biere', 50))
    AS one (folded_name, quantity) ON one.folded_name = s.folded_name
WHERE a.folded_name = s.folded_name
  AND a.unit = s.unit
  AND a.usual_quantity = s.usual_quantity;

UPDATE starter_article s
SET usual_quantity = one.quantity
FROM (VALUES ('pommes de terre', 1000), ('eau', 150), ('eau gazeuse', 100), ('biere', 50))
    AS one (folded_name, quantity)
WHERE s.folded_name = one.folded_name;
