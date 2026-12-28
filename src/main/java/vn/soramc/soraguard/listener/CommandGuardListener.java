package vn.soramc.soraguard.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import vn.soramc.soraguard.SoraGuardPlugin;
import vn.soramc.soraguard.config.GuardConfig;
import vn.soramc.soraguard.security.SecurityManager;

import java.util.Arrays;
import java.util.Locale;

public final class CommandGuardListener implements Listener {

    private final SoraGuardPlugin plugin;
    private final GuardConfig config;
    private final SecurityManager security;

    public CommandGuardListener(SoraGuardPlugin plugin, GuardConfig config, SecurityManager security) {
        this.plugin = plugin;
        this.config = config;
        this.security = security;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String rawMessage = event.getMessage();
        if (rawMessage == null || rawMessage.isBlank()) {
            return;
        }

        String trimmed = rawMessage.trim();
        String withoutLeadingSlash = trimmed.startsWith("/") ? trimmed.substring(1).trim() : trimmed;
        if (withoutLeadingSlash.isEmpty()) {
            return;
        }

        String[] parts = withoutLeadingSlash.split("\\s+");
        String baseCmd = normalizeCommand(parts[0]);
        String[] args = parts.length > 1 ? Arrays.copyOfRange(parts, 1, parts.length) : new String[0];

        // Owner duoc toan quyen, nhung danh dau grace window khi Owner cap quyen qua LuckPerms
        if (config.isOwner(player.getName())) {
            if (config.getPermissionCommands().contains(baseCmd)) {
                String lpTarget = extractLuckPermsTarget(args);
                if (lpTarget != null) {
                    security.markOwnerPermissionGrant(lpTarget);
                }
            }
            return;
        }

        // 1. Chan go Security Ban (pardon/unban)
        if (isBlockedSecurityUnban(baseCmd, args)) {
            event.setCancelled(true);
            player.sendMessage(config.getMsgOwnerOnly());
            security.logBlockedCommand("BLOCKED_UNBAN", player.getName(), trimmed);
            return;
        }

        // 2. Anti-OP & Anti-Escalation
        if (config.isAntiOpEnabled()) {
            if (config.getOpGrantCommands().contains(baseCmd)) {
                event.setCancelled(true);
                String target = args.length >= 1 ? args[0] : "";
                security.executeDualSecurityBan(player.getName(), target, "Tu y cap OP trai phep (" + trimmed + ")");
                return;
            }
            if (config.getOpRevokeCommands().contains(baseCmd)) {
                event.setCancelled(true);
                player.sendMessage(config.getMsgBlockedDeop());
                security.logBlockedCommand("BLOCKED_DEOP", player.getName(), trimmed);
                return;
            }
            if (config.getPermissionCommands().contains(baseCmd) && isForbiddenPermissionGrant(args)) {
                event.setCancelled(true);
                String target = extractLuckPermsTarget(args);
                security.executeDualSecurityBan(player.getName(), target, "Cap quyen ngang OP trai phep (" + trimmed + ")");
                return;
            }
        }

        // 3. Anti-Clear*
        if (config.isAntiClearEnabled() && isBlockedClear(baseCmd, args, player.getName())) {
            event.setCancelled(true);
            player.sendMessage(config.getMsgBlockedClear());
            security.logBlockedCommand("ANTI_CLEAR", player.getName(), trimmed);
            return;
        }

        // 4. Anti-Eco Wipe & Anti-PlayerPoints Wipe
        if (config.isAntiEcoWipeEnabled()) {
            if (isBlockedEcoWipe(baseCmd, args)) {
                event.setCancelled(true);
                player.sendMessage(config.getMsgBlockedEcoWipe());
                security.logBlockedCommand("ANTI_ECO_WIPE", player.getName(), trimmed);
                return;
            }
            if (isBlockedPointsWipe(baseCmd, args)) {
                event.setCancelled(true);
                player.sendMessage(config.getMsgBlockedPointsWipe());
                security.logBlockedCommand("ANTI_POINTS_WIPE", player.getName(), trimmed);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onConsoleCommand(ServerCommandEvent event) {
        String raw = event.getCommand();
        if (raw == null || raw.isBlank()) {
            return;
        }

        String trimmed = raw.trim();
        String withoutSlash = trimmed.startsWith("/") ? trimmed.substring(1).trim() : trimmed;
        if (withoutSlash.isEmpty()) {
            return;
        }

        String[] parts = withoutSlash.split("\\s+");
        String baseCmd = normalizeCommand(parts[0]);
        String[] args = parts.length > 1 ? Arrays.copyOfRange(parts, 1, parts.length) : new String[0];

        // 1. Cam TUYET DOI Console go Security Ban (kể ca /pardon, /unban, /soraguard unban)
        if (isBlockedSecurityUnban(baseCmd, args)
                || ((baseCmd.equals("soraguard") || baseCmd.equals("sg") || baseCmd.equals("guard"))
                && args.length >= 1 && args[0].equalsIgnoreCase("unban"))) {
            event.setCancelled(true);
            event.getSender().sendMessage(config.getMsgConsoleUnbanBlocked());
            security.logBlockedCommand("CONSOLE_UNBAN_BLOCKED", "CONSOLE", trimmed);
            return;
        }

        // 2. Chan Console cap OP hoac cap quyen cam (chong backdoor muon Console)
        if (config.isAntiOpEnabled() && config.isBlockConsoleEscalation()) {
            if (config.getOpGrantCommands().contains(baseCmd)) {
                String target = args.length >= 1 ? args[0] : "";
                if (!config.isOwner(target)) {
                    event.setCancelled(true);
                    security.executeDualSecurityBan("CONSOLE", target, "Console cap OP trai phep (" + trimmed + ")");
                    return;
                }
            }
            if (config.getPermissionCommands().contains(baseCmd) && isForbiddenPermissionGrant(args)) {
                String target = extractLuckPermsTarget(args);
                if (target == null || !config.isOwner(target)) {
                    event.setCancelled(true);
                    security.executeDualSecurityBan("CONSOLE", target, "Console cap quyen ngang OP trai phep (" + trimmed + ")");
                    return;
                }
            }
        }

        // 3. Optional: Chan Console clear* / eco wipe neu bat trong config
        if (config.isAntiClearEnabled() && config.isAntiClearBlockConsole() && isBlockedClear(baseCmd, args, "CONSOLE")) {
            event.setCancelled(true);
            security.logBlockedCommand("CONSOLE_ANTI_CLEAR", "CONSOLE", trimmed);
            return;
        }
        if (config.isAntiEcoWipeEnabled() && config.isAntiEcoWipeBlockConsole()) {
            if (isBlockedEcoWipe(baseCmd, args)) {
                event.setCancelled(true);
                security.logBlockedCommand("CONSOLE_ANTI_ECO_WIPE", "CONSOLE", trimmed);
                return;
            }
            if (isBlockedPointsWipe(baseCmd, args)) {
                event.setCancelled(true);
                security.logBlockedCommand("CONSOLE_ANTI_POINTS_WIPE", "CONSOLE", trimmed);
            }
        }
    }

    private boolean isBlockedSecurityUnban(String baseCmd, String[] args) {
        if (!config.getProtectedUnbanCommands().contains(baseCmd)) {
            return false;
        }
        if (args.length == 0) {
            return false;
        }
        return security.isSecurityBanned(args[0]);
    }

    private boolean isForbiddenPermissionGrant(String[] args) {
        if (args.length < 3) {
            return false;
        }
        // Kiem tra tat ca tham so de bat ca /lp user <name> permission set <node>
        // lan /lp user <name> parent set/add <group> hoac /lp group ...
        boolean isRemoving = false;
        boolean hasParentOp = false;
        boolean hasPermOp = false;

        for (int i = 0; i < args.length; i++) {
            String token = args[i].toLowerCase(Locale.ROOT);
            if (token.equals("unset") || token.equals("unsettemp") || token.equals("remove") || token.equals("removetemp")) {
                isRemoving = true;
            }
            if (token.equals("permission") || token.equals("perm")) {
                hasPermOp = true;
            }
            if (token.equals("parent")) {
                hasParentOp = true;
            }
        }
        if (isRemoving) {
            return false;
        }

        // Kiem tra node quyen cam
        for (int i = 0; i < args.length; i++) {
            String token = args[i].toLowerCase(Locale.ROOT);
            if (config.isForbiddenPermission(token)) {
                // Neu co explicit "false" ngay sau node (vd: permission set essentials.* false) thi khong phai cap quyen
                if (i + 1 < args.length && args[i + 1].equalsIgnoreCase("false")) {
                    continue;
                }
                return true;
            }
            if (hasParentOp && (token.equals("set") || token.equals("add") || token.equals("addtemp") || token.equals("settemp"))) {
                if (i + 1 < args.length && config.isForbiddenGroup(args[i + 1])) {
                    return true;
                }
            }
            if (hasPermOp && (token.equals("set") || token.equals("settemp")) && i + 1 < args.length) {
                String node = args[i + 1];
                if (config.isForbiddenPermission(node)) {
                    if (i + 2 < args.length && args[i + 2].equalsIgnoreCase("false")) {
                        continue;
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private String extractLuckPermsTarget(String[] args) {
        // /lp user <target> ...
        if (args.length >= 2 && (args[0].equalsIgnoreCase("user") || args[0].equalsIgnoreCase("u"))) {
            return args[1];
        }
        return null;
    }

    private boolean isBlockedClear(String baseCmd, String[] args, String actorName) {
        if (!config.getClearCommands().contains(baseCmd)) {
            return false;
        }
        if (config.isAntiClearBlockAll()) {
            return true;
        }
        // Che do block-all: false -> chi chan clear nguoi khac hoac * / @a / @e
        if (args.length == 0) {
            return false;
        }
        String target = args[0].toLowerCase(Locale.ROOT);
        if (target.equals("*") || target.equals("**") || target.startsWith("@") || target.equals("all")) {
            return true;
        }
        return !target.equalsIgnoreCase(actorName);
    }

    private boolean isBlockedEcoWipe(String baseCmd, String[] args) {
        if (!config.getEcoCommands().contains(baseCmd)) {
            return false;
        }
        if (args.length == 0) {
            return false;
        }
        String action = args[0].toLowerCase(Locale.ROOT);

        // Chan eco reset ...
        if (config.getEcoBlockedActions().contains(action)) {
            return true;
        }
        // Chan bat ky target nao la **, *, @a, all (vd: /eco set ** 0, /eco take ** 999999)
        for (int i = 1; i < args.length; i++) {
            if (config.getEcoBlockedTargets().contains(args[i].toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        // Chan /eco set <target> 0
        if (config.isEcoBlockSetZero() && action.equals("set") && args.length >= 3) {
            if (isZeroOrNegative(args[2])) {
                return true;
            }
        }
        return false;
    }

    private boolean isBlockedPointsWipe(String baseCmd, String[] args) {
        if (!config.getPointsCommands().contains(baseCmd)) {
            return false;
        }
        if (args.length == 0) {
            return false;
        }
        String action = args[0].toLowerCase(Locale.ROOT);

        // Chan /points reset ...
        if (config.getPointsBlockedActions().contains(action)) {
            return true;
        }
        // Chan target *, **, @a, all
        for (int i = 1; i < args.length; i++) {
            if (config.getPointsBlockedTargets().contains(args[i].toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        // Chan /points set <target> 0
        if (config.isPointsBlockSetZero() && action.equals("set") && args.length >= 3) {
            if (isZeroOrNegative(args[2])) {
                return true;
            }
        }
        return false;
    }

    private static boolean isZeroOrNegative(String rawNumber) {
        if (rawNumber == null || rawNumber.isBlank()) {
            return false;
        }
        String cleaned = rawNumber.trim().toLowerCase(Locale.ROOT)
                .replace(",", "")
                .replace("$", "");
        // Xu ly suffix k, m, b neu co (vd 0k -> 0)
        if (cleaned.endsWith("k") || cleaned.endsWith("m") || cleaned.endsWith("b")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        try {
            double value = Double.parseDouble(cleaned);
            return value <= 0.0;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    /**
     * Boc tien to namespace (vd: minecraft:op -> op, essentials:clear -> clear).
     */
    private static String normalizeCommand(String rawLabel) {
        String lower = rawLabel.toLowerCase(Locale.ROOT).trim();
        int colonIdx = lower.lastIndexOf(':');
        if (colonIdx >= 0 && colonIdx + 1 < lower.length()) {
            lower = lower.substring(colonIdx + 1);
        }
        while (lower.startsWith("/")) {
            lower = lower.substring(1);
        }
        return lower;
    }
}
