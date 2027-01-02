CREATE TABLE IF NOT EXISTS rating_awards (
    match_id TEXT NOT NULL PRIMARY KEY,
    winner_id TEXT NOT NULL REFERENCES players(id),
    loser_id TEXT NOT NULL REFERENCES players(id),
    points INTEGER NOT NULL CHECK (points IN (50, 100)),
    CHECK (winner_id <> loser_id)
);
