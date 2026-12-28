package vn.soramc.soraguard.config;

import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import vn.soramc.soraguard.SoraGuardPlugin;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class GuardConfig {

    private final SoraGuardPlugin plugin;

    private Set<String> owners = Collections.emptySet();
    private Set<String> admins = Collections.emptySet();

    private boolean antiOpEnabled;
    private boolean blockConsoleEscalation;
    private int watchdogIntervalSeconds;
    private Set<String> opGrantCommands = Collections.emptySet();
    private Set<String> opRevokeCommands = Collections.emptySet();
    private Set<String> permissionCommands = Collections.emptySet();
    private Set<String> forbiddenPermissions = Collections.emptySet();
    private Set<String> forbiddenGroups = Collections.emptySet();
    private Set<String> protectedUnbanCommands = Collections.emptySet();

    private boolean antiClearEnabled;
    private boolean antiClearBlockConsole;
    private boolean antiClearBlockAll;
    private Set<String> clearCommands = Collections.emptySet();

    private boolean antiEcoWipeEnabled;
    private boolean antiEcoWipeBlockConsole;
    private Set<String> ecoCommands = Collections.emptySet();
    private Set<String> ecoBlockedTargets = Collections.emptySet();
    private Set<String> ecoBlockedActions = Collections.emptySet();
    private boolean ecoBlockSetZero;

    private Set<String> pointsCommands = Collections.emptySet();
    private Set<String> pointsBlockedTargets = Collections.emptySet();
    private Set<String> pointsBlockedActions = Collections.emptySet();
    private boolean pointsBlockSetZero;

    private boolean discordEnabled;
    private String discordWebhookUrl;
    private String discordServerName;

    private String prefix;
    private String msgOwnerOnly;
    private String msgConsoleUnbanBlocked;
    private String msgBlockedDeop;
    private String msgBlockedClear;
    private String msgBlockedEcoWipe;
    private String msgBlockedPointsWipe;
    private String msgSecurityBanKick;

    public GuardConfig(SoraGuardPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        FileConfiguration c = plugin.getConfig();

        this.owners = toLowerSet(c.getStringList("security.owners"));
        this.admins = toLowerSet(c.getStringList("security.admins"));

        this.antiOpEnabled = c.getBoolean("anti-op.enabled", true);
        this.blockConsoleEscalation = c.getBoolean("anti-op.block-console-escalation", true);
        this.watchdogIntervalSeconds = Math.max(1, c.getInt("anti-op.watchdog-interval-seconds", 2));
        this.opGrantCommands = toLowerSet(c.getStringList("anti-op.op-grant-commands"));
        this.opRevokeCommands = toLowerSet(c.getStringList("anti-op.op-revoke-commands"));
        this.permissionCommands = toLowerSet(c.getStringList("anti-op.permission-commands"));
        this.forbiddenPermissions = toLowerSet(c.getStringList("anti-op.forbidden-permissions"));
        this.forbiddenGroups = toLowerSet(c.getStringList("anti-op.forbidden-groups"));
        this.protectedUnbanCommands = toLowerSet(c.getStringList("anti-op.protected-unban-commands"));

        this.antiClearEnabled = c.getBoolean("anti-clear.enabled", true);
        this.antiClearBlockConsole = c.getBoolean("anti-clear.block-from-console", false);
        this.antiClearBlockAll = c.getBoolean("anti-clear.block-all", true);
        this.clearCommands = toLowerSet(c.getStringList("anti-clear.commands"));

        this.antiEcoWipeEnabled = c.getBoolean("anti-eco-wipe.enabled", true);
        this.antiEcoWipeBlockConsole = c.getBoolean("anti-eco-wipe.block-from-console", false);
        this.ecoCommands = toLowerSet(c.getStringList("anti-eco-wipe.eco-commands"));
        this.ecoBlockedTargets = toLowerSet(c.getStringList("anti-eco-wipe.block-eco-targets"));
        this.ecoBlockedActions = toLowerSet(c.getStringList("anti-eco-wipe.block-eco-actions"));
        this.ecoBlockSetZero = c.getBoolean("anti-eco-wipe.block-eco-set-zero", true);

        this.pointsCommands = toLowerSet(c.getStringList("anti-eco-wipe.points-commands"));
        this.pointsBlockedTargets = toLowerSet(c.getStringList("anti-eco-wipe.block-points-targets"));
        this.pointsBlockedActions = toLowerSet(c.getStringList("anti-eco-wipe.block-points-actions"));
        this.pointsBlockSetZero = c.getBoolean("anti-eco-wipe.block-points-set-zero", true);

        this.discordEnabled = c.getBoolean("discord.enabled", false);
        this.discordWebhookUrl = c.getString("discord.webhook-url", "").trim();
        this.discordServerName = c.getString("discord.server-name", "SoraMC");

        this.prefix = color(c.getString("messages.prefix", "&8[&cSoraGuard&8] &r"));
        this.msgOwnerOnly = color(c.getString("messages.owner-only", "&cChi co Owner moi duoc dung lenh nay."));
        this.msgConsoleUnbanBlocked = color(c.getString("messages.console-unban-blocked",
                "&cConsole khong duoc phep go Security Ban!"));
        this.msgBlockedDeop = color(c.getString("messages.blocked-deop", "&cBan khong co quyen dung /deop."));
        this.msgBlockedClear = color(c.getString("messages.blocked-clear", "&cLenh clear* bi khoa boi SoraGuard."));
        this.msgBlockedEcoWipe = color(c.getString("messages.blocked-eco-wipe", "&cXoa kinh te ve 0 bi khoa boi SoraGuard."));
        this.msgBlockedPointsWipe = color(c.getString("messages.blocked-points-wipe", "&cXoa PlayerPoints ve 0 bi khoa boi SoraGuard."));
        this.msgSecurityBanKick = color(c.getString("messages.security-ban-kick",
                "&c&l[SORAGUARD - SECURITY BAN]\\n&fLy do: &e%reason%"));
    }

    public boolean isOwner(String name) {
        return name != null && owners.contains(name.toLowerCase(Locale.ROOT));
    }

    public boolean isAdmin(String name) {
        return name != null && admins.contains(name.toLowerCase(Locale.ROOT));
    }

    public boolean isAllowedOp(String name) {
        return isOwner(name) || isAdmin(name);
    }

    public boolean isForbiddenPermission(String node) {
        if (node == null || node.isBlank()) {
            return false;
        }
        String lower = node.toLowerCase(Locale.ROOT).trim();
        if (forbiddenPermissions.contains(lower)) {
            return true;
        }
        for (String forbidden : forbiddenPermissions) {
            if (forbidden.equals("*")) {
                if (lower.equals("*")) return true;
                continue;
            }
            if (forbidden.endsWith(".*")) {
                String base = forbidden.substring(0, forbidden.length() - 1); // keep trailing '.'
                if (lower.equals(forbidden) || lower.startsWith(base)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isForbiddenGroup(String group) {
        return group != null && forbiddenGroups.contains(group.toLowerCase(Locale.ROOT).trim());
    }

    private static Set<String> toLowerSet(List<String> list) {
        Set<String> set = new HashSet<>();
        if (list != null) {
            for (String item : list) {
                if (item != null && !item.isBlank()) {
                    set.add(item.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return Collections.unmodifiableSet(set);
    }

    @SuppressWarnings("deprecation")
    public static String color(String raw) {
        return ChatColor.translateAlternateColorCodes('&', raw == null ? "" : raw);
    }

    public Set<String> getOwners() { return owners; }
    public Set<String> getAdmins() { return admins; }
    public boolean isAntiOpEnabled() { return antiOpEnabled; }
    public boolean isBlockConsoleEscalation() { return blockConsoleEscalation; }
    public int getWatchdogIntervalSeconds() { return watchdogIntervalSeconds; }
    public Set<String> getOpGrantCommands() { return opGrantCommands; }
    public Set<String> getOpRevokeCommands() { return opRevokeCommands; }
    public Set<String> getPermissionCommands() { return permissionCommands; }
    public Set<String> getForbiddenPermissions() { return forbiddenPermissions; }
    public Set<String> getForbiddenGroups() { return forbiddenGroups; }
    public Set<String> getProtectedUnbanCommands() { return protectedUnbanCommands; }

    public boolean isAntiClearEnabled() { return antiClearEnabled; }
    public boolean isAntiClearBlockConsole() { return antiClearBlockConsole; }
    public boolean isAntiClearBlockAll() { return antiClearBlockAll; }
    public Set<String> getClearCommands() { return clearCommands; }

    public boolean isAntiEcoWipeEnabled() { return antiEcoWipeEnabled; }
    public boolean isAntiEcoWipeBlockConsole() { return antiEcoWipeBlockConsole; }
    public Set<String> getEcoCommands() { return ecoCommands; }
    public Set<String> getEcoBlockedTargets() { return ecoBlockedTargets; }
    public Set<String> getEcoBlockedActions() { return ecoBlockedActions; }
    public boolean isEcoBlockSetZero() { return ecoBlockSetZero; }

    public Set<String> getPointsCommands() { return pointsCommands; }
    public Set<String> getPointsBlockedTargets() { return pointsBlockedTargets; }
    public Set<String> getPointsBlockedActions() { return pointsBlockedActions; }
    public boolean isPointsBlockSetZero() { return pointsBlockSetZero; }

    public boolean isDiscordEnabled() { return discordEnabled && !discordWebhookUrl.isEmpty(); }
    public String getDiscordWebhookUrl() { return discordWebhookUrl; }
    public String getDiscordServerName() { return discordServerName; }

    public String getPrefix() { return prefix; }
    public String getMsgOwnerOnly() { return prefix + msgOwnerOnly; }
    public String getMsgConsoleUnbanBlocked() { return msgConsoleUnbanBlocked; }
    public String getMsgBlockedDeop() { return prefix + msgBlockedDeop; }
    public String getMsgBlockedClear() { return prefix + msgBlockedClear; }
    public String getMsgBlockedEcoWipe() { return prefix + msgBlockedEcoWipe; }
    public String getMsgBlockedPointsWipe() { return prefix + msgBlockedPointsWipe; }
    public String formatKickMessage(String reason) {
        return msgSecurityBanKick.replace("%reason%", reason == null ? "Vi pham bao mat" : reason);
    }
}
