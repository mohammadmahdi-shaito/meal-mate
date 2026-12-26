USE pantry_db_enhanced;
-- Optional local development data ONLY. Fresh database required.
INSERT INTO user (user_id, name, email, daily_calorie_goal) VALUES
 (1, 'Rami Haddad',  'demo.1@mealmate.test',   2200),
 (2, 'Lina Khoury',  'demo.2@mealmate.test', 1800),
 (3, 'Karim Nassar', 'demo.3@mealmate.test',  2500),
 (4, 'Maya Saleh',   'demo.4@mealmate.test',    1600),
 (6, 'Nour Assaf',   'demo.5@mealmate.test',  1900);
INSERT INTO user (user_id, name, email) VALUES
 (5, 'Hadi Fares',   'demo.6@mealmate.test');

-- ---------------------------------------------------------------------
-- INGREDIENTS (Milk and Butter are intentionally unused by any recipe)
-- ---------------------------------------------------------------------

INSERT INTO pantry_item (user_id, ingredient_id, quantity, expiry_date) VALUES
 -- User 1 Rami: can cook Hummus and Foul; parsley batch is already expired
 (1,  1, 250, DATE_ADD(CURDATE(), INTERVAL 60 DAY)),
 (1,  1, 200, DATE_ADD(CURDATE(), INTERVAL 5 DAY)),    -- 2nd chickpea batch
 (1,  2, 300, DATE_ADD(CURDATE(), INTERVAL 90 DAY)),
 (1,  3,   3, DATE_ADD(CURDATE(), INTERVAL 2 DAY)),    -- expiring soon
 (1,  4,  10, DATE_ADD(CURDATE(), INTERVAL 20 DAY)),
 (1,  5, 750, NULL),
 (1,  6,1000, NULL),
 (1, 21, 400, DATE_ADD(CURDATE(), INTERVAL 200 DAY)),
 (1, 25,  50, NULL),
 (1, 20,   2, DATE_ADD(CURDATE(), INTERVAL 1 DAY)),    -- expiring soon
 (1,  7,   4, DATE_ADD(CURDATE(), INTERVAL 3 DAY)),    -- expiring soon
 (1, 13,   2, DATE_ADD(CURDATE(), INTERVAL 14 DAY)),
 (1, 10,  50, DATE_SUB(CURDATE(), INTERVAL 2 DAY)),    -- expired
 (1, 17,1000, NULL),
 (1, 16, 200, NULL),
 -- User 2 Lina: has everything for Fattoush
 (2,  7,   6, DATE_ADD(CURDATE(), INTERVAL 4 DAY)),
 (2,  8,   3, DATE_ADD(CURDATE(), INTERVAL 3 DAY)),
 (2,  9,   1, DATE_ADD(CURDATE(), INTERVAL 2 DAY)),
 (2, 29,   5, DATE_ADD(CURDATE(), INTERVAL 5 DAY)),
 (2, 14,   6, DATE_ADD(CURDATE(), INTERVAL 3 DAY)),
 (2, 15, 100, NULL),
 (2,  5, 500, NULL),
 (2,  3,   2, DATE_ADD(CURDATE(), INTERVAL 6 DAY)),
 (2, 11,  30, DATE_ADD(CURDATE(), INTERVAL 1 DAY)),
 (2, 20,  12, DATE_ADD(CURDATE(), INTERVAL 10 DAY)),
 -- User 3 Karim: has everything for Chicken Shawarma Wrap
 (3, 18,1000, DATE_ADD(CURDATE(), INTERVAL 2 DAY)),
 (3, 14,   8, DATE_ADD(CURDATE(), INTERVAL 4 DAY)),
 (3,  4,   6, DATE_ADD(CURDATE(), INTERVAL 15 DAY)),
 (3, 27, 500, DATE_ADD(CURDATE(), INTERVAL 7 DAY)),
 (3,  3,   4, DATE_ADD(CURDATE(), INTERVAL 9 DAY)),
 (3, 25,  20, NULL),
 (3,  7,   5, DATE_ADD(CURDATE(), INTERVAL 5 DAY)),
 (3,  6, 500, NULL),
 -- User 4 Maya: missing only zaatar for Manakish
 (4, 23,2000, NULL),
 (4, 24,  20, DATE_ADD(CURDATE(), INTERVAL 120 DAY)),
 (4,  5, 300, NULL),
 (4,  6, 200, NULL),
 -- User 5 Hadi: empty pantry (edge case)
 -- User 6 Nour: has everything for Lentil Soup
 (6, 16, 500, NULL),
 (6, 13,   5, DATE_ADD(CURDATE(), INTERVAL 20 DAY)),
 (6, 30,   3, DATE_ADD(CURDATE(), INTERVAL 6 DAY)),
 (6, 25,  15, NULL),
 (6,  3,   1, DATE_ADD(CURDATE(), INTERVAL 3 DAY)),
 (6,  5, 200, NULL),
 (6,  6, 300, NULL);

-- ---------------------------------------------------------------------
-- GROCERY_LIST and GROCERY_LIST_ITEM
-- ---------------------------------------------------------------------
INSERT INTO grocery_list (grocery_list_id, user_id, created_at, is_active) VALUES
 (1, 1, '2026-11-20 10:15:00', TRUE),   -- old, finished list
 (2, 1, '2026-12-05 18:30:00', TRUE),
 (3, 2, '2026-12-01 09:00:00', TRUE),
 (4, 3, '2026-12-08 12:00:00', TRUE),
 (5, 4, '2026-12-09 17:45:00', TRUE),
 (6, 6, '2026-11-28 08:20:00', TRUE);

INSERT INTO grocery_list_item (grocery_list_id, ingredient_id, quantity, purchased) VALUES
 (1,  2, 300, TRUE),  (1,  1, 200, TRUE),
 (2, 20,   2, FALSE), (2, 26,   1, FALSE), (2, 16,  50, FALSE),
 (3, 18, 600, FALSE), (3,  4,   4, FALSE), (3, 27, 150, TRUE),
 (4, 12,  60, FALSE), (4, 10, 150, FALSE), (4, 11,  20, FALSE),
 (5, 22,  80, FALSE),
 (6, 17, 200, TRUE),  (6, 13,   3, TRUE);

UPDATE grocery_list SET is_active=FALSE WHERE grocery_list_id=1;

INSERT INTO waste_log (user_id, ingredient_id, quantity, expiry_date, wasted_on) VALUES
 (1,  7, 3, CURDATE() - INTERVAL 150 DAY, CURDATE() - INTERVAL 148 DAY),
 (1, 27,200,CURDATE() - INTERVAL 140 DAY, CURDATE() - INTERVAL 139 DAY),
 (1,  9, 1, CURDATE() - INTERVAL 125 DAY, CURDATE() - INTERVAL 124 DAY),
 (1,  7, 2, CURDATE() - INTERVAL 118 DAY, CURDATE() - INTERVAL 117 DAY),
 (1, 10,50, CURDATE() - INTERVAL  98 DAY, CURDATE() - INTERVAL  97 DAY),
 (1, 27,150,CURDATE() - INTERVAL  95 DAY, CURDATE() - INTERVAL  94 DAY),
 (1,  8, 2, CURDATE() - INTERVAL  90 DAY, CURDATE() - INTERVAL  89 DAY),
 (1,  7, 4, CURDATE() - INTERVAL  70 DAY, CURDATE() - INTERVAL  69 DAY),
 (1, 11,30, CURDATE() - INTERVAL  66 DAY, CURDATE() - INTERVAL  65 DAY),
 (1, 18,300,CURDATE() - INTERVAL  62 DAY, CURDATE() - INTERVAL  61 DAY),
 (1, 27,250,CURDATE() - INTERVAL  41 DAY, CURDATE() - INTERVAL  40 DAY),
 (1,  9, 1, CURDATE() - INTERVAL  38 DAY, CURDATE() - INTERVAL  37 DAY),
 (1,  7, 2, CURDATE() - INTERVAL  20 DAY, CURDATE() - INTERVAL  19 DAY),
 (1, 10,40, CURDATE() - INTERVAL  12 DAY, CURDATE() - INTERVAL  11 DAY),
 (2,  7, 2, CURDATE() - INTERVAL  60 DAY, CURDATE() - INTERVAL  59 DAY),
 (2, 27,200,CURDATE() - INTERVAL  33 DAY, CURDATE() - INTERVAL  32 DAY),
 (3, 18,400,CURDATE() - INTERVAL  25 DAY, CURDATE() - INTERVAL  24 DAY);

