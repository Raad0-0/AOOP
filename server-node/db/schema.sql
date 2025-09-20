-- Create ENUM types
CREATE TYPE user_role AS ENUM ('Kid', 'Student', 'Guardian');
CREATE TYPE flashcard_audience AS ENUM ('kids', 'general_users');
CREATE TYPE note_visibility AS ENUM ('private', 'shared');

-- Users Table
CREATE TABLE users (
    user_id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role user_role NOT NULL,
    guardian_id INT DEFAULT NULL,
    grade VARCHAR(10) DEFAULT NULL,
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_guardian FOREIGN KEY (guardian_id) REFERENCES users(user_id) ON DELETE SET NULL
);

CREATE TABLE flashcards (
    flashcard_id SERIAL PRIMARY KEY,
    creator_id INT NOT NULL,
    audience flashcard_audience NOT NULL,
    question TEXT,
    question_media_url VARCHAR(255),
    answer TEXT,
    answer_media_url VARCHAR(255),
    is_shared BOOLEAN DEFAULT false,
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_creator FOREIGN KEY (creator_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT check_question_or_media CHECK (
        (question IS NOT NULL OR question_media_url IS NOT NULL) 
        AND 
        (answer IS NOT NULL OR answer_media_url IS NOT NULL)
    )
);



-- Notes Table
CREATE TABLE notes (
    note_id SERIAL PRIMARY KEY,
    creator_id INT NOT NULL,
    text_content TEXT,
    media_url VARCHAR(255),
    visibility note_visibility DEFAULT 'private',
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_note_creator FOREIGN KEY (creator_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT check_text_or_media CHECK (text_content IS NOT NULL OR media_url IS NOT NULL)
);


-- Quizzes Table
CREATE TABLE quizzes (
    quiz_id SERIAL PRIMARY KEY,
    creator_id INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT DEFAULT NULL,
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_quiz_creator FOREIGN KEY (creator_id) REFERENCES users(user_id) ON DELETE CASCADE
);


-- Quiz Questions Table
CREATE TABLE quiz_questions (
    question_id SERIAL PRIMARY KEY,
    quiz_id INT NOT NULL,
    question TEXT,
    question_media_url VARCHAR(255),
    answer TEXT,
    answer_media_url VARCHAR(255),
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes(quiz_id) ON DELETE CASCADE,
    CONSTRAINT check_question_or_media CHECK (
        (question IS NOT NULL OR question_media_url IS NOT NULL)
        AND
        (answer IS NOT NULL OR answer_media_url IS NOT NULL)
    )
);


-- Conversations Table
CREATE TABLE conversations (
    conversation_id SERIAL PRIMARY KEY,
    title VARCHAR(255) DEFAULT NULL,
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

-- Conversation Participants Table
CREATE TABLE conversation_participants (
    conversation_id INT NOT NULL,
    user_id INT NOT NULL,
    PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT fk_conv FOREIGN KEY (conversation_id) REFERENCES conversations(conversation_id) ON DELETE CASCADE,
    CONSTRAINT fk_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);


-- Messages Table
CREATE TABLE messages (
    message_id SERIAL PRIMARY KEY,
    conversation_id INT NOT NULL,
    sender_id INT NOT NULL,
    message_text TEXT NOT NULL,
    sent_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMPTZ DEFAULT NULL,
    CONSTRAINT fk_conversation FOREIGN KEY (conversation_id) REFERENCES conversations(conversation_id) ON DELETE CASCADE,
    CONSTRAINT fk_sender FOREIGN KEY (sender_id) REFERENCES users(user_id) ON DELETE CASCADE
);


-- Achievements Table
CREATE TABLE achievements (
    achievement_id SERIAL PRIMARY KEY,
    user_id INT NOT NULL,
    type VARCHAR(100) NOT NULL,
    description TEXT,
    earned_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_achievement_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- Learning Progress Table
CREATE TABLE learning_progress (
    progress_id SERIAL PRIMARY KEY,
    user_id INT NOT NULL,
    activity_type VARCHAR(100) NOT NULL,
    activity_date DATE NOT NULL,
    score INT DEFAULT NULL,
    details TEXT DEFAULT NULL,
    CONSTRAINT fk_progress_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
-- Trigger function to update updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Users table trigger
CREATE TRIGGER trg_update_users_updated_at
BEFORE UPDATE ON users
FOR EACH ROW
EXECUTE PROCEDURE update_updated_at_column();

-- Flashcards table trigger
CREATE TRIGGER trg_update_flashcards_updated_at
BEFORE UPDATE ON flashcards
FOR EACH ROW
EXECUTE PROCEDURE update_updated_at_column();

-- Notes table trigger
CREATE TRIGGER trg_update_notes_updated_at
BEFORE UPDATE ON notes
FOR EACH ROW
EXECUTE PROCEDURE update_updated_at_column();

-- Quizzes table trigger
CREATE TRIGGER trg_update_quizzes_updated_at
BEFORE UPDATE ON quizzes
FOR EACH ROW
EXECUTE PROCEDURE update_updated_at_column();

-- Quiz Questions table trigger
CREATE TRIGGER trg_update_quiz_questions_updated_at
BEFORE UPDATE ON quiz_questions
FOR EACH ROW
EXECUTE PROCEDURE update_updated_at_column();