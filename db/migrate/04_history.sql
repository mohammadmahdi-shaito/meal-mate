USE pantry_db_enhanced;
-- One conversation per account. Each row stores a complete request and answer pair.
CREATE TABLE IF NOT EXISTS ai_message (
  message_id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id INT NOT NULL,
  prompt TEXT NOT NULL,
  result LONGTEXT NOT NULL CHECK(JSON_VALID(result)),
  proposal_id CHAR(36),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX ix_message_owner(user_id,message_id),
  INDEX ix_message_created(created_at),
  FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE,
  FOREIGN KEY (proposal_id) REFERENCES ai_proposal(proposal_id) ON DELETE SET NULL
) ENGINE=InnoDB;
