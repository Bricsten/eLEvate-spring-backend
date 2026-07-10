CREATE TABLE IF NOT EXISTS chat_threads (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    user_email VARCHAR(255) NOT NULL,
    user_name VARCHAR(255) NOT NULL,
    agent_type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    summary TEXT,
    context_type VARCHAR(128),
    context_id VARCHAR(128),
    context_title VARCHAR(255),
    last_message_preview TEXT,
    last_message_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_chat_threads_user_email ON chat_threads (user_email);
CREATE INDEX IF NOT EXISTS idx_chat_threads_agent_type ON chat_threads (agent_type);
CREATE INDEX IF NOT EXISTS idx_chat_threads_status ON chat_threads (status);
CREATE INDEX IF NOT EXISTS idx_chat_threads_last_message_at ON chat_threads (last_message_at);

CREATE TABLE IF NOT EXISTS chat_messages (
    id UUID PRIMARY KEY,
    thread_id UUID NOT NULL,
    role VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    token_count INTEGER,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT fk_chat_messages_thread
        FOREIGN KEY (thread_id)
        REFERENCES chat_threads (id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_chat_messages_thread_id ON chat_messages (thread_id);
CREATE INDEX IF NOT EXISTS idx_chat_messages_created_at ON chat_messages (created_at);
