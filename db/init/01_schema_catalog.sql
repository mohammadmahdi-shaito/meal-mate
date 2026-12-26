-- For empty databases only. Does not DROP data.
-- =====================================================================
-- 01_schema.sql  -  Grocery and Pantry Management Database
-- COE 418 Database Systems, Fall 2026 (LAU)
-- DBMS: MariaDB 10.6+   (tested on MariaDB 10.11)
-- Creates the database and all tables from scratch.
-- =====================================================================


CREATE DATABASE IF NOT EXISTS pantry_db_enhanced
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;   -- case-insensitive: 'Tomato' = 'tomato'
USE pantry_db_enhanced;

-- ---------------------------------------------------------------------
-- USER: people who use the system
-- ---------------------------------------------------------------------
CREATE TABLE user (
  user_id            INT          NOT NULL AUTO_INCREMENT,
  name               VARCHAR(100) NOT NULL,
  email              VARCHAR(150) NOT NULL,
  daily_calorie_goal INT          NOT NULL DEFAULT 2000,
  CONSTRAINT pk_user        PRIMARY KEY (user_id),
  CONSTRAINT uk_user_email  UNIQUE (email),
  CONSTRAINT chk_user_goal  CHECK (daily_calorie_goal > 0),
  CONSTRAINT chk_user_email CHECK (email LIKE '%_@_%._%')
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- INGREDIENT: every ingredient has exactly one base unit (rule 5)
-- ---------------------------------------------------------------------
CREATE TABLE ingredient (
  ingredient_id INT          NOT NULL AUTO_INCREMENT,
  name          VARCHAR(100) NOT NULL,
  base_unit     VARCHAR(10)  NOT NULL,
  CONSTRAINT pk_ingredient       PRIMARY KEY (ingredient_id),
  CONSTRAINT uk_ingredient_name  UNIQUE (name),                       -- rule 4
  CONSTRAINT chk_ingredient_unit CHECK (base_unit IN ('g', 'ml', 'pcs'))
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- RECIPE: is_active implements soft delete (keeps history intact)
-- ---------------------------------------------------------------------
CREATE TABLE recipe (
  recipe_id            INT          NOT NULL AUTO_INCREMENT,
  title                VARCHAR(150) NOT NULL,
  instructions         TEXT         NOT NULL,
  servings             INT          NOT NULL,
  calories_per_serving DECIMAL(7,2) NOT NULL,
  is_active            BOOLEAN      NOT NULL DEFAULT TRUE,
  CONSTRAINT pk_recipe          PRIMARY KEY (recipe_id),
  CONSTRAINT chk_recipe_serv    CHECK (servings >= 1),                 -- rule 2
  CONSTRAINT chk_recipe_cal     CHECK (calories_per_serving >= 0)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- RECIPE_INGREDIENT: resolves RECIPE <-> INGREDIENT (M:N)
-- composite PK => an ingredient appears once per recipe (rule 3)
-- ---------------------------------------------------------------------
CREATE TABLE recipe_ingredient (
  recipe_id         INT           NOT NULL,
  ingredient_id     INT           NOT NULL,
  required_quantity DECIMAL(10,2) NOT NULL,
  CONSTRAINT pk_recipe_ingredient PRIMARY KEY (recipe_id, ingredient_id),
  CONSTRAINT fk_ri_recipe     FOREIGN KEY (recipe_id)
      REFERENCES recipe (recipe_id)         ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_ri_ingredient FOREIGN KEY (ingredient_id)
      REFERENCES ingredient (ingredient_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_ri_qty CHECK (required_quantity > 0)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- PANTRY_ITEM: one row per batch, so a user may hold the same
-- ingredient several times with different expiry dates
-- ---------------------------------------------------------------------
CREATE TABLE pantry_item (
  pantry_item_id INT           NOT NULL AUTO_INCREMENT,
  user_id        INT           NOT NULL,
  ingredient_id  INT           NOT NULL,
  quantity       DECIMAL(10,2) NOT NULL,
  expiry_date    DATE          NULL,          -- NULL = does not expire (salt...)
  CONSTRAINT pk_pantry_item PRIMARY KEY (pantry_item_id),
  CONSTRAINT fk_pantry_user       FOREIGN KEY (user_id)
      REFERENCES user (user_id)             ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_pantry_ingredient FOREIGN KEY (ingredient_id)
      REFERENCES ingredient (ingredient_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_pantry_qty CHECK (quantity > 0)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- GROCERY_LIST: owned by exactly one user
-- ---------------------------------------------------------------------
CREATE TABLE grocery_list (
  grocery_list_id INT      NOT NULL AUTO_INCREMENT,
  user_id         INT      NOT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  is_active       BOOLEAN  NOT NULL DEFAULT TRUE,
  CONSTRAINT pk_grocery_list PRIMARY KEY (grocery_list_id),
  CONSTRAINT fk_gl_user FOREIGN KEY (user_id)
      REFERENCES user (user_id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- GROCERY_LIST_ITEM: resolves GROCERY_LIST <-> INGREDIENT (M:N)
-- ---------------------------------------------------------------------
CREATE TABLE grocery_list_item (
  grocery_list_id INT           NOT NULL,
  ingredient_id   INT           NOT NULL,
  quantity        DECIMAL(10,2) NOT NULL,
  purchased       BOOLEAN       NOT NULL DEFAULT FALSE,
  CONSTRAINT pk_grocery_list_item PRIMARY KEY (grocery_list_id, ingredient_id),
  CONSTRAINT fk_gli_list       FOREIGN KEY (grocery_list_id)
      REFERENCES grocery_list (grocery_list_id) ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_gli_ingredient FOREIGN KEY (ingredient_id)
      REFERENCES ingredient (ingredient_id)     ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_gli_qty CHECK (quantity > 0)
) ENGINE = InnoDB;

INSERT INTO ingredient (ingredient_id, name, base_unit) VALUES
 ( 1, 'Chickpeas',        'g'),   ( 2, 'Tahini',          'g'),
 ( 3, 'Lemon',            'pcs'), ( 4, 'Garlic clove',    'pcs'),
 ( 5, 'Olive oil',        'ml'),  ( 6, 'Salt',            'g'),
 ( 7, 'Tomato',           'pcs'), ( 8, 'Cucumber',        'pcs'),
 ( 9, 'Romaine lettuce',  'pcs'), (10, 'Parsley',         'g'),
 (11, 'Mint',             'g'),   (12, 'Bulgur',          'g'),
 (13, 'Onion',            'pcs'), (14, 'Pita bread',      'pcs'),
 (15, 'Sumac',            'g'),   (16, 'Lentils',         'g'),
 (17, 'Rice',             'g'),   (18, 'Chicken breast',  'g'),
 (19, 'Ground beef',      'g'),   (20, 'Egg',             'pcs'),
 (21, 'Fava beans',       'g'),   (22, 'Zaatar',          'g'),
 (23, 'Flour',            'g'),   (24, 'Dry yeast',       'g'),
 (25, 'Cumin',            'g'),   (26, 'Bell pepper',     'pcs'),
 (27, 'Yogurt',           'g'),   (28, 'Black pepper',    'g'),
 (29, 'Radish',           'pcs'), (30, 'Carrot',          'pcs'),
 (31, 'Tomato paste',     'g'),   (32, 'Potato',          'g'),
 (33, 'Milk',             'ml'),  (34, 'Butter',          'g');

-- ---------------------------------------------------------------------
-- RECIPES (recipe 11 is soft-deleted: is_active = FALSE)
-- ---------------------------------------------------------------------
INSERT INTO recipe (recipe_id, title, instructions, servings, calories_per_serving, is_active) VALUES
 ( 1, 'Hummus',
      'Blend chickpeas with tahini, lemon juice, garlic and salt until smooth. Serve topped with olive oil.',
      4, 250.00, TRUE),
 ( 2, 'Tabbouleh',
      'Soak bulgur. Finely chop parsley, mint, tomato and onion. Mix with bulgur, lemon juice, olive oil and salt.',
      4, 150.00, TRUE),
 ( 3, 'Fattoush',
      'Toast pita pieces. Chop lettuce, tomato, cucumber, radish and mint. Dress with lemon, olive oil and sumac.',
      4, 180.00, TRUE),
 ( 4, 'Mujaddara',
      'Cook lentils halfway, add rice and cumin and simmer. Top with onions fried in olive oil.',
      4, 380.00, TRUE),
 ( 5, 'Chicken Shawarma Wrap',
      'Marinate chicken in yogurt, garlic, lemon and cumin. Grill, slice and wrap in pita with tomato.',
      4, 520.00, TRUE),
 ( 6, 'Lentil Soup',
      'Saute onion and carrot, add lentils, cumin and water. Simmer, blend and finish with lemon.',
      6, 230.00, TRUE),
 ( 7, 'Manakish Zaatar',
      'Make dough from flour, yeast, water and salt. Spread zaatar mixed with olive oil and bake.',
      6, 300.00, TRUE),
 ( 8, 'Kafta with Vegetables',
      'Mix beef with onion, parsley and spices. Bake with sliced tomato and bell pepper in tomato paste sauce.',
      4, 420.00, TRUE),
 ( 9, 'Foul Mudammas',
      'Warm fava beans, mash lightly with garlic, lemon, cumin and salt. Drizzle with olive oil.',
      3, 280.00, TRUE),
 (10, 'Shakshuka',
      'Cook onion, pepper, garlic and tomato with cumin. Crack eggs on top and cover until set.',
      2, 260.00, TRUE),
 (11, 'Batata Harra (old draft)',
      'Fry potato cubes, toss with garlic and olive oil.',
      4, 310.00, FALSE);

-- ---------------------------------------------------------------------
-- RECIPE_INGREDIENT  (quantities are for the recipe's base servings)
-- ---------------------------------------------------------------------
INSERT INTO recipe_ingredient (recipe_id, ingredient_id, required_quantity) VALUES
 -- 1 Hummus
 (1, 1, 400), (1, 2, 120), (1, 3, 1), (1, 4, 2), (1, 5, 30), (1, 6, 5),
 -- 2 Tabbouleh
 (2,10, 150), (2,11, 20), (2,12, 60), (2, 7, 3), (2,13, 1), (2, 3, 2), (2, 5, 60), (2, 6, 4),
 -- 3 Fattoush
 (3, 9, 1), (3, 7, 2), (3, 8, 2), (3,29, 4), (3,14, 2), (3,15, 8), (3, 5, 45), (3, 3, 1), (3,11, 10),
 -- 4 Mujaddara
 (4,16, 250), (4,17, 200), (4,13, 3), (4, 5, 80), (4,25, 5), (4, 6, 6),
 -- 5 Chicken Shawarma Wrap
 (5,18, 600), (5,14, 4), (5, 4, 4), (5,27, 150), (5, 3, 1), (5,25, 4), (5, 7, 2), (5, 6, 5),
 -- 6 Lentil Soup
 (6,16, 300), (6,13, 2), (6,30, 2), (6,25, 6), (6, 3, 1), (6, 5, 30), (6, 6, 6),
 -- 7 Manakish Zaatar
 (7,23, 500), (7,24, 7), (7,22, 80), (7, 5, 120), (7, 6, 6),
 -- 8 Kafta with Vegetables
 (8,19, 500), (8,13, 1), (8,10, 30), (8, 7, 3), (8,26, 2), (8,31, 30), (8, 6, 5), (8,28, 2),
 -- 9 Foul Mudammas
 (9,21, 400), (9, 4, 2), (9, 3, 1), (9, 5, 30), (9,25, 3), (9, 6, 3),
 -- 10 Shakshuka
 (10,20, 4), (10, 7, 3), (10,13, 1), (10,26, 1), (10, 4, 2), (10, 5, 20), (10,25, 2), (10, 6, 2),
 -- 11 Batata Harra (inactive)
 (11,32, 800), (11, 4, 3), (11, 5, 50), (11, 6, 4);

-- ---------------------------------------------------------------------
-- PANTRY_ITEM (several batches per ingredient are allowed)
-- ---------------------------------------------------------------------

-- =====================================================================
-- 04_views.sql  -  reusable virtual tables used by the front end
-- =====================================================================
USE pantry_db_enhanced;

-- V1 (info 6 + 8) every pantry batch with ingredient name, unit and status
CREATE OR REPLACE VIEW v_user_pantry AS
SELECT p.pantry_item_id, p.user_id, i.ingredient_id, i.name AS ingredient,
       p.quantity, i.base_unit, p.expiry_date,
       DATEDIFF(p.expiry_date, CURDATE()) AS days_left,
       CASE
         WHEN p.expiry_date IS NULL                                   THEN 'no expiry'
         WHEN p.expiry_date <  CURDATE()                              THEN 'expired'
         WHEN p.expiry_date <= DATE_ADD(CURDATE(), INTERVAL 3 DAY)    THEN 'expiring soon'
         ELSE 'fresh'
       END AS status
FROM   pantry_item p
JOIN   ingredient  i ON i.ingredient_id = p.ingredient_id;

-- V2 (info 1, 2) usable stock per user and ingredient (batches summed,
--    expired batches excluded). Derived data is computed, never stored.
CREATE OR REPLACE VIEW v_usable_stock AS
SELECT p.user_id, p.ingredient_id, SUM(p.quantity) AS total_quantity
FROM   pantry_item p
WHERE  p.expiry_date IS NULL OR p.expiry_date >= CURDATE()
GROUP  BY p.user_id, p.ingredient_id;

-- V3 summary of every active recipe (used on the recipes page)
CREATE OR REPLACE VIEW v_recipe_summary AS
SELECT r.recipe_id, r.title, r.servings, r.calories_per_serving,
       r.servings * r.calories_per_serving AS total_calories,
       COUNT(ri.ingredient_id)             AS ingredient_count
FROM   recipe r
JOIN   recipe_ingredient ri ON ri.recipe_id = r.recipe_id
WHERE  r.is_active = TRUE
GROUP  BY r.recipe_id, r.title, r.servings, r.calories_per_serving;


-- =====================================================================
-- 05_routines.sql  -  functions, stored procedures and triggers
-- =====================================================================
USE pantry_db_enhanced;










DELIMITER //

-- =====================================================================
-- FUNCTIONS
-- =====================================================================

-- F1: how much of an ingredient a user can still use
--     (all batches summed, expired batches ignored)
CREATE FUNCTION fn_usable_stock(p_user INT, p_ingredient INT)
RETURNS DECIMAL(10,2)
READS SQL DATA
BEGIN
  DECLARE v_total DECIMAL(10,2);
  SELECT COALESCE(SUM(quantity), 0) INTO v_total
  FROM   pantry_item
  WHERE  user_id = p_user AND ingredient_id = p_ingredient
    AND (expiry_date IS NULL OR expiry_date >= CURDATE());
  RETURN v_total;
END //

-- F2: missing quantity of one ingredient when cooking a recipe for
--     p_servings servings (recipe scaling, info 9). Never negative.
CREATE FUNCTION fn_missing_qty(p_user INT, p_recipe INT, p_ingredient INT, p_servings INT)
RETURNS DECIMAL(10,2)
READS SQL DATA
BEGIN
  DECLARE v_needed DECIMAL(10,2) DEFAULT 0;
  SELECT ri.required_quantity * p_servings / r.servings INTO v_needed
  FROM   recipe_ingredient ri
  JOIN   recipe r ON r.recipe_id = ri.recipe_id
  WHERE  ri.recipe_id = p_recipe AND ri.ingredient_id = p_ingredient;
  RETURN GREATEST(COALESCE(v_needed, 0) - fn_usable_stock(p_user, p_ingredient), 0);
END //

-- F3: TRUE if the user can cook the recipe for p_servings right now
CREATE FUNCTION fn_can_cook(p_user INT, p_recipe INT, p_servings INT)
RETURNS BOOLEAN
READS SQL DATA
BEGIN
  RETURN NOT EXISTS (
    SELECT 1 FROM recipe_ingredient ri
    WHERE  ri.recipe_id = p_recipe
      AND  fn_missing_qty(p_user, p_recipe, ri.ingredient_id, p_servings) > 0);
END //

-- =====================================================================
-- PROCEDURES
-- =====================================================================

-- P1 (business rule 2): build a grocery list for a recipe that contains
--    ONLY the missing amounts (scaled to p_servings). Ingredients the user
--    already has in sufficient quantity are not added. Runs as one
--    transaction: either the list and all its items are saved, or nothing.
CREATE PROCEDURE sp_generate_grocery_list(IN  p_user     INT,
                                          IN  p_recipe   INT,
                                          IN  p_servings INT,
                                          OUT p_list_id  INT)
BEGIN
  DECLARE v_missing_count INT DEFAULT 0;

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;                       -- pass the original error to the caller
  END;

  IF p_servings IS NULL OR p_servings < 1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Servings must be at least 1';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM user WHERE user_id = p_user) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unknown user';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM recipe WHERE recipe_id = p_recipe AND is_active = TRUE) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Recipe does not exist or is inactive';
  END IF;

  SELECT COUNT(*) INTO v_missing_count
  FROM   recipe_ingredient
  WHERE  recipe_id = p_recipe
    AND  fn_missing_qty(p_user, p_recipe, ingredient_id, p_servings) > 0;

  IF v_missing_count = 0 THEN
    SET p_list_id = NULL;           -- nothing to buy: no empty list is created
  ELSE
    START TRANSACTION;
      INSERT INTO grocery_list (user_id) VALUES (p_user);
      SET p_list_id = LAST_INSERT_ID();

      INSERT INTO grocery_list_item (grocery_list_id, ingredient_id, quantity)
      SELECT p_list_id, ri.ingredient_id,
             fn_missing_qty(p_user, p_recipe, ri.ingredient_id, p_servings)
      FROM   recipe_ingredient ri
      WHERE  ri.recipe_id = p_recipe
        AND  fn_missing_qty(p_user, p_recipe, ri.ingredient_id, p_servings) > 0;
    COMMIT;
  END IF;
END //

-- P2: mark a list item as purchased. Trigger trg_gli_after_purchase adds
--     the batch to the pantry; this procedure then stores its expiry date.
CREATE PROCEDURE sp_mark_purchased(IN p_list INT, IN p_ingredient INT, IN p_expiry DATE)
BEGIN
  DECLARE v_user INT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  SELECT user_id INTO v_user FROM grocery_list WHERE grocery_list_id = p_list;

  START TRANSACTION;
    UPDATE grocery_list_item
    SET    purchased = TRUE
    WHERE  grocery_list_id = p_list AND ingredient_id = p_ingredient AND purchased = FALSE;

    IF ROW_COUNT() = 0 THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Item not found or already purchased';
    END IF;

    IF p_expiry IS NOT NULL THEN
      UPDATE pantry_item
      SET    expiry_date = p_expiry
      WHERE  pantry_item_id = (SELECT MAX(pantry_item_id) FROM pantry_item
                               WHERE user_id = v_user AND ingredient_id = p_ingredient);
    END IF;
  COMMIT;
END //

-- =====================================================================
-- TRIGGERS
-- =====================================================================

-- T1 (business rule 1): when an item becomes purchased, its quantity is
--    added to the owner's pantry as a NEW batch (several batches allowed)
CREATE TRIGGER trg_gli_after_purchase
AFTER UPDATE ON grocery_list_item
FOR EACH ROW
BEGIN
  IF OLD.purchased = FALSE AND NEW.purchased = TRUE THEN
    INSERT INTO pantry_item (user_id, ingredient_id, quantity, expiry_date)
    SELECT gl.user_id, NEW.ingredient_id, NEW.quantity, NULL
    FROM   grocery_list gl
    WHERE  gl.grocery_list_id = NEW.grocery_list_id;
  END IF;
END //

-- T2: a purchased item is final. Un-purchasing it or changing its quantity
--     would make the pantry inconsistent with the list.
CREATE TRIGGER trg_gli_before_update
BEFORE UPDATE ON grocery_list_item
FOR EACH ROW
BEGIN
  IF OLD.purchased = TRUE AND
     (NEW.purchased = FALSE OR NEW.quantity <> OLD.quantity) THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'A purchased item cannot be changed (already added to the pantry)';
  END IF;
END //

-- T3: items can only be added to an active (not soft-deleted) list
CREATE TRIGGER trg_gli_before_insert
BEFORE INSERT ON grocery_list_item
FOR EACH ROW
BEGIN
  IF (SELECT is_active FROM grocery_list
      WHERE grocery_list_id = NEW.grocery_list_id) = FALSE THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cannot add items to an inactive list';
  END IF;
END //

-- T4 (constraint 2): a recipe must keep at least one ingredient.
--    Note: MariaDB does not fire triggers for FK cascades, so deleting the
--    whole recipe (ON DELETE CASCADE) still works.
CREATE TRIGGER trg_ri_keep_one_ingredient
BEFORE DELETE ON recipe_ingredient
FOR EACH ROW
BEGIN
  IF (SELECT COUNT(*) FROM recipe_ingredient WHERE recipe_id = OLD.recipe_id) <= 1 THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'A recipe must have at least one ingredient';
  END IF;
END //

DELIMITER ;

CREATE INDEX idx_pantry_user_ing_exp ON pantry_item (user_id, ingredient_id, expiry_date);
CREATE INDEX idx_pantry_expiry ON pantry_item (expiry_date);
CREATE INDEX idx_gl_user_created ON grocery_list (user_id, created_at);
CREATE INDEX idx_recipe_title ON recipe (title);
-- =====================================================================
-- 08_enhancements.sql  -  ENHANCED VERSION (database pantry_db_enhanced)
-- Run AFTER 01..07.  Adds: cook button, use-it-before-you-lose-it planner,
-- weekly meal plan, waste log + analytics, ingredient substitutes.
-- =====================================================================
USE pantry_db_enhanced;















-- ---------------------------------------------------------------------
-- NEW TABLES
-- ---------------------------------------------------------------------
-- Self-referencing M:N on INGREDIENT: 1 unit of ingredient_id can be
-- replaced by `ratio` units of substitute_id.
CREATE TABLE substitute (
  ingredient_id INT          NOT NULL,
  substitute_id INT          NOT NULL,
  ratio         DECIMAL(6,2) NOT NULL DEFAULT 1.00,
  CONSTRAINT pk_substitute PRIMARY KEY (ingredient_id, substitute_id),
  CONSTRAINT fk_sub_ing  FOREIGN KEY (ingredient_id) REFERENCES ingredient (ingredient_id) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT fk_sub_sub  FOREIGN KEY (substitute_id) REFERENCES ingredient (ingredient_id) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT chk_sub_diff  CHECK (ingredient_id <> substitute_id),
  CONSTRAINT chk_sub_ratio CHECK (ratio > 0)
) ENGINE = InnoDB;

CREATE TABLE meal_plan (
  plan_id   INT NOT NULL AUTO_INCREMENT,
  user_id   INT NOT NULL,
  plan_date DATE NOT NULL,
  meal_type ENUM('breakfast','lunch','dinner','snack') NOT NULL,
  recipe_id INT NOT NULL,
  servings  INT NOT NULL,
  is_cooked BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT pk_meal_plan  PRIMARY KEY (plan_id),
  CONSTRAINT uq_meal_slot  UNIQUE (user_id, plan_date, meal_type),
  CONSTRAINT fk_mp_user    FOREIGN KEY (user_id)   REFERENCES user (user_id)     ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_mp_recipe  FOREIGN KEY (recipe_id) REFERENCES recipe (recipe_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_mp_serv   CHECK (servings BETWEEN 1 AND 100)
) ENGINE = InnoDB;

CREATE TABLE waste_log (
  waste_id      INT           NOT NULL AUTO_INCREMENT,
  user_id       INT           NOT NULL,
  ingredient_id INT           NOT NULL,
  quantity      DECIMAL(10,2) NOT NULL,
  expiry_date   DATE          NOT NULL,
  wasted_on     DATE          NOT NULL DEFAULT (CURDATE()),
  CONSTRAINT pk_waste_log PRIMARY KEY (waste_id),
  CONSTRAINT fk_wl_user FOREIGN KEY (user_id)       REFERENCES user (user_id)             ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_wl_ing  FOREIGN KEY (ingredient_id) REFERENCES ingredient (ingredient_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_wl_qty CHECK (quantity > 0)
) ENGINE = InnoDB;

CREATE TABLE cook_log (
  cook_id   INT      NOT NULL AUTO_INCREMENT,
  user_id   INT      NOT NULL,
  recipe_id INT      NOT NULL,
  servings  INT      NOT NULL,
  cooked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_cook_log PRIMARY KEY (cook_id),
  CONSTRAINT fk_cl_user   FOREIGN KEY (user_id)   REFERENCES user (user_id)     ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_cl_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (recipe_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_cl_serv  CHECK (servings >= 1)
) ENGINE = InnoDB;

CREATE INDEX idx_mp_user_date  ON meal_plan (user_id, plan_date);
CREATE INDEX idx_wl_user_date  ON waste_log (user_id, wasted_on);

-- ---------------------------------------------------------------------
-- TRIGGER: an EXPIRED batch that is deleted is written to WASTE_LOG
-- (batches used up while still fresh are not waste). FK cascades do not
-- fire triggers, so deleting a user does not flood the log.
-- ---------------------------------------------------------------------
DELIMITER //
CREATE TRIGGER trg_pantry_before_delete
BEFORE DELETE ON pantry_item
FOR EACH ROW
BEGIN
  IF OLD.expiry_date IS NOT NULL AND OLD.expiry_date < CURDATE() THEN
    INSERT INTO waste_log (user_id, ingredient_id, quantity, expiry_date)
    VALUES (OLD.user_id, OLD.ingredient_id, OLD.quantity, OLD.expiry_date);
  END IF;
END //

-- ---------------------------------------------------------------------
-- FUNCTION: can the user cook the recipe if substitutes are allowed?
-- (every missing amount must be coverable by the stock of its substitutes)
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_can_cook_subst(p_user INT, p_recipe INT, p_servings INT)
RETURNS BOOLEAN
READS SQL DATA
BEGIN
  RETURN NOT EXISTS (
    SELECT 1 FROM recipe_ingredient ri
    WHERE ri.recipe_id = p_recipe
      AND fn_missing_qty(p_user, p_recipe, ri.ingredient_id, p_servings) >
          COALESCE((SELECT SUM(fn_usable_stock(p_user, s.substitute_id) / s.ratio)
                    FROM substitute s WHERE s.ingredient_id = ri.ingredient_id), 0));
END //

-- ---------------------------------------------------------------------
-- HELPER 1: take p_qty of an ingredient from the user's batches,
-- SOONEST-EXPIRING FIRST (FEFO). Splits a batch when only part is used.
-- p_unmet returns whatever could not be taken. No transaction inside:
-- the caller owns the transaction.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_consume(IN p_user INT, IN p_ing INT, IN p_qty DECIMAL(10,2), OUT p_unmet DECIMAL(10,2))
BEGIN
  DECLARE v_id   INT;
  DECLARE v_have DECIMAL(10,2);
  DECLARE v_take DECIMAL(10,2);
  DECLARE v_done BOOLEAN DEFAULT FALSE;
  DECLARE cur CURSOR FOR
    SELECT pantry_item_id, quantity FROM pantry_item
    WHERE  user_id = p_user AND ingredient_id = p_ing
      AND (expiry_date IS NULL OR expiry_date >= CURDATE())
    ORDER BY expiry_date IS NULL, expiry_date, pantry_item_id;   -- NULL dates last
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = TRUE;

  SET p_unmet = p_qty;
  OPEN cur;
  take_loop: LOOP
    FETCH cur INTO v_id, v_have;
    IF v_done OR p_unmet <= 0 THEN LEAVE take_loop; END IF;
    SET v_take = LEAST(v_have, p_unmet);
    IF v_take >= v_have THEN
      DELETE FROM pantry_item WHERE pantry_item_id = v_id;
    ELSE
      UPDATE pantry_item SET quantity = quantity - v_take WHERE pantry_item_id = v_id;
    END IF;
    SET p_unmet = p_unmet - v_take;
  END LOOP;
  CLOSE cur;
END //

-- ---------------------------------------------------------------------
-- HELPER 2: cover a shortage with substitutes (1 unit = `ratio` units).
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_cover_with_substitutes(IN p_user INT, IN p_ing INT,
                                           INOUT p_unmet DECIMAL(10,2), INOUT p_swaps INT)
BEGIN
  DECLARE v_sub   INT;
  DECLARE v_ratio DECIMAL(6,2);
  DECLARE v_left  DECIMAL(10,2);
  DECLARE v_done  BOOLEAN DEFAULT FALSE;
  DECLARE cur CURSOR FOR
    SELECT substitute_id, ratio FROM substitute WHERE ingredient_id = p_ing ORDER BY ratio, substitute_id;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = TRUE;

  OPEN cur;
  sub_loop: LOOP
    FETCH cur INTO v_sub, v_ratio;
    IF v_done OR p_unmet <= 0 THEN LEAVE sub_loop; END IF;
    CALL sp_consume(p_user, v_sub, ROUND(p_unmet * v_ratio, 2), v_left);
    IF v_left < ROUND(p_unmet * v_ratio, 2) THEN
      SET p_swaps = p_swaps + 1;
    END IF;
    SET p_unmet = ROUND(v_left / v_ratio, 2);
  END LOOP;
  CLOSE cur;
END //

-- ---------------------------------------------------------------------
-- FEATURE 1: COOK. Deducts every ingredient (scaled to p_servings) from
-- the pantry, soonest-expiring batch first, in ONE transaction: if any
-- ingredient is short, everything is rolled back and an error is raised.
-- p_use_subst = TRUE lets substitutes cover shortages.
-- p_plan_id (optional) marks a meal-plan entry as cooked in the same
-- transaction. Must NOT be called inside an open transaction.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_cook_recipe(IN p_user INT, IN p_recipe INT, IN p_servings INT,
                                IN p_use_subst BOOLEAN, IN p_plan_id INT, OUT p_swaps INT)
BEGIN
  DECLARE v_ing   INT;
  DECLARE v_plan_checked INT DEFAULT NULL;
  DECLARE v_need  DECIMAL(10,2);
  DECLARE v_unmet DECIMAL(10,2);
  DECLARE v_name  VARCHAR(100);
  DECLARE v_msg   VARCHAR(200);
  DECLARE v_done  BOOLEAN DEFAULT FALSE;
  DECLARE cur CURSOR FOR
    SELECT ri.ingredient_id, ROUND(ri.required_quantity * p_servings / r.servings, 2)
    FROM   recipe_ingredient ri JOIN recipe r ON r.recipe_id = ri.recipe_id
    WHERE  ri.recipe_id = p_recipe ORDER BY ri.ingredient_id;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = TRUE;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  SET p_swaps = 0;
  IF p_servings IS NULL OR p_servings < 1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Servings must be at least 1';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM user WHERE user_id = p_user) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unknown user';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM recipe WHERE recipe_id = p_recipe AND is_active = TRUE) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Recipe does not exist or is inactive';
  END IF;

  START TRANSACTION;
  IF p_plan_id IS NOT NULL THEN
    SELECT plan_id INTO v_plan_checked FROM meal_plan
      WHERE plan_id=p_plan_id AND user_id=p_user AND recipe_id=p_recipe
        AND servings=p_servings AND NOT is_cooked FOR UPDATE;
    IF v_plan_checked IS NULL THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Meal already cooked or unavailable';
    END IF;
  END IF;
  OPEN cur;
  ing_loop: LOOP
    FETCH cur INTO v_ing, v_need;
    IF v_done THEN LEAVE ing_loop; END IF;
    CALL sp_consume(p_user, v_ing, v_need, v_unmet);
    IF v_unmet > 0 AND p_use_subst THEN
      CALL sp_cover_with_substitutes(p_user, v_ing, v_unmet, p_swaps);
    END IF;
    IF v_unmet > 0 THEN
      SELECT name INTO v_name FROM ingredient WHERE ingredient_id = v_ing;
      SET v_msg = CONCAT('Not enough ', v_name, ' to cook this recipe');
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
  END LOOP;
  CLOSE cur;

  INSERT INTO cook_log (user_id, recipe_id, servings) VALUES (p_user, p_recipe, p_servings);
  IF p_plan_id IS NOT NULL THEN
    UPDATE meal_plan SET is_cooked = TRUE WHERE plan_id = p_plan_id AND user_id = p_user;
  END IF;
  COMMIT;
END //

-- ---------------------------------------------------------------------
-- FEATURE 2: USE IT BEFORE YOU LOSE IT.
-- Ranks the recipes the user can cook (substitutes allowed) by how much
-- of the stock expiring within p_days they would rescue.
-- score = SUM over expiring ingredients of  MIN(need, expiring_qty) / expiring_qty
-- (a unit-free "share of expiring stock rescued"). CTEs + RANK() window.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_use_it_first(IN p_user INT, IN p_days INT)
BEGIN
  WITH need AS (
    SELECT r.recipe_id, ri.ingredient_id, ri.required_quantity AS need
    FROM   recipe r JOIN recipe_ingredient ri ON ri.recipe_id = r.recipe_id
    WHERE  r.is_active
  ), expiring AS (
    SELECT ingredient_id, SUM(quantity) AS qty, MIN(expiry_date) AS first_expiry
    FROM   pantry_item
    WHERE  user_id = p_user AND expiry_date BETWEEN CURDATE() AND CURDATE() + INTERVAL p_days DAY
    GROUP  BY ingredient_id
  ), scored AS (
    SELECT n.recipe_id,
           COUNT(*)                                  AS rescued,
           SUM(LEAST(n.need, e.qty) / e.qty)         AS score,
           MIN(e.first_expiry)                       AS first_expiry,
           GROUP_CONCAT(i.name ORDER BY i.name SEPARATOR ', ') AS rescued_items
    FROM   need n
    JOIN   expiring e  ON e.ingredient_id = n.ingredient_id
    JOIN   ingredient i ON i.ingredient_id = n.ingredient_id
    GROUP  BY n.recipe_id
  )
  SELECT RANK() OVER (ORDER BY s.score DESC, s.first_expiry) AS rank_no,
         r.recipe_id, r.title, r.servings, r.calories_per_serving,
         s.rescued, ROUND(s.score, 2) AS waste_score, s.first_expiry, s.rescued_items,
         NOT fn_can_cook(p_user, r.recipe_id, r.servings) AS needs_substitute
  FROM   scored s JOIN recipe r ON r.recipe_id = s.recipe_id
  WHERE  fn_can_cook_subst(p_user, r.recipe_id, r.servings)
  ORDER  BY rank_no, r.title;
END //

-- ---------------------------------------------------------------------
-- FEATURE 3: one grocery list for the whole week. Sums every uncooked
-- planned meal's ingredients, subtracts the usable stock, lists the rest.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_week_grocery_list(IN p_user INT, IN p_from DATE, IN p_to DATE, OUT p_list_id INT)
BEGIN
  DECLARE v_cnt INT DEFAULT 0;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  SELECT COUNT(*) INTO v_cnt FROM (
    SELECT ri.ingredient_id
    FROM   meal_plan mp
    JOIN   recipe r             ON r.recipe_id = mp.recipe_id
    JOIN   recipe_ingredient ri ON ri.recipe_id = mp.recipe_id
    WHERE  mp.user_id = p_user AND mp.plan_date BETWEEN p_from AND p_to AND NOT mp.is_cooked
    GROUP  BY ri.ingredient_id
    HAVING ROUND(SUM(ri.required_quantity * mp.servings / r.servings) - fn_usable_stock(p_user, ri.ingredient_id), 2) > 0
  ) t;

  IF v_cnt = 0 THEN
    SET p_list_id = NULL;
  ELSE
    START TRANSACTION;
      INSERT INTO grocery_list (user_id) VALUES (p_user);
      SET p_list_id = LAST_INSERT_ID();
      INSERT INTO grocery_list_item (grocery_list_id, ingredient_id, quantity)
      SELECT p_list_id, ri.ingredient_id,
             ROUND(SUM(ri.required_quantity * mp.servings / r.servings) - fn_usable_stock(p_user, ri.ingredient_id), 2)
      FROM   meal_plan mp
      JOIN   recipe r             ON r.recipe_id = mp.recipe_id
      JOIN   recipe_ingredient ri ON ri.recipe_id = mp.recipe_id
      WHERE  mp.user_id = p_user AND mp.plan_date BETWEEN p_from AND p_to AND NOT mp.is_cooked
      GROUP  BY ri.ingredient_id
      HAVING ROUND(SUM(ri.required_quantity * mp.servings / r.servings) - fn_usable_stock(p_user, ri.ingredient_id), 2) > 0;
    COMMIT;
  END IF;
END //
DELIMITER ;

-- ---------------------------------------------------------------------
-- VIEWS
-- ---------------------------------------------------------------------
CREATE VIEW v_plan_day_calories AS
SELECT mp.user_id, mp.plan_date,
       SUM(mp.servings * r.calories_per_serving) AS planned_kcal,
       u.daily_calorie_goal                      AS goal_kcal
FROM   meal_plan mp
JOIN   recipe r ON r.recipe_id = mp.recipe_id
JOIN   user u   ON u.user_id   = mp.user_id
GROUP  BY mp.user_id, mp.plan_date, u.daily_calorie_goal;

CREATE VIEW v_waste_monthly AS
SELECT user_id, DATE_FORMAT(wasted_on, '%Y-%m') AS month, COUNT(*) AS batches_wasted
FROM   waste_log GROUP BY user_id, DATE_FORMAT(wasted_on, '%Y-%m');

CREATE VIEW v_waste_by_ingredient AS
SELECT w.user_id, i.name AS ingredient, i.base_unit, COUNT(*) AS batches_wasted, SUM(w.quantity) AS qty_wasted
FROM   waste_log w JOIN ingredient i ON i.ingredient_id = w.ingredient_id
GROUP  BY w.user_id, i.ingredient_id, i.name, i.base_unit;

-- ---------------------------------------------------------------------

INSERT INTO substitute (ingredient_id, substitute_id, ratio) VALUES
 (12, 17, 1.00),   -- Bulgur  -> Rice
 (17, 12, 1.00),   -- Rice    -> Bulgur
 (10, 11, 1.00),   -- Parsley -> Mint
 (11, 10, 1.00),   -- Mint    -> Parsley
 (18, 19, 1.00),   -- Chicken breast -> Ground beef
 (16,  1, 1.00),   -- Lentils -> Chickpeas
 ( 8, 29, 1.00),   -- Cucumber -> Radish
 ( 7, 31, 30.00),  -- Tomato (pcs) -> Tomato paste (g)
 (32, 17, 0.50),   -- Potato (g) -> Rice (g)
 ( 5, 34, 0.80);
-- =====================================================================
-- 10_stores_and_login.sql  -  ENHANCED VERSION
-- Feature 7: stores and prices (cheapest store for a grocery list)
-- Feature 5: real login (bcrypt hashes, roles, login audit log)
-- Run AFTER 01..09.
-- =====================================================================
USE pantry_db_enhanced;







-- ---------------------------------------------------------------------
-- FEATURE 5: login. Passwords are never stored: only a bcrypt hash made
-- by PHP password_hash(). Role decides who may change prices.
-- ---------------------------------------------------------------------
ALTER TABLE user
  ADD COLUMN password_hash  VARCHAR(255) NULL,
  ADD COLUMN role           ENUM('user','admin') NOT NULL DEFAULT 'user',
  ADD COLUMN failed_logins  INT NOT NULL DEFAULT 0,
  ADD COLUMN locked_until   DATETIME NULL,
  ADD CONSTRAINT chk_user_failed CHECK (failed_logins >= 0);

CREATE TABLE login_log (
  login_id     INT          NOT NULL AUTO_INCREMENT,
  user_id      INT          NULL,                    -- NULL when the e-mail is unknown
  email_tried  VARCHAR(150) NOT NULL,
  success      BOOLEAN      NOT NULL,
  attempted_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_login_log PRIMARY KEY (login_id),
  CONSTRAINT fk_ll_user FOREIGN KEY (user_id) REFERENCES user (user_id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB;
CREATE INDEX idx_ll_time ON login_log (attempted_at);

-- ---------------------------------------------------------------------
-- FEATURE 7: stores and prices
-- A price is per PACK (pack_size in the ingredient's base unit). A shopper
-- must buy whole packs, so the cost of a list line is CEIL(qty/pack)*price.
-- ---------------------------------------------------------------------
CREATE TABLE store (
  store_id     INT          NOT NULL AUTO_INCREMENT,
  name         VARCHAR(100) NOT NULL,
  kind         ENUM('supermarket','mall','delivery') NOT NULL,
  area         VARCHAR(80)  NOT NULL,
  delivery_fee DECIMAL(6,2) NOT NULL DEFAULT 0.00,
  CONSTRAINT pk_store PRIMARY KEY (store_id),
  CONSTRAINT uq_store_name UNIQUE (name),
  CONSTRAINT chk_store_fee CHECK (delivery_fee >= 0)
) ENGINE = InnoDB;

CREATE TABLE store_price (
  store_id      INT           NOT NULL,
  ingredient_id INT           NOT NULL,
  pack_size     DECIMAL(10,2) NOT NULL,
  price         DECIMAL(10,2) NOT NULL,
  in_stock      BOOLEAN       NOT NULL DEFAULT TRUE,
  updated_on    DATE          NOT NULL DEFAULT (CURDATE()),
  source        ENUM('sample','manual') NOT NULL DEFAULT 'sample',
  CONSTRAINT pk_store_price PRIMARY KEY (store_id, ingredient_id),
  CONSTRAINT fk_sp_store FOREIGN KEY (store_id)      REFERENCES store (store_id)           ON DELETE CASCADE  ON UPDATE CASCADE,
  CONSTRAINT fk_sp_ing   FOREIGN KEY (ingredient_id) REFERENCES ingredient (ingredient_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_sp_pack  CHECK (pack_size > 0),
  CONSTRAINT chk_sp_price CHECK (price >= 0)
) ENGINE = InnoDB;
CREATE INDEX idx_sp_ing ON store_price (ingredient_id, price);

DELIMITER //

-- Only an administrator may change prices. The rule lives in the database,
-- so it holds no matter which program calls it.
CREATE PROCEDURE sp_set_price(IN p_admin INT, IN p_store INT, IN p_ing INT,
                              IN p_pack DECIMAL(10,2), IN p_price DECIMAL(10,2), IN p_in_stock BOOLEAN)
BEGIN
  IF NOT EXISTS (SELECT 1 FROM user WHERE user_id = p_admin AND role = 'admin') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Only an administrator can change prices';
  END IF;
  INSERT INTO store_price (store_id, ingredient_id, pack_size, price, in_stock, updated_on, source)
  VALUES (p_store, p_ing, p_pack, p_price, p_in_stock, CURDATE(), 'manual')
  ON DUPLICATE KEY UPDATE pack_size = p_pack, price = p_price, in_stock = p_in_stock,
                          updated_on = CURDATE(), source = 'manual';
END //

-- Total of ONE grocery list in every store, cheapest complete basket first.
-- Stores that lack an item rank after stores that have everything.
CREATE PROCEDURE sp_list_cost_by_store(IN p_list INT)
BEGIN
  WITH basket AS (
    SELECT s.store_id, s.name, s.kind, s.area, s.delivery_fee, g.quantity,
           sp.pack_size, sp.price, COALESCE(sp.in_stock, FALSE) AS ok
    FROM   store s
    CROSS  JOIN grocery_list_item g
    LEFT   JOIN store_price sp ON sp.store_id = s.store_id AND sp.ingredient_id = g.ingredient_id
    WHERE  g.grocery_list_id = p_list AND NOT g.purchased
  ), agg AS (
    SELECT store_id, name, kind, area, delivery_fee,
           COUNT(*) AS items, SUM(ok) AS found,
           COALESCE(SUM(CASE WHEN ok THEN CEIL(quantity / pack_size) * price END), 0) AS subtotal
    FROM   basket GROUP BY store_id, name, kind, area, delivery_fee
  )
  SELECT RANK() OVER (ORDER BY (found < items), subtotal + delivery_fee) AS rank_no,
         store_id, name, kind, area, items, found, items - found AS not_available,
         subtotal, delivery_fee, subtotal + delivery_fee AS total
  FROM   agg ORDER BY rank_no, name;
END //

-- "Split basket": the cheapest in-stock store for EACH item.
CREATE PROCEDURE sp_list_best_split(IN p_list INT)
BEGIN
  WITH priced AS (
    SELECT g.ingredient_id, g.quantity, s.store_id, s.name AS store_name,
           CEIL(g.quantity / sp.pack_size)                AS packs,
           CEIL(g.quantity / sp.pack_size) * sp.price     AS cost
    FROM   grocery_list_item g
    JOIN   store_price sp ON sp.ingredient_id = g.ingredient_id AND sp.in_stock
    JOIN   store s        ON s.store_id = sp.store_id
    WHERE  g.grocery_list_id = p_list AND NOT g.purchased
  ), best AS (
    SELECT priced.*, ROW_NUMBER() OVER (PARTITION BY ingredient_id ORDER BY cost, store_id) AS rn
    FROM   priced
  )
  SELECT i.name AS ingredient, i.base_unit, b.quantity, b.store_name, b.packs, b.cost
  FROM   best b JOIN ingredient i ON i.ingredient_id = b.ingredient_id
  WHERE  b.rn = 1 ORDER BY b.store_name, i.name;
END //
DELIMITER ;


USE pantry_db_enhanced;
-- SAMPLE prices (USD per pack) for the demo. An administrator replaces them with real shelf prices.
INSERT INTO store (store_id, name, kind, area, delivery_fee) VALUES
 (1, 'Carrefour (City Centre)', 'mall', 'Beirut', 0.00),
 (2, 'Spinneys', 'supermarket', 'Achrafieh', 0.00),
 (3, 'Metro Market', 'supermarket', 'Hamra', 0.00),
 (4, 'Fahed Supermarket', 'supermarket', 'Mar Elias', 0.00),
 (5, 'Toters Market', 'delivery', 'Delivery', 1.50);
INSERT INTO store_price (store_id, ingredient_id, pack_size, price, in_stock) VALUES
 (1, 1, 500, 1.48, 1),
 (1, 2, 450, 4.86, 1),
 (1, 3, 1, 0.23, 1),
 (1, 4, 10, 0.62, 1),
 (1, 5, 500, 8.04, 1),
 (1, 6, 1000, 0.64, 1),
 (1, 7, 1, 0.21, 1),
 (1, 8, 1, 0.19, 1),
 (1, 9, 1, 0.92, 1),
 (1, 10, 100, 0.70, 1),
 (1, 11, 100, 0.74, 1),
 (1, 12, 1000, 2.08, 1),
 (1, 13, 1, 0.17, 1),
 (1, 14, 6, 1.18, 1),
 (1, 15, 100, 2.03, 1),
 (1, 16, 1000, 2.34, 1),
 (1, 17, 1000, 1.83, 1),
 (1, 18, 1000, 8.20, 1),
 (1, 19, 1000, 11.30, 0),
 (1, 20, 10, 2.96, 1),
 (1, 21, 500, 1.49, 1),
 (1, 22, 200, 3.09, 1),
 (1, 23, 1000, 1.11, 1),
 (1, 24, 50, 1.49, 1),
 (1, 25, 100, 1.81, 1),
 (1, 26, 1, 0.38, 1),
 (1, 27, 1000, 2.65, 1),
 (1, 28, 100, 2.23, 0),
 (1, 29, 1, 0.09, 1),
 (1, 30, 1, 0.09, 1),
 (1, 31, 400, 1.86, 1),
 (1, 32, 1000, 1.14, 1),
 (1, 33, 1000, 1.61, 1),
 (1, 34, 200, 3.72, 1),
 (2, 1, 500, 1.84, 1),
 (2, 2, 450, 6.10, 1),
 (2, 3, 1, 0.29, 1),
 (2, 4, 10, 0.72, 1),
 (2, 5, 500, 9.28, 1),
 (2, 6, 1000, 0.69, 1),
 (2, 7, 1, 0.23, 1),
 (2, 8, 1, 0.22, 0),
 (2, 9, 1, 1.20, 1),
 (2, 10, 100, 0.81, 1),
 (2, 11, 100, 0.81, 1),
 (2, 12, 1000, 2.42, 1),
 (2, 13, 1, 0.17, 1),
 (2, 14, 6, 1.36, 1),
 (2, 15, 100, 2.53, 1),
 (2, 16, 1000, 2.68, 1),
 (2, 17, 1000, 2.01, 1),
 (2, 18, 1000, 9.25, 1),
 (2, 19, 1000, 12.65, 1),
 (2, 20, 10, 3.58, 1),
 (2, 21, 500, 1.73, 0),
 (2, 22, 200, 3.31, 1),
 (2, 23, 1000, 1.27, 1),
 (2, 24, 50, 1.59, 1),
 (2, 25, 100, 1.87, 0),
 (2, 26, 1, 0.47, 1),
 (2, 27, 1000, 2.53, 1),
 (2, 28, 100, 2.41, 1),
 (2, 29, 1, 0.12, 1),
 (2, 30, 1, 0.12, 1),
 (2, 31, 400, 1.83, 1),
 (2, 32, 1000, 1.30, 1),
 (2, 33, 1000, 2.04, 1),
 (2, 34, 200, 4.14, 1),
 (3, 1, 500, 1.59, 1),
 (3, 2, 450, 5.60, 1),
 (3, 3, 1, 0.27, 1),
 (3, 4, 10, 0.66, 1),
 (3, 5, 500, 8.44, 1),
 (3, 6, 1000, 0.61, 1),
 (3, 7, 1, 0.23, 1),
 (3, 8, 1, 0.20, 0),
 (3, 9, 1, 0.97, 1),
 (3, 10, 100, 0.67, 1),
 (3, 11, 100, 0.72, 1),
 (3, 12, 1000, 2.09, 1),
 (3, 13, 1, 0.15, 1),
 (3, 14, 6, 1.12, 1),
 (3, 15, 100, 2.33, 1),
 (3, 16, 1000, 2.71, 1),
 (3, 17, 1000, 2.02, 1),
 (3, 18, 1000, 7.67, 1),
 (3, 19, 1000, 12.12, 0),
 (3, 20, 10, 2.90, 1),
 (3, 21, 500, 1.74, 0),
 (3, 22, 200, 3.21, 1),
 (3, 23, 1000, 1.26, 1),
 (3, 24, 50, 1.38, 1),
 (3, 25, 100, 2.07, 1),
 (3, 26, 1, 0.43, 1),
 (3, 27, 1000, 2.55, 1),
 (3, 28, 100, 2.16, 1),
 (3, 29, 1, 0.10, 1),
 (3, 30, 1, 0.10, 1),
 (3, 31, 400, 1.73, 1),
 (3, 32, 1000, 1.11, 1),
 (3, 33, 1000, 1.80, 1),
 (3, 34, 200, 3.58, 1),
 (4, 1, 500, 1.56, 1),
 (4, 2, 450, 5.01, 1),
 (4, 3, 1, 0.26, 1),
 (4, 4, 10, 0.55, 1),
 (4, 5, 500, 7.95, 1),
 (4, 6, 1000, 0.58, 1),
 (4, 7, 1, 0.21, 1),
 (4, 8, 1, 0.22, 1),
 (4, 9, 1, 0.91, 1),
 (4, 10, 100, 0.70, 1),
 (4, 11, 100, 0.63, 1),
 (4, 12, 1000, 2.18, 1),
 (4, 13, 1, 0.14, 1),
 (4, 14, 6, 1.02, 1),
 (4, 15, 100, 1.79, 1),
 (4, 16, 1000, 2.58, 1),
 (4, 17, 1000, 1.94, 1),
 (4, 18, 1000, 7.70, 1),
 (4, 19, 1000, 11.08, 1),
 (4, 20, 10, 2.61, 1),
 (4, 21, 500, 1.40, 1),
 (4, 22, 200, 2.79, 0),
 (4, 23, 1000, 1.15, 1),
 (4, 24, 50, 1.45, 1),
 (4, 25, 100, 1.58, 1),
 (4, 26, 1, 0.35, 1),
 (4, 27, 1000, 2.45, 1),
 (4, 28, 100, 2.36, 1),
 (4, 29, 1, 0.10, 1),
 (4, 30, 1, 0.10, 1),
 (4, 31, 400, 1.82, 1),
 (4, 32, 1000, 1.01, 1),
 (4, 33, 1000, 1.73, 1),
 (4, 34, 200, 3.47, 1),
 (5, 1, 500, 2.02, 1),
 (5, 2, 450, 5.68, 1),
 (5, 3, 1, 0.29, 1),
 (5, 4, 10, 0.72, 0),
 (5, 5, 500, 9.48, 1),
 (5, 6, 1000, 0.80, 1),
 (5, 7, 1, 0.22, 1),
 (5, 8, 1, 0.23, 1),
 (5, 9, 1, 1.22, 1),
 (5, 10, 100, 0.86, 1),
 (5, 11, 100, 0.78, 1),
 (5, 12, 1000, 2.44, 1),
 (5, 13, 1, 0.18, 1),
 (5, 14, 6, 1.38, 0),
 (5, 15, 100, 2.47, 1),
 (5, 16, 1000, 2.84, 1),
 (5, 17, 1000, 2.26, 1),
 (5, 18, 1000, 8.35, 1),
 (5, 19, 1000, 13.80, 1),
 (5, 20, 10, 3.53, 1),
 (5, 21, 500, 1.72, 1),
 (5, 22, 200, 3.26, 1),
 (5, 23, 1000, 1.45, 1),
 (5, 24, 50, 1.63, 1),
 (5, 25, 100, 2.23, 1),
 (5, 26, 1, 0.49, 1),
 (5, 27, 1000, 3.20, 1),
 (5, 28, 100, 2.53, 1),
 (5, 29, 1, 0.13, 1),
 (5, 30, 1, 0.13, 0),
 (5, 31, 400, 2.27, 1),
 (5, 32, 1000, 1.47, 1),
 (5, 33, 1000, 2.09, 1),
 (5, 34, 200, 4.49, 1);
