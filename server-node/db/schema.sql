-- 1) ENUM types
CREATE TYPE user_role AS ENUM ('Kid', 'Student', 'Guardian');
CREATE TYPE flashcard_audience AS ENUM ('kids', 'general_users');
CREATE TYPE note_visibility AS ENUM ('private', 'shared');

-- 2) Core: users
CREATE TABLE users (
  user_id SERIAL PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  email VARCHAR(255) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role user_role NOT NULL,
  guardian_id INT DEFAULT NULL,
  grade VARCHAR(10) DEFAULT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_guardian FOREIGN KEY (guardian_id)
    REFERENCES users(user_id) ON DELETE SET NULL
);

-- 3) Decks (owned by a user; audience default to general_users)
CREATE TABLE decks (
  deck_id SERIAL PRIMARY KEY,
  owner_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  audience flashcard_audience NOT NULL DEFAULT 'general_users',
  name TEXT NOT NULL,
  subject TEXT,
  description TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uniq_owner_name UNIQUE (owner_id, name)
);

-- 4) Flashcards (single-deck relation via deck_id; no is_shared)
CREATE TABLE flashcards (
  flashcard_id SERIAL PRIMARY KEY,
  deck_id INT REFERENCES decks(deck_id) ON DELETE SET NULL,   -- nullable for drafts/unassigned
  creator_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  audience flashcard_audience NOT NULL DEFAULT 'general_users',
  question TEXT,
  question_media_url VARCHAR(255),
  answer TEXT,
  answer_media_url VARCHAR(255),
  subject TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT check_question_or_media CHECK (
    (question IS NOT NULL OR question_media_url IS NOT NULL) AND
    (answer  IS NOT NULL OR answer_media_url   IS NOT NULL)
  )
);

-- 5) Notes
CREATE TABLE notes (
  note_id SERIAL PRIMARY KEY,
  creator_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  text_content TEXT,
  media_url VARCHAR(255),
  visibility note_visibility NOT NULL DEFAULT 'private',
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT check_text_or_media CHECK (text_content IS NOT NULL OR media_url IS NOT NULL)
);

-- 6) Quizzes
CREATE TABLE quizzes (
  quiz_id SERIAL PRIMARY KEY,
  creator_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  title VARCHAR(255) NOT NULL,
  description TEXT DEFAULT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 7) Quiz questions
-- 1) Drop old answer columns and the old constraint
ALTER TABLE quiz_questions
  DROP COLUMN IF EXISTS answer,
  DROP COLUMN IF EXISTS answer_media_url,
  DROP CONSTRAINT IF EXISTS check_question_or_media;

-- 2) Add MCQ fields
ALTER TABLE quiz_questions
  ADD COLUMN IF NOT EXISTS choices JSONB,
  ADD COLUMN IF NOT EXISTS correct_index INT;

  -- Validates choices: array of 2..8 non-empty strings (<=200 chars)
  CREATE OR REPLACE FUNCTION mcq_choices_valid(p jsonb)
  RETURNS boolean
  LANGUAGE sql
  IMMUTABLE
  AS $$
    SELECT
      jsonb_typeof(p) = 'array'
      AND jsonb_array_length(p) BETWEEN 2 AND 8
      AND NOT EXISTS (
        SELECT 1
        FROM jsonb_array_elements(p) AS e
        WHERE jsonb_typeof(e) <> 'string'
           OR length(btrim(e #>> '{}')) = 0
           OR length(e #>> '{}') > 200
      );
  $$;

-- Require prompt via text or media
ALTER TABLE quiz_questions
  ADD CONSTRAINT chk_prompt_present
  CHECK (
    (question IS NOT NULL AND length(btrim(question)) > 0)
    OR (question_media_url IS NOT NULL AND length(btrim(question_media_url)) > 0)
  );

-- Require valid choices and in-range correct_index
ALTER TABLE quiz_questions
  ADD CONSTRAINT chk_mcq_choices_valid
  CHECK (choices IS NOT NULL AND mcq_choices_valid(choices));

ALTER TABLE quiz_questions
  ADD CONSTRAINT chk_mcq_correct_index
  CHECK (correct_index IS NOT NULL AND correct_index BETWEEN 0 AND (jsonb_array_length(choices) - 1));

-- Timestamp trigger (requires set_updated_at() in your schema)
-- CREATE OR REPLACE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
-- BEGIN NEW.updated_at = NOW(); RETURN NEW; END; $$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_quiz_questions_set_updated_at ON quiz_questions;

CREATE TRIGGER trg_quiz_questions_set_updated_at
BEFORE UPDATE ON quiz_questions
FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- Performance indexes
CREATE INDEX IF NOT EXISTS idx_quizq_quiz ON quiz_questions (quiz_id);
CREATE INDEX IF NOT EXISTS idx_quizq_choices_gin
  ON quiz_questions
  USING gin ((choices) jsonb_path_ops);


-- 8) Conversations
CREATE TABLE conversations (
  conversation_id SERIAL PRIMARY KEY,
  title VARCHAR(255) DEFAULT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 9) Conversation participants
CREATE TABLE conversation_participants (
  conversation_id INT NOT NULL REFERENCES conversations(conversation_id) ON DELETE CASCADE,
  user_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  PRIMARY KEY (conversation_id, user_id)
);

-- 10) Messages
CREATE TABLE messages (
  message_id SERIAL PRIMARY KEY,
  conversation_id INT NOT NULL REFERENCES conversations(conversation_id) ON DELETE CASCADE,
  sender_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  message_text TEXT NOT NULL,
  sent_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at TIMESTAMPTZ DEFAULT NULL
);

-- 11) Achievements
CREATE TABLE achievements (
  achievement_id SERIAL PRIMARY KEY,
  user_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  type VARCHAR(100) NOT NULL,
  description TEXT,
  earned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 12) Learning progress
