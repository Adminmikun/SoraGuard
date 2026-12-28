package vn.soramc.soraguard.hook;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.node.NodeAddEvent;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import vn.soramc.soraguard.SoraGuardPlugin;
import vn.soramc.soraguard.config.GuardConfig;
import vn.soramc.soraguard.security.SecurityManager;

import java.util.UUID;

public final class LuckPermsHook {

    private final SoraGuardPlugin plugin;
    private final GuardConfig config;
    private final SecurityManager security;
    private EventSubscription<NodeAddEvent> subscription;

    public LuckPermsHook(SoraGuardPlugin plugin, GuardConfig config, SecurityManager security) {
        this.plugin = plugin;
        this.config = config;
        this.security = security;
    }

    public void register() {
        LuckPerms lp = LuckPermsProvider.get();
        this.subscription = lp.getEventBus().subscribe(plugin, NodeAddEvent.class, this::onNodeAdd);
    }

    public void unregister() {
        if (subscription != null) {
            subscription.close();
            subscription = null;
        }
    }

    private void onNodeAdd(NodeAddEvent event) {
        if (!config.isAntiOpEnabled()) {
            return;
        }
        if (!event.isUser()) {
            return;
        }
        Node node = event.getNode();
        // Bo qua node gia tri false (tuoc quyen)
        if (!node.getValue()) {
            return;
        }
        String key = node.getKey();
        if (!config.isForbiddenPermission(key)) {
            return;
        }

        User user = (User) event.getTarget();
        String username = user.getUsername();
        UUID uuid = user.getUniqueId();

        // Owner luon duoc phep
        if (username != null && config.isOwner(username)) {
            return;
        }
        // Neu chinh Owner vua chay lenh /lp cap quyen cho nguoi nay trong 5s gan nhat -> cho qua
        if (username != null && security.hasOwnerGrantGrace(username)) {
            return;
        }

        // Go ngay node quyen doc hai khoi LuckPerms
        LuckPerms lp = LuckPermsProvider.get();
        lp.getUserManager().modifyUser(uuid, u -> u.data().remove(node));

        String targetLabel = (username != null && !username.isBlank()) ? username : uuid.toString();
        security.securityBanPlayer(
                targetLabel,
                "Phat hien them quyen ngang OP trai phep qua LuckPerms (" + key + ")",
                "SoraGuard-LP-Hook"
        );
        plugin.getLogger().severe("[LP-HOOK] Da go node '" + key + "' va Security Ban tai khoan: " + targetLabel);
    }
}