-- a few past cooked meals (for the "meals cooked" figure)
INSERT INTO cook_log (user_id, recipe_id, servings, cooked_at) VALUES
 (1, 1, 4, NOW() - INTERVAL 20 DAY), (1, 4, 4, NOW() - INTERVAL 13 DAY),
 (1, 2, 4, NOW() - INTERVAL  9 DAY), (1, 6, 6, NOW() - INTERVAL  4 DAY),
 (2, 3, 4, NOW() - INTERVAL 10 DAY);

-- a meal plan for Rami (user 1) for the current week (Mon..Sun)
SET @mon = CURDATE() - INTERVAL WEEKDAY(CURDATE()) DAY;
INSERT INTO meal_plan (user_id, plan_date, meal_type, recipe_id, servings) VALUES
 (1, @mon,                  'lunch',  1, 4),
 (1, @mon,                  'dinner', 4, 4),
 (1, @mon + INTERVAL 1 DAY, 'lunch',  2, 4),
 (1, @mon + INTERVAL 1 DAY, 'dinner', 6, 6),
 (1, @mon + INTERVAL 2 DAY, 'lunch',  3, 4),
 (1, @mon + INTERVAL 2 DAY, 'dinner', 5, 4),
 (1, @mon + INTERVAL 4 DAY, 'dinner', 4, 4),
 (1, @mon + INTERVAL 5 DAY, 'lunch',  1, 4);

INSERT INTO user (user_id, name, email, daily_calorie_goal, role) VALUES (7, 'Pantry Admin', 'demo.admin@mealmate.test', 2000, 'admin');
-- demo password for every account: Pantry#2026  (only the bcrypt hash is stored)
UPDATE user SET password_hash = '$2y$10$i.0x/3MfbE3B8sCo/jfPu.5emwxJUVT3Tff2CkMP2dq9X6GL2rHfu' WHERE user_id = 1;
UPDATE user SET password_hash = '$2y$10$JqvHas7IxbXoFKHcaYxpRe7Hf2B6HDr1xoaVTyFg4KW8yyR/ALZCK' WHERE user_id = 2;
UPDATE user SET password_hash = '$2y$10$jA0UWx6PYrRaoVxki0LcoOd84ybyV.AQjWNQCL78fHIyd6xpkL1Iq' WHERE user_id = 3;
UPDATE user SET password_hash = '$2y$10$tUpqrxW6ezkLu4/lqQCqcepCjBZJBkC0qZJSrVxFiasLci3BOVjf6' WHERE user_id = 4;
UPDATE user SET password_hash = '$2y$10$hFpEwlkflTYoMW9xQPlstOtyuHsVr0OGpd7iW4aDja15OiRKN.KtS' WHERE user_id = 5;
UPDATE user SET password_hash = '$2y$10$zBU3j1E3tueKku.K/c088e7AI6IpV7ROElYcTFMoXrWjSMfqG/81C' WHERE user_id = 6;
UPDATE user SET password_hash = '$2y$10$a3y.Wf5gr0iY4xKxY6Byf.S01SqWmB3.W4.nDLq5bsZ4xOCrM9ibi' WHERE user_id = 7;