CREATE TABLE learning_progress (
  progress_id SERIAL PRIMARY KEY,
  user_id INT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
  activity_type VARCHAR(100) NOT NULL,
  activity_date DATE NOT NULL,
  score INT DEFAULT NULL,
  details TEXT DEFAULT NULL
);

-- 13) Reusable trigger function for updated_at
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
  NEW.updated_at = NOW();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 14) Audience consistency: deck vs card
CREATE OR REPLACE FUNCTION enforce_card_deck_audience()
RETURNS TRIGGER AS $$
DECLARE v_deck_aud flashcard_audience;
BEGIN
  IF NEW.deck_id IS NULL THEN
    RETURN NEW;
  END IF;
  SELECT audience INTO v_deck_aud FROM decks WHERE deck_id = NEW.deck_id;
  IF v_deck_aud IS DISTINCT FROM NEW.audience THEN
    RAISE EXCEPTION 'Deck % audience % does not match flashcard audience %',
      NEW.deck_id, v_deck_aud, NEW.audience;
  END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 15) Triggers to maintain updated_at on modification
CREATE TRIGGER trg_users_set_updated_at
BEFORE UPDATE ON users
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_decks_set_updated_at
BEFORE UPDATE ON decks
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_flashcards_set_updated_at
BEFORE UPDATE ON flashcards
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_notes_set_updated_at
BEFORE UPDATE ON notes
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_quizzes_set_updated_at
BEFORE UPDATE ON quizzes
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_quiz_questions_set_updated_at
BEFORE UPDATE ON quiz_questions
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- 16) Trigger to enforce audience match when assigning a card to a deck
CREATE TRIGGER trg_enforce_card_deck_audience
BEFORE INSERT OR UPDATE ON flashcards
FOR EACH ROW EXECUTE FUNCTION enforce_card_deck_audience();

-- 17) Helpful indexes
-- Flashcards common filters
CREATE INDEX IF NOT EXISTS idx_flashcards_creator ON flashcards (creator_id);
CREATE INDEX IF NOT EXISTS idx_flashcards_deck ON flashcards (deck_id);
CREATE INDEX IF NOT EXISTS idx_flashcards_audience ON flashcards (audience);
CREATE INDEX IF NOT EXISTS idx_flashcards_updated_at ON flashcards (updated_at);

-- Decks listing
CREATE INDEX IF NOT EXISTS idx_decks_owner ON decks (owner_id);
CREATE INDEX IF NOT EXISTS idx_decks_audience ON decks (audience);

-- Conversations/messages
CREATE INDEX IF NOT EXISTS idx_messages_conv ON messages (conversation_id);
CREATE INDEX IF NOT EXISTS idx_messages_conv_sent ON messages (conversation_id, sent_at DESC);

-- Participants lookup
CREATE INDEX IF NOT EXISTS idx_participants_user ON conversation_participants (user_id);

-- Learning progress ordering
CREATE INDEX IF NOT EXISTS idx_learning_progress_user_date ON learning_progress (user_id, activity_date DESC);