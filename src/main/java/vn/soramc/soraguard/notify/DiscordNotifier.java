package vn.soramc.soraguard.notify;

import org.bukkit.Bukkit;
import vn.soramc.soraguard.SoraGuardPlugin;
import vn.soramc.soraguard.config.GuardConfig;
import vn.soramc.soraguard.storage.SecurityDatabase;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class DiscordNotifier {

    private final SoraGuardPlugin plugin;
    private final GuardConfig config;
    private final HttpClient httpClient;

    public DiscordNotifier(SoraGuardPlugin plugin, GuardConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public void sendAlert(String title, String description, int colorHex) {
        if (!config.isDiscordEnabled()) {
            return;
        }
        String webhookUrl = config.getDiscordWebhookUrl();
        String serverName = config.getDiscordServerName();
        String timestamp = SecurityDatabase.nowVn();

        String payload = "{"
                + "\"embeds\":[{"
                + "\"title\":\"" + escapeJson(title) + "\","
                + "\"description\":\"" + escapeJson(description) + "\","
                + "\"color\":" + colorHex + ","
                + "\"footer\":{\"text\":\"" + escapeJson(serverName + " | " + timestamp) + "\"}"
                + "}]}";

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(webhookUrl))
                        .timeout(Duration.ofSeconds(6))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();
                httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            } catch (Exception e) {
                plugin.getLogger().warning("Khong gui duoc Discord Webhook: " + e.getMessage());
            }
        });
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
