CREATE TABLE IF NOT EXISTS match_archive (
    match_id TEXT NOT NULL PRIMARY KEY REFERENCES matches(id),
    white_name TEXT NOT NULL,
    black_name TEXT NOT NULL,
    white_elo INTEGER NOT NULL,
    black_elo INTEGER NOT NULL,
    white_search TEXT NOT NULL,
    black_search TEXT NOT NULL,
    outcome TEXT NOT NULL CHECK (outcome IN ('WHITE_WON', 'BLACK_WON', 'DRAW'))
);
