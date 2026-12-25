CREATE TABLE IF NOT EXISTS player_preferences (
    player_uuid TEXT PRIMARY KEY,
    sound_enabled INTEGER NOT NULL DEFAULT 1,
    bossbar_enabled INTEGER NOT NULL DEFAULT 1,
    updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_player_profiles_streak_top
    ON player_profiles(streak_count DESC, best_streak DESC, total_completed DESC);

CREATE INDEX IF NOT EXISTS idx_player_profiles_completed_top
    ON player_profiles(total_completed DESC, streak_count DESC, best_streak DESC);
