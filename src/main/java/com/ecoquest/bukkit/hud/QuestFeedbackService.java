package com.ecoquest.bukkit.hud;

import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.config.EcoQuestConfig;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Provides polished in-game feedback: auto-hiding progress BossBar, completion Title, and UI sounds.
 */
public final class QuestFeedbackService {
    private final EcoQuestPlugin plugin;
    private final Map<UUID, ActiveBossBar> activeBars = new ConcurrentHashMap<>();

    public QuestFeedbackService(EcoQuestPlugin plugin) {
        this.plugin = plugin;
    }

    public void playClick(Player player) {
        playSound(player, Sound.UI_BUTTON_CLICK, 0.7f, 1.15f);
    }

    public void playTabSwitch(Player player) {
        playSound(player, Sound.ITEM_BOOK_PAGE_TURN, 0.9f, 1.1f);
    }

    public void playClose(Player player) {
        playSound(player, Sound.BLOCK_CHEST_CLOSE, 0.6f, 1.25f);
    }

    public void playDeny(Player player) {
        playSound(player, Sound.ENTITY_VILLAGER_NO, 0.8f, 0.95f);
    }

    public void playReroll(Player player) {
        playSound(player, Sound.ENTITY_ENDER_EYE_LAUNCH, 0.7f, 1.3f);
    }

    public void playClaim(Player player) {
        playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.75f, 1.45f);
        playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.85f, 1.2f);
    }

    public void onProgress(Player player, String questName, int progress, int target, boolean completedNow) {
        if (player == null || !player.isOnline()) {
            return;
        }
        EcoQuestConfig config = plugin.ecoConfig();
        if (completedNow) {
            playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.1f);
            if (config.titleOnComplete()) {
                Component title = plugin.messageService().parseRich("<gradient:#10b981:#f59e0b><bold>✦ HOÀN THÀNH ✦</bold></gradient>");
                Component subtitle = plugin.messageService().parseRich("<yellow>" + questName + "</yellow> <dark_gray>·</dark_gray> <gray>Gõ <green>/quest</green> nhận thưởng</gray>");
                player.showTitle(Title.title(
                        title,
                        subtitle,
                        Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2600), Duration.ofMillis(450))
                ));
            }
        } else {
            playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.35f);
        }

        if (config.bossbarEnabled() && target > 0) {
            showProgressBossBar(player, questName, progress, target, completedNow, config.bossbarDurationSeconds());
        }
    }

    private void showProgressBossBar(Player player, String questName, int progress, int target, boolean completedNow, int durationSeconds) {
        UUID uuid = player.getUniqueId();
        float fraction = Math.max(0f, Math.min(1f, progress / (float) target));
        int pct = Math.round(fraction * 100f);

        BossBar.Color color = completedNow
                ? BossBar.Color.GREEN
                : (fraction >= 0.5f ? BossBar.Color.YELLOW : BossBar.Color.BLUE);

        String label = completedNow
                ? "<green><bold>✔ " + questName + "</bold></green> <dark_gray>·</dark_gray> <gold>Sẵn sàng nhận thưởng!</gold>"
                : "<gradient:#34d399:#fbbf24>" + questName + "</gradient> <dark_gray>┃</dark_gray> <white>" + progress + "/" + target + "</white> <gray>(" + pct + "%)</gray>";
        Component name = plugin.messageService().parseRich(label);

        ActiveBossBar existing = activeBars.get(uuid);
        if (existing != null) {
            if (existing.hideTask != null) {
                existing.hideTask.cancel();
            }
            existing.bar.name(name);
            existing.bar.progress(fraction);
            existing.bar.color(color);
            BukkitTask hideTask = scheduleHide(uuid, durationSeconds);
            activeBars.put(uuid, new ActiveBossBar(existing.bar, hideTask));
            return;
        }

        BossBar bar = BossBar.bossBar(name, fraction, color, BossBar.Overlay.NOTCHED_10);
        player.showBossBar(bar);
        BukkitTask hideTask = scheduleHide(uuid, durationSeconds);
        activeBars.put(uuid, new ActiveBossBar(bar, hideTask));
    }

    private BukkitTask scheduleHide(UUID uuid, int durationSeconds) {
        long delayTicks = Math.max(1, durationSeconds) * 20L;
        return Bukkit.getScheduler().runTaskLater(plugin, () -> clearPlayer(uuid), delayTicks);
    }

    public void clearPlayer(UUID uuid) {
        ActiveBossBar active = activeBars.remove(uuid);
        if (active == null) {
            return;
        }
        if (active.hideTask != null) {
            active.hideTask.cancel();
        }
        Player online = Bukkit.getServer() != null ? Bukkit.getPlayer(uuid) : null;
        if (online != null) {
            online.hideBossBar(active.bar);
        }
    }

    public void clearAll() {
        for (UUID uuid : activeBars.keySet().toArray(UUID[]::new)) {
            clearPlayer(uuid);
        }
    }

    private void playSound(Player player, Sound sound, float volume, float pitch) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!plugin.ecoConfig().soundsEnabled()) {
            return;
        }
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    private record ActiveBossBar(BossBar bar, BukkitTask hideTask) {
    }
}
