package vn.soramc.soraguard.storage;

import vn.soramc.soraguard.SoraGuardPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SecurityDatabase {

    private static final DateTimeFormatter VN_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC+7'");

    public record BanRecord(String nameLower, String displayName, String uuid, String reason, String bannedBy, String createdAt) {}

    private final SoraGuardPlugin plugin;
    private final File dbFile;
    private Connection connection;

    private final Map<String, BanRecord> banCacheByName = new ConcurrentHashMap<>();
    private final Map<String, BanRecord> banCacheByUuid = new ConcurrentHashMap<>();

    public SecurityDatabase(SoraGuardPlugin plugin, File dbFile) {
        this.plugin = plugin;
        this.dbFile = dbFile;
    }

    public synchronized void init() {
        try {
            File parent = dbFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL;");
                st.execute("PRAGMA synchronous=NORMAL;");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS security_bans (
                            name_lower TEXT PRIMARY KEY,
                            display_name TEXT NOT NULL,
                            uuid TEXT,
                            reason TEXT NOT NULL,
                            banned_by TEXT NOT NULL,
                            created_at TEXT NOT NULL
                        );
                        """);
                st.execute("""
                        CREATE TABLE IF NOT EXISTS audit_logs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            created_at TEXT NOT NULL,
                            category TEXT NOT NULL,
                            actor TEXT NOT NULL,
                            target TEXT,
                            detail TEXT NOT NULL
                        );
                        """);
            }
            loadCache();
        } catch (SQLException e) {
            plugin.getLogger().severe("Loi khoi tao SQLite SecurityDatabase: " + e.getMessage());
        }
    }

    private synchronized void loadCache() throws SQLException {
        banCacheByName.clear();
        banCacheByUuid.clear();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT name_lower, display_name, uuid, reason, banned_by, created_at FROM security_bans")) {
            while (rs.next()) {
                BanRecord rec = new BanRecord(
                        rs.getString("name_lower"),
                        rs.getString("display_name"),
                        rs.getString("uuid"),
                        rs.getString("reason"),
                        rs.getString("banned_by"),
                        rs.getString("created_at")
                );
                banCacheByName.put(rec.nameLower(), rec);
                if (rec.uuid() != null && !rec.uuid().isBlank()) {
                    banCacheByUuid.put(rec.uuid().toLowerCase(Locale.ROOT), rec);
                }
            }
        }
    }

    public synchronized void addBan(String displayName, String uuid, String reason, String bannedBy) {
        if (displayName == null || displayName.isBlank()) {
            return;
        }
        String lower = displayName.trim().toLowerCase(Locale.ROOT);
        String now = nowVn();
        BanRecord rec = new BanRecord(lower, displayName.trim(), uuid, reason, bannedBy, now);
        banCacheByName.put(lower, rec);
        if (uuid != null && !uuid.isBlank()) {
            banCacheByUuid.put(uuid.toLowerCase(Locale.ROOT), rec);
        }

        if (connection == null) return;
        String sql = """
                INSERT INTO security_bans (name_lower, display_name, uuid, reason, banned_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(name_lower) DO UPDATE SET
                    display_name = excluded.display_name,
                    uuid = COALESCE(excluded.uuid, security_bans.uuid),
                    reason = excluded.reason,
                    banned_by = excluded.banned_by,
                    created_at = excluded.created_at;
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, lower);
            ps.setString(2, rec.displayName());
            ps.setString(3, uuid);
            ps.setString(4, reason);
            ps.setString(5, bannedBy);
            ps.setString(6, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Loi luu Security Ban cho " + displayName + ": " + e.getMessage());
        }
    }

    public synchronized boolean removeBan(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        String lower = name.trim().toLowerCase(Locale.ROOT);
        BanRecord removed = banCacheByName.remove(lower);
        if (removed != null && removed.uuid() != null && !removed.uuid().isBlank()) {
            banCacheByUuid.remove(removed.uuid().toLowerCase(Locale.ROOT));
        }

        if (connection == null) return removed != null;
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM security_bans WHERE name_lower = ?")) {
            ps.setString(1, lower);
            int rows = ps.executeUpdate();
            return rows > 0 || removed != null;
        } catch (SQLException e) {
            plugin.getLogger().severe("Loi go Security Ban cho " + name + ": " + e.getMessage());
            return removed != null;
        }
    }

    public Optional<BanRecord> getBan(String name, String uuid) {
        if (name != null && !name.isBlank()) {
            BanRecord byName = banCacheByName.get(name.trim().toLowerCase(Locale.ROOT));
            if (byName != null) {
                return Optional.of(byName);
            }
        }
        if (uuid != null && !uuid.isBlank()) {
            BanRecord byUuid = banCacheByUuid.get(uuid.trim().toLowerCase(Locale.ROOT));
            if (byUuid != null) {
                return Optional.of(byUuid);
            }
        }
        return Optional.empty();
    }

    public boolean isBannedByName(String name) {
        return name != null && !name.isBlank() && banCacheByName.containsKey(name.trim().toLowerCase(Locale.ROOT));
    }

    public List<BanRecord> getAllBans() {
        return new ArrayList<>(banCacheByName.values());
    }

    public synchronized void logAudit(String category, String actor, String target, String detail) {
        if (connection == null) return;
        String sql = "INSERT INTO audit_logs (created_at, category, actor, target, detail) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, nowVn());
            ps.setString(2, category);
            ps.setString(3, actor == null ? "UNKNOWN" : actor);
            ps.setString(4, target);
            ps.setString(5, detail == null ? "" : detail);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("Loi ghi audit_logs: " + e.getMessage());
        }
    }

    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }

    public static String nowVn() {
        return ZonedDateTime.now(ZoneOffset.ofHours(7)).format(VN_TIME_FMT);
    }
}
