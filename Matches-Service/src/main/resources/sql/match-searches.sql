CREATE TABLE IF NOT EXISTS match_searches (
    request_id TEXT NOT NULL PRIMARY KEY,
    player_id TEXT NOT NULL,
    expires_at INTEGER NOT NULL,
    match_id TEXT REFERENCES matches(id)
);
