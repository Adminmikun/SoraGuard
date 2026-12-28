package vn.soramc.soraguard.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import vn.soramc.soraguard.SoraGuardPlugin;
import vn.soramc.soraguard.security.SecurityManager;
import vn.soramc.soraguard.storage.SecurityDatabase;

import java.util.Optional;

public final class SecurityBanListener implements Listener {

    private final SoraGuardPlugin plugin;
    private final SecurityManager securityManager;

    public SecurityBanListener(SoraGuardPlugin plugin, SecurityManager securityManager) {
        this.plugin = plugin;
        this.securityManager = securityManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        String name = event.getName();
        String uuid = event.getUniqueId().toString();

        // Owner luon duoc uu tien bao ve khong bao gio bi chan nham
        if (plugin.getGuardConfig().isOwner(name)) {
            return;
        }

        Optional<SecurityDatabase.BanRecord> ban = securityManager.getBan(name, uuid);
        if (ban.isPresent()) {
            String kickMsg = plugin.getGuardConfig().formatKickMessage(ban.get().reason());
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, kickMsg);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getGuardConfig().isAntiOpEnabled()) {
            return;
        }
        if (player.isOp() && !plugin.getGuardConfig().isAllowedOp(player.getName())) {
            player.setOp(false);
            securityManager.securityBanPlayer(
                    player.getName(),
                    "Phat hien OP trai phep khi dang nhap",
                    "SoraGuard-JoinGuard"
            );
        }
    }
}
