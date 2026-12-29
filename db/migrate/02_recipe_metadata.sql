USE pantry_db_enhanced;
-- Comma-separated, normalized catalogue tags. Only reviewed labels qualify for hard restrictions.
CREATE TABLE IF NOT EXISTS recipe_metadata (
  recipe_id INT PRIMARY KEY,
  prep_minutes SMALLINT UNSIGNED NULL CHECK (prep_minutes > 0),
  cuisine VARCHAR(80),
  taste VARCHAR(200),
  difficulty VARCHAR(40),
  diets VARCHAR(255),
  free_of VARCHAR(255),
  source ENUM('verified','estimated','unknown') NOT NULL DEFAULT 'unknown',
  calorie_source ENUM('verified','estimated','unknown') NOT NULL DEFAULT 'unknown',
  FOREIGN KEY (recipe_id) REFERENCES recipe(recipe_id) ON DELETE CASCADE
) ENGINE=InnoDB;
