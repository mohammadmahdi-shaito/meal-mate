USE pantry_db_enhanced;
CREATE TABLE IF NOT EXISTS ai_proposal (
  proposal_id CHAR(36) PRIMARY KEY,
  user_id INT NOT NULL,
  payload LONGTEXT NOT NULL CHECK(JSON_VALID(payload)),
  preview LONGTEXT NOT NULL CHECK(JSON_VALID(preview)),
  expires_at DATETIME NOT NULL,
  status ENUM('pending','cancelled','confirmed') NOT NULL DEFAULT 'pending',
  INDEX ix_proposal_owner(user_id,status,expires_at),
  FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Invoked inside the caller's SERIALIZABLE transaction, never commit here.
-- Keep the original standalone sp_cook_recipe contract for manual cooking.
DELIMITER //


CREATE OR REPLACE PROCEDURE sp_cook_confirmed(IN p_user INT, IN p_recipe INT, IN p_servings INT,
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

  IF @@in_transaction = 0 OR p_plan_id IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Transaction and plan required'; END IF;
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

END //

DELIMITER ;
