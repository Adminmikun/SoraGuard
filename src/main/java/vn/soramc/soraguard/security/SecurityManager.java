package vn.soramc.soraguard.security;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import vn.soramc.soraguard.SoraGuardPlugin;
import vn.soramc.soraguard.config.GuardConfig;
import vn.soramc.soraguard.notify.DiscordNotifier;
import vn.soramc.soraguard.storage.SecurityDatabase;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SecurityManager {

    private static final int COLOR_RED = 0xE74C3C;
    private static final int COLOR_ORANGE = 0xE67E22;
    private static final int COLOR_GREEN = 0x2ECC71;

    private final SoraGuardPlugin plugin;
    private final GuardConfig config;
    private final SecurityDatabase database;
    private final DiscordNotifier discord;

    // Grace window (5 giay) cho cac thao tac LuckPerms do chinh Owner thuc hien
    private final Map<String, Long> ownerGrantGrace = new ConcurrentHashMap<>();

    public SecurityManager(SoraGuardPlugin plugin,
                           GuardConfig config,
                           SecurityDatabase database,
                           DiscordNotifier discord) {
        this.plugin = plugin;
        this.config = config;
        this.database = database;
        this.discord = discord;
    }

    public void markOwnerPermissionGrant(String targetName) {
        if (targetName != null && !targetName.isBlank()) {
            ownerGrantGrace.put(targetName.trim().toLowerCase(Locale.ROOT), System.currentTimeMillis() + 5000L);
        }
    }

    public boolean hasOwnerGrantGrace(String targetName) {
        if (targetName == null || targetName.isBlank()) {
            return false;
        }
        Long expiresAt = ownerGrantGrace.get(targetName.trim().toLowerCase(Locale.ROOT));
        if (expiresAt == null) {
            return false;
        }
        if (System.currentTimeMillis() <= expiresAt) {
            return true;
        }
        ownerGrantGrace.remove(targetName.trim().toLowerCase(Locale.ROOT));
        return false;
    }

    /**
     * Phat Security Ban kep: Ban ca nguoi cap lan nguoi nhan (tru Owner).
     */
    public void executeDualSecurityBan(String actorName, String targetName, String reason) {
        boolean actorIsPlayer = actorName != null
                && !actorName.equalsIgnoreCase("CONSOLE")
                && !actorName.isBlank();

        if (actorIsPlayer && !config.isOwner(actorName)) {
            securityBanPlayer(actorName, reason + " (Nguoi cap)", "SoraGuard-Auto");
        }

        if (targetName != null && !targetName.isBlank() && !config.isOwner(targetName)) {
            securityBanPlayer(targetName, reason + " (Nguoi nhan)", actorName == null ? "SoraGuard-Auto" : actorName);
        }

        String summary = "Actor: " + actorName + " | Target: " + targetName + " | Ly do: " + reason;
        plugin.getLogger().severe("[SECURITY BAN KEP] " + summary);
        database.logAudit("DUAL_SECURITY_BAN", actorName, targetName, reason);
        discord.sendAlert("🚨 SECURITY BAN KEP - CHONG BACKDOOR / OP",
                "**Nguoi thuc hien:** `" + actorName + "`\n"
                        + "**Muc tieu:** `" + targetName + "`\n"
                        + "**Ly do:** " + reason + "\n"
                        + "**Trang thai:** Da De-OP & Security Ban (Chi Owner moi go duoc).",
                COLOR_RED);
    }

    public void securityBanPlayer(String playerName, String reason, String bannedBy) {
        if (playerName == null || playerName.isBlank() || config.isOwner(playerName)) {
            return;
        }

        String uuidStr = null;
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null) {
            uuidStr = online.getUniqueId().toString();
        } else {
            OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(playerName);
            if (cached != null) {
                uuidStr = cached.getUniqueId().toString();
            }
        }

        database.addBan(playerName, uuidStr, reason, bannedBy);

        Runnable kickAndDeop = () -> {
            Player p = Bukkit.getPlayerExact(playerName);
            if (p != null) {
                if (p.isOp()) {
                    p.setOp(false);
                }
                p.kickPlayer(config.formatKickMessage(reason));
            } else {
                OfflinePlayer off = Bukkit.getOfflinePlayerIfCached(playerName);
                if (off != null && off.isOp()) {
                    off.setOp(false);
                }
            }
        };

        if (Bukkit.isPrimaryThread()) {
            kickAndDeop.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, kickAndDeop);
        }
    }

    public boolean unbanByOwner(Player owner, String targetName) {
        if (owner == null || !config.isOwner(owner.getName())) {
            return false;
        }
        boolean removed = database.removeBan(targetName);
        if (removed) {
            database.logAudit("OWNER_UNBAN", owner.getName(), targetName, "Owner go Security Ban");
            plugin.getLogger().info("[SoraGuard] Owner " + owner.getName() + " da go Security Ban cho " + targetName);
            discord.sendAlert("✅ OWNER DA GO SECURITY BAN",
                    "**Owner:** `" + owner.getName() + "`\n**Nguoi duoc mo khoa:** `" + targetName + "`",
                    COLOR_GREEN);
        }
        return removed;
    }

    public void scanOnlineOperators() {
        if (!config.isAntiOpEnabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isOp() && !config.isAllowedOp(player.getName())) {
                String name = player.getName();
                player.setOp(false);
                String reason = "Phat hien OP trai phep ngoai danh sach (Watchdog)";
                securityBanPlayer(name, reason, "SoraGuard-Watchdog");
                database.logAudit("UNAUTHORIZED_OP_WATCHDOG", "WATCHDOG", name, reason);
                plugin.getLogger().severe("[WATCHDOG] Phat hien OP trai phep: " + name + " -> Da De-OP & Security Ban!");
                discord.sendAlert("🚨 PHAT HIEN OP TRAI PHEP (WATCHDOG)",
                        "**Tai khoan:** `" + name + "`\n**Hanh dong:** Da tu dong De-OP & Security Ban vinh vien.",
                        COLOR_RED);
            }
        }
    }

    public void logBlockedCommand(String category, String actor, String rawCommand) {
        database.logAudit(category, actor, null, rawCommand);
        plugin.getLogger().warning("[" + category + "] Da chan " + actor + " chay lenh: " + rawCommand);
        discord.sendAlert("⚠️ CHAN LENH NGUY HIEM (" + category + ")",
                "**Nguoi thuc hien:** `" + actor + "`\n**Lenh:** `" + rawCommand + "`",
                COLOR_ORANGE);
    }

    public Optional<SecurityDatabase.BanRecord> getBan(String name, String uuid) {
        return database.getBan(name, uuid);
    }

    public boolean isSecurityBanned(String name) {
        return database.isBannedByName(name);
    }

    public List<SecurityDatabase.BanRecord> getAllBans() {
        return database.getAllBans();
    }
}
