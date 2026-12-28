package vn.soramc.soraguard;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import vn.soramc.soraguard.command.SoraGuardCommand;
import vn.soramc.soraguard.config.GuardConfig;
import vn.soramc.soraguard.hook.LuckPermsHook;
import vn.soramc.soraguard.listener.CommandGuardListener;
import vn.soramc.soraguard.listener.SecurityBanListener;
import vn.soramc.soraguard.notify.DiscordNotifier;
import vn.soramc.soraguard.security.SecurityManager;
import vn.soramc.soraguard.storage.SecurityDatabase;

import java.io.File;

public final class SoraGuardPlugin extends JavaPlugin {

    private GuardConfig guardConfig;
    private SecurityDatabase database;
    private DiscordNotifier discordNotifier;
    private SecurityManager securityManager;
    private LuckPermsHook luckPermsHook;
    private BukkitTask watchdogTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.guardConfig = new GuardConfig(this);
        this.guardConfig.reload();

        File dbFile = new File(getDataFolder(), "security_bans.db");
        this.database = new SecurityDatabase(this, dbFile);
        this.database.init();

        this.discordNotifier = new DiscordNotifier(this, guardConfig);
        this.securityManager = new SecurityManager(this, guardConfig, database, discordNotifier);

        getServer().getPluginManager().registerEvents(new SecurityBanListener(this, securityManager), this);
        getServer().getPluginManager().registerEvents(new CommandGuardListener(this, guardConfig, securityManager), this);

        PluginCommand cmd = getCommand("soraguard");
        if (cmd != null) {
            SoraGuardCommand executor = new SoraGuardCommand(this, guardConfig, securityManager);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        setupLuckPermsHook();
        startWatchdog();

        getLogger().info("SoraGuard v" + getPluginMeta().getVersion()
                + " da khoi dong | Owners: " + guardConfig.getOwners().size()
                + " | Admins: " + guardConfig.getAdmins().size());
    }

    @Override
    public void onDisable() {
        if (watchdogTask != null) {
            watchdogTask.cancel();
            watchdogTask = null;
        }
        if (luckPermsHook != null) {
            luckPermsHook.unregister();
            luckPermsHook = null;
        }
        if (database != null) {
            database.close();
        }
    }

    public void reloadGuard() {
        reloadConfig();
        guardConfig.reload();
        startWatchdog();
    }

    private void setupLuckPermsHook() {
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            try {
                this.luckPermsHook = new LuckPermsHook(this, guardConfig, securityManager);
                this.luckPermsHook.register();
                getLogger().info("Da ket noi LuckPerms API (NodeAddEvent watchdog dang bat).");
            } catch (Throwable t) {
                getLogger().warning("Khong the ket noi LuckPerms API: " + t.getMessage());
            }
        } else {
            getLogger().info("Khong tim thay LuckPerms, chi chay che do bao ve lenh & OP watchdog.");
        }
    }

    private void startWatchdog() {
        if (watchdogTask != null) {
            watchdogTask.cancel();
            watchdogTask = null;
        }
        if (!guardConfig.isAntiOpEnabled()) {
            return;
        }
        long periodTicks = Math.max(20L, guardConfig.getWatchdogIntervalSeconds() * 20L);
        this.watchdogTask = Bukkit.getScheduler().runTaskTimer(
                this,
                () -> securityManager.scanOnlineOperators(),
                20L,
                periodTicks
        );
    }

    public GuardConfig getGuardConfig() {
        return guardConfig;
    }

    public SecurityManager getSecurityManager() {
        return securityManager;
    }
}
