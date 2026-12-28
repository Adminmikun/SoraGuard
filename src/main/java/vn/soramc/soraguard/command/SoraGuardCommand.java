package vn.soramc.soraguard.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import vn.soramc.soraguard.SoraGuardPlugin;
import vn.soramc.soraguard.config.GuardConfig;
import vn.soramc.soraguard.security.SecurityManager;
import vn.soramc.soraguard.storage.SecurityDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SoraGuardCommand implements CommandExecutor, TabCompleter {

    private final SoraGuardPlugin plugin;
    private final GuardConfig config;
    private final SecurityManager security;

    public SoraGuardCommand(SoraGuardPlugin plugin, GuardConfig config, SecurityManager security) {
        this.plugin = plugin;
        this.config = config;
        this.security = security;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Chan Console dung /soraguard unban
        if (!(sender instanceof Player player)) {
            if (args.length >= 1 && args[0].equalsIgnoreCase("unban")) {
                sender.sendMessage(config.getMsgConsoleUnbanBlocked());
                return true;
            }
            if (args.length >= 1 && args[0].equalsIgnoreCase("status")) {
                sendStatus(sender);
                return true;
            }
            sender.sendMessage(config.getMsgOwnerOnly());
            return true;
        }

        if (!config.isOwner(player.getName())) {
            player.sendMessage(config.getMsgOwnerOnly());
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "unban" -> {
                if (args.length < 2) {
                    player.sendMessage(config.getPrefix() + GuardConfig.color("&eDung: /soraguard unban <ten_player>"));
                    return true;
                }
                String target = args[1];
                if (security.unbanByOwner(player, target)) {
                    player.sendMessage(config.getPrefix() + GuardConfig.color("&aDa go Security Ban cho &f" + target + "&a."));
                } else {
                    player.sendMessage(config.getPrefix() + GuardConfig.color("&eKhong tim thay &f" + target + " &etrong danh sach Security Ban."));
                }
            }
            case "list" -> {
                List<SecurityDatabase.BanRecord> bans = security.getAllBans();
                player.sendMessage(config.getPrefix() + GuardConfig.color("&eDanh sach Security Ban (&f" + bans.size() + "&e):"));
                if (bans.isEmpty()) {
                    player.sendMessage(GuardConfig.color(" &7(Trong)"));
                } else {
                    for (SecurityDatabase.BanRecord rec : bans) {
                        player.sendMessage(GuardConfig.color(" &c- &f" + rec.displayName()
                                + " &7| Ly do: &e" + rec.reason()
                                + " &7| Luc: &f" + rec.createdAt()));
                    }
                }
            }
            case "status" -> sendStatus(player);
            case "reload" -> {
                plugin.reloadGuard();
                player.sendMessage(config.getPrefix() + GuardConfig.color("&aDa tai lai cau hinh SoraGuard."));
            }
            default -> sendHelp(player);
        }
        return true;
    }

    private void sendStatus(CommandSender sender) {
        sender.sendMessage(config.getPrefix() + GuardConfig.color("&aSoraGuard v" + plugin.getPluginMeta().getVersion()));
        sender.sendMessage(GuardConfig.color(" &7Owners: &f" + String.join(", ", config.getOwners())));
        sender.sendMessage(GuardConfig.color(" &7Admins: &f" + String.join(", ", config.getAdmins())));
        sender.sendMessage(GuardConfig.color(" &7Dang Security Ban: &c" + security.getAllBans().size()));
    }

    private void sendHelp(Player player) {
        player.sendMessage(config.getPrefix() + GuardConfig.color("&eLenh quan tri (Chi Owner):"));
        player.sendMessage(GuardConfig.color(" &7/soraguard unban <player> &f- Go Security Ban"));
        player.sendMessage(GuardConfig.color(" &7/soraguard list &f- Xem danh sach dang bi Security Ban"));
        player.sendMessage(GuardConfig.color(" &7/soraguard status &f- Xem danh sach Owner/Admin"));
        player.sendMessage(GuardConfig.color(" &7/soraguard reload &f- Tai lai config.yml"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player) || !config.isOwner(player.getName())) {
            return List.of();
        }
        if (args.length == 1) {
            List<String> subs = List.of("unban", "list", "status", "reload");
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String s : subs) {
                if (s.startsWith(prefix)) out.add(s);
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("unban")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (SecurityDatabase.BanRecord rec : security.getAllBans()) {
                if (rec.nameLower().startsWith(prefix)) {
                    out.add(rec.displayName());
                }
            }
            return out;
        }
        return List.of();
    }
}
