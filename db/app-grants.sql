-- Run after creating 'mealmate_app'@'localhost'. For Docker, replace host with '%'
-- (DB is not exposed beyond loopback/private network).
GRANT SELECT, INSERT, UPDATE ON pantry_db_enhanced.user TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT ON pantry_db_enhanced.ingredient TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON pantry_db_enhanced.recipe TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT ON pantry_db_enhanced.recipe_ingredient TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON pantry_db_enhanced.pantry_item TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON pantry_db_enhanced.grocery_list TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON pantry_db_enhanced.grocery_list_item TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON pantry_db_enhanced.meal_plan TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.substitute TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.store TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.store_price TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.cook_log TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.waste_log TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT ON pantry_db_enhanced.login_log TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.v_user_pantry TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.v_usable_stock TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.v_recipe_summary TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.v_plan_day_calories TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.v_waste_monthly TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.v_waste_by_ingredient TO 'mealmate_app'@'localhost';
GRANT EXECUTE ON pantry_db_enhanced.* TO 'mealmate_app'@'localhost';
GRANT SELECT ON pantry_db_enhanced.recipe_metadata TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON pantry_db_enhanced.ai_proposal TO 'mealmate_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON pantry_db_enhanced.ai_message TO 'mealmate_app'@'localhost';
GRANT DELETE ON pantry_db_enhanced.ai_proposal TO 'mealmate_app'@'localhost';
