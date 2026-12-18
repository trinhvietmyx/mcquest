CREATE TABLE IF NOT EXISTS schema_migrations (
    version INTEGER PRIMARY KEY,
    applied_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS player_profiles (
    player_uuid TEXT PRIMARY KEY,
    player_name TEXT NOT NULL,
    streak_count INTEGER NOT NULL DEFAULT 0,
    best_streak INTEGER NOT NULL DEFAULT 0,
    last_completed_daily_cycle TEXT,
    total_completed INTEGER NOT NULL DEFAULT 0,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS player_quests (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    player_uuid TEXT NOT NULL,
    cycle_key TEXT NOT NULL,
    cycle_type TEXT NOT NULL,
    quest_id TEXT NOT NULL,
    difficulty TEXT NOT NULL,
    objective_type TEXT NOT NULL,
    target_key TEXT NOT NULL,
    target_amount INTEGER NOT NULL,
    progress INTEGER NOT NULL DEFAULT 0,
    status TEXT NOT NULL,
    claim_token TEXT,
    assigned_at TEXT NOT NULL,
    completed_at TEXT,
    claimed_at TEXT,
    UNIQUE(player_uuid, cycle_key, quest_id)
);

CREATE INDEX IF NOT EXISTS idx_player_quests_lookup
    ON player_quests(player_uuid, cycle_key, status);

CREATE TABLE IF NOT EXISTS player_cycle_state (
    player_uuid TEXT NOT NULL,
    cycle_key TEXT NOT NULL,
    rerolls_used INTEGER NOT NULL DEFAULT 0,
    claims_count INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(player_uuid, cycle_key)
);

CREATE TABLE IF NOT EXISTS reward_ledger (
    claim_token TEXT PRIMARY KEY,
    player_uuid TEXT NOT NULL,
    player_name TEXT NOT NULL,
    quest_row_id INTEGER NOT NULL,
    quest_id TEXT NOT NULL,
    cycle_key TEXT NOT NULL,
    money_amount REAL NOT NULL,
    items_summary TEXT NOT NULL,
    commands_summary TEXT NOT NULL,
    status TEXT NOT NULL,
    error_message TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_reward_ledger_status
    ON reward_ledger(status, created_at);
