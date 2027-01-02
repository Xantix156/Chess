CREATE TABLE IF NOT EXISTS matches (
    id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0),
    game_id TEXT COLLATE BINARY NOT NULL UNIQUE CHECK (length(trim(game_id)) > 0),
    white_player_id TEXT NOT NULL CHECK (length(trim(white_player_id)) > 0),
    black_player_id TEXT NOT NULL CHECK (length(trim(black_player_id)) > 0),
    created_at TEXT NOT NULL,
    CHECK (white_player_id <> black_player_id)
);
