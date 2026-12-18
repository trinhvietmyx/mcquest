package com.mcquest.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bounded LRU tracker for player-placed blocks to prevent place-then-break farming exploits.
 */
public final class PlacedBlockTracker {
    private int maxEntries;
    private final Map<BlockPosKey, Boolean> placedBlocks;

    public PlacedBlockTracker(int maxEntries) {
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be > 0");
        }
        this.maxEntries = maxEntries;
        this.placedBlocks = new LinkedHashMap<>(Math.min(maxEntries, 1024), 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<BlockPosKey, Boolean> eldest) {
                return size() > PlacedBlockTracker.this.maxEntries;
            }
        };
    }

    public synchronized void setMaxEntries(int maxEntries) {
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be > 0");
        }
        this.maxEntries = maxEntries;
        var it = placedBlocks.entrySet().iterator();
        while (placedBlocks.size() > this.maxEntries && it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    public synchronized int maxEntries() {
        return maxEntries;
    }

    public synchronized void markPlaced(String worldName, int x, int y, int z) {
        placedBlocks.put(new BlockPosKey(worldName, x, y, z), Boolean.TRUE);
    }

    public synchronized boolean consumeIfPlaced(String worldName, int x, int y, int z) {
        return placedBlocks.remove(new BlockPosKey(worldName, x, y, z)) != null;
    }

    /**
     * Atomically shifts tracked coordinates for blocks moved by a piston.
     * Uses two passes so adjacent blocks in a push chain do not clobber each other.
     */
    public synchronized void shiftMovedBlocks(String worldName, List<BlockPosKey> movedBlocks, int dx, int dy, int dz) {
        if (movedBlocks == null || movedBlocks.isEmpty()) {
            return;
        }
        List<BlockPosKey> shifted = new ArrayList<>();
        for (BlockPosKey key : movedBlocks) {
            if (placedBlocks.remove(key) != null) {
                shifted.add(new BlockPosKey(worldName, key.x() + dx, key.y() + dy, key.z() + dz));
            }
        }
        for (BlockPosKey dest : shifted) {
            placedBlocks.put(dest, Boolean.TRUE);
        }
    }

    public synchronized boolean isPlaced(String worldName, int x, int y, int z) {
        return placedBlocks.containsKey(new BlockPosKey(worldName, x, y, z));
    }

    public synchronized int size() {
        return placedBlocks.size();
    }

    public synchronized void clear() {
        placedBlocks.clear();
    }

    public record BlockPosKey(String world, int x, int y, int z) {
    }
}
