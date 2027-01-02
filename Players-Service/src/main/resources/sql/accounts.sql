CREATE TABLE IF NOT EXISTS accounts (
    id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0),
    username TEXT COLLATE BINARY NOT NULL UNIQUE CHECK (length(username) BETWEEN 1 AND 50),
    password_hash TEXT NOT NULL CHECK (length(trim(password_hash)) > 0),
    player_id TEXT NOT NULL UNIQUE REFERENCES players(id)
);
