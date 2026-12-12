package weebify.dptb2utils.utils;

import com.google.gson.Gson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import weebify.dptb2utils.DPTB2Utils;
import weebify.dptb2utils.gui.widget.NotificationToast;

import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.net.URI;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

public class DiscordWebSocketClient extends WebSocketClient {
    private static final Gson GSON = new Gson();
    private static final Minecraft MC = Minecraft.getInstance();
    private static final DPTB2Utils mod = DPTB2Utils.getInstance();
    public static final SSLContext TRUSTED_CONTEXT;
    public static final Map<String, String> TRUSTED_KEY = new HashMap<>();

    private static final HttpClient MOJANG_HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private volatile String currentServerId;

    static {
        try {
            TRUSTED_CONTEXT = buildTrustedContext();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public List<String> clientsList = new ArrayList<>();

    public static final float DEFAULT_PITCH = 1.0f;
    public static final float PITCH_STEP = 0.05f;
    public static final int DEFAULT_TIME_THRESHOLD = 60;
    public static float currentPitch = 1.0f;
    public static int timer = 0;

    public DiscordWebSocketClient(String uri) {
        super(URI.create(uri));
    }

    public static DiscordWebSocketClient getInstance() {
        return mod.websocketClient;
    }

    private static SSLContext buildTrustedContext() throws Exception {
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        Certificate cert;
        try (InputStream in = DiscordWebSocketClient.class.getResourceAsStream("/assets/dptb2-utils/dptbot-ca.crt")) {
            cert = cf.generateCertificate(in);
        }

        KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
        ks.load(null, null);
        ks.setCertificateEntry("dptbot-ca", cert);

        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);

        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, tmf.getTrustManagers(), null);
        return ctx;
    }

    // run when the connection is established
    @Override
    public void onOpen(ServerHandshake handshakedata) {
        mod.tryingToConnect = false;
        MC.execute(() -> MC.getToastManager().addToast(new NotificationToast("DPTBot", "Connected!", CommonColors.WHITE, SoundEvents.BAT_TAKEOFF)));
    }

    private String serverKey() {
        String host = mod.getStringConfig("others.dptbotHost");
        int port = mod.getIntConfig("others.dptbotPort");
        return host + ":" + port;
    }

    private void handleChallenge(String serverId) {
        if (MC.player == null || serverId == null) {
            // can't answer the challenge, and the server won't accept anything else: drop the socket so the retry runs
            this.giveUpOnChallenge(null);
            return;
        }
        this.currentServerId = serverId;

        String trustedKey = TRUSTED_KEY.get(serverKey());
        if (trustedKey != null) {
            sendTrustedGreet(trustedKey);
            return;
        }

        User user = MC.getUser();
        String accessToken = user.getAccessToken();
        String profileId = MC.player.getGameProfile().id().toString().replace("-", "");

        String body = GSON.toJson(Map.of(
                "accessToken", accessToken,
                "selectedProfile", profileId,
                "serverId", serverId
        ));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://sessionserver.mojang.com/session/minecraft/join"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        MOJANG_HTTP.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenAccept(response -> {
                    if (response.statusCode() == 200 || response.statusCode() == 204) {
                        sendGreet(serverId);
                    } else {
                        DPTB2Utils.LOGGER.error("Mojang joinServer call rejected with status {}", response.statusCode());
                        this.giveUpOnChallenge("Mojang rejected the session check (" + response.statusCode() + ")");
                    }
                })
                .exceptionally(ex -> {
                    DPTB2Utils.LOGGER.error("Mojang joinServer call failed", ex);
                    this.giveUpOnChallenge("Couldn't reach Mojang for the session check");
                    return null;
                });
    }

    // Without a completed challenge the server never treats this socket as a client, so sitting on it
    // looks "Connected!" while nothing works. Close it instead and let the normal 60s retry try again.
    private void giveUpOnChallenge(String reason) {
        if (this != mod.websocketClient) return;
        if (reason != null) {
            MC.execute(() -> MC.getToastManager().addToast(new NotificationToast("DPTBot", reason + ", retrying in 60s.", CommonColors.RED, SoundEvents.BAT_TAKEOFF)));
        }
        mod.tryingToConnect = true; // we already explained it; skip the generic "Disconnected" toast
        this.close();
    }

    private void sendGreet(String serverId) {
        if (MC.player == null) return;

        this.sendModMessage("greet", Map.of(
                "name", MC.player.getGameProfile().name(),
                "currentName", MC.player.getDisplayName().getString(),
                "id", MC.player.getGameProfile().id().toString().replace("-", ""),
                "version", DPTB2Utils.VERSION,
                "mc", MC.getLaunchedVersion(),
                "serverId", serverId,
                "consent", mod.isInDPTB2 && mod.getBoolConfig("others.consentRamper"),
                "isInDPTB2", mod.isInDPTB2
        ));

        sendMicroEvents();
    }

    private void sendTrustedGreet(String trustedKey) {
        if (MC.player == null) return;

        this.sendModMessage("greet", Map.of(
                "name", MC.player.getGameProfile().name(),
                "currentName", MC.player.getDisplayName().getString(),
                "id", MC.player.getGameProfile().id().toString().replace("-", ""),
                "version", DPTB2Utils.VERSION,
                "mc", MC.getLaunchedVersion(),
                "trustedKey", trustedKey,
                "consent", mod.isInDPTB2 && mod.getBoolConfig("others.consentRamper"),
                "isInDPTB2", mod.isInDPTB2
        ));

        sendMicroEvents();
    }

    private void sendMicroEvents() {
        if (!mod.isInDPTB2) return;
        this.sendModMessage("microEvents", Map.of(
                "eventTimer", MicroTimerManager.eventTimer,
                "trafficTimer", MicroTimerManager.trafficTimer,
                "doorTimer", MicroTimerManager.doorTimer,
                "lastEvent", MicroTimerManager.lastEvent,
                "currentTraffic", MicroTimerManager.currentTraffic,
                "currentDoor", MicroTimerManager.currentDoor,
                "bankTimer", MicroTimerManager.bankTimer,
                "bankStatus", MicroTimerManager.bankStatus,
                "blessingTimer", MicroTimerManager.blessingTimer
        ));
    }

    // run when a message is received from the server
    @Override
    public void onMessage(String message) {
        Map<?, ?> data = GSON.fromJson(message, Map.class);
        String type = (String) data.get("type");

        if ("challenge".equalsIgnoreCase(type) || "challengeRequired".equalsIgnoreCase(type)) {
            if (Boolean.TRUE.equals(data.get("trustedKeyRejected"))) {
                TRUSTED_KEY.remove(serverKey());
            }
            handleChallenge((String) data.get("serverId"));
            return;
        }

        if ("trustedKey".equalsIgnoreCase(type)) {
            String key = (String) data.get("key");
            if (key != null && !key.isBlank()) {
                TRUSTED_KEY.put(serverKey(), key);
            }
            return;
        }

        String text = (String) data.get("text");
        Double col = (Double) data.get("color");
        Minecraft.getInstance().execute(() -> {
            if ("delegate".equalsIgnoreCase(type)) {
                if (mod.getBoolConfig("others.consentRamper") && mod.isInDPTB2) {
                    MC.getToastManager().addToast(new NotificationToast("DPTBot", text, col != null ? col.intValue() : 0xFFC8FFC8, SoundEvents.BAT_TAKEOFF));
                    mod.isRamper = true;
                    this.sendModMessage("confirm", Map.of("text", MC.player != null ? MC.player.getGameProfile().name() : "Unknown"));
                } else {
                    MC.getToastManager().addToast(new NotificationToast("DPTBot", "Ramper request denied.", CommonColors.RED, SoundEvents.BAT_TAKEOFF));
                    mod.isRamper = false;
                    this.sendModMessage("deny", Map.of("text", MC.player != null ? MC.player.getGameProfile().name() : "Unknown"));
                }
            } else if ("revoke".equalsIgnoreCase(type)) {
                if (mod.getBoolConfig("others.discordRamper")) {
                    MC.getToastManager().addToast(new NotificationToast("DPTBot", text, col != null ? col.intValue() : 0xFFFFC8C8, SoundEvents.BAT_TAKEOFF));
                    mod.isRamper = false;
                }
            } else if ("broadcast".equalsIgnoreCase(type)) {
                String source = data.get("source") != null ? (String) data.get("source") : "???";
                String name = data.get("name") != null ? (String) data.get("name") : "Unknown";

                StringBuilder sb = new StringBuilder("§8[");
                if (source.equalsIgnoreCase("DISC")) {
                    sb.append("§xDISC§r").append("§8]§r ").append(String.format("§x%s§r", name));
                } else if (source.equalsIgnoreCase("WPTB")) {
                    sb.append("§yWPTB§r").append("§8]§r ").append(String.format("§y%s§r", name));
                } else if (source.equalsIgnoreCase("LARP")) {
                    sb.append("§zLARP§r").append("§8]§r ").append(String.format("§z%s§r", name));
                } else if (source.equalsIgnoreCase("CONSOLE")) {
                    sb.append("§cCONSOLE§r").append("§8]§r ").append(String.format("§c%s§r", name));
                } else {
                    sb.append("???").append("§8]§r ").append(name);
                }
                sb.append(": ");

                if (timer > 0) {
                    currentPitch += PITCH_STEP;
                }
                timer = DEFAULT_TIME_THRESHOLD;

                if (mod.getBoolConfig("others.broadcastToast")) {
                    int color = source.equalsIgnoreCase("DISC") ? DPTB2Utils.hexToInt(mod.getStringConfig("others.discColor")) :
                            (source.equalsIgnoreCase("WPTB") ? DPTB2Utils.hexToInt(mod.getStringConfig("others.wptbColor")) :
                            (source.equalsIgnoreCase("LARP") ? DPTB2Utils.hexToInt(mod.getStringConfig("others.larpColor")) :
                            (source.equalsIgnoreCase("CONSOLE") ? 0xFFFF5555 : 0xFFFFFFFF)));
                    MC.getToastManager().addToast(new NotificationToast(String.format("[%s] %s", source, name), text, col != null ? col.intValue() : color, mod.getBoolConfig("others.broadcastSounds") ? SoundEvents.NOTE_BLOCK_PLING.value() : null, currentPitch, 1));
                }

                if (MC.player != null && mod.getBoolConfig("others.broadcastChat")) {
                    // prefix stays one literal so the §x/§y/§z codes still apply
                    MC.player.sendSystemMessage(Component.literal(sb.toString()).append(ChatLinks.linkify(text)));
                    if (!mod.getBoolConfig("others.broadcastToast") && mod.getBoolConfig("others.broadcastSounds")) {
                        MC.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), currentPitch, 1));
                    }
                }
            } else if ("askTabList".equalsIgnoreCase(type)) {
                String id = (String) data.get("id");
                if (MC.getConnection() != null) {
                    List<String> players = MC.getConnection().getOnlinePlayers().stream()
                            .map(player -> player.getProfile().name())
                            .toList();
                    this.sendModMessage("tabList", Map.of("id", id, "players", players));
                }
            } else if ("updateClients".equalsIgnoreCase(type)) {
                if (data.get("clients") instanceof List<?> list) {
                    List<String> updated = new ArrayList<>();
                    for (Object o : list) {
                        if (o != null) updated.add(String.valueOf(o));
                    }
                    this.clientsList = updated;
                }
            } else if ("queryIdResponse".equalsIgnoreCase(type)) {
                String id = data.get("id") instanceof String s ? s : null;
                String username = data.get("username") instanceof String s ? s : null;
                String kind = data.get("kind") instanceof String s ? s : null;
                if (id != null && !id.isBlank() && username != null && kind != null) {
                    if (kind.equalsIgnoreCase("DISC")) {
                        BlockListManager.putDiscUsername(id, username);
                    } else if (kind.equalsIgnoreCase("WPTB")) {
                        BlockListManager.putWptbUsername(id, username);
                    }
                }
            } else if ("queryNameResponse".equalsIgnoreCase(type)) {
                String username = data.get("username") instanceof String s ? s : null;
                String id = data.get("id") instanceof String s ? s : null;
                String kind = data.get("kind") instanceof String s ? s : null;
                if (username != null && !username.isBlank() && id != null && kind != null) {
                    if (kind.equalsIgnoreCase("DISC")) {
                        BlockListManager.putDiscUsername(id, username);
                    } else if (kind.equalsIgnoreCase("WPTB")) {
                        BlockListManager.putWptbUsername(id, username);
                    }
                }
            } else if ("microEvents".equalsIgnoreCase(type)) {
                if (!mod.isInDPTB2) return;
                if (data.get("eventTimer") instanceof Double d) MicroTimerManager.eventTimer = d.intValue();
                if (data.get("trafficTimer") instanceof Double d) MicroTimerManager.trafficTimer = d.intValue();
                if (data.get("doorTimer") instanceof Double d) MicroTimerManager.doorTimer = d.intValue();
                if (data.get("lastEvent") instanceof String s) MicroTimerManager.lastEvent = s;
                if (data.get("currentTraffic") instanceof String s) MicroTimerManager.currentTraffic = s;
                if (data.get("currentDoor") instanceof String s) MicroTimerManager.currentDoor = s;
                if (data.get("bankTimer") instanceof Double d)  MicroTimerManager.bankTimer = d.intValue();
                if (data.get("bankStatus") instanceof String s) MicroTimerManager.bankStatus = s;
                if (data.get("blessingTimer") instanceof Double d)  MicroTimerManager.blessingTimer = d.intValue();

            } else if ("askGameVar".equalsIgnoreCase(type)) {
                if (mod.isInDPTB2 && MC.getConnection() != null) {
                    MC.getConnection().sendCommand("ᴡᴇᴇʙ◆⚅⚀βΓγ-ΔδενΞo-oΨ");
                }
            }
        });
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        DPTB2Utils.LOGGER.error("WebSocket connection closed: {} (code:{}, remote:{})", reason, code, remote);
        if (this != mod.websocketClient) return;
        if (!mod.tryingToConnect) {
            MC.execute(() -> MC.getToastManager().addToast(new NotificationToast("DPTBot", String.format("Disconnected: %s (code:%s)", reason, code), CommonColors.LIGHTER_GRAY, SoundEvents.BAT_TAKEOFF)));
        }
        this.clientsList = new ArrayList<>();
        MC.execute(this::retryConnection);
    }

    @Override
    public void onError(Exception ex) {
        ex.printStackTrace();
        if (this != mod.websocketClient) return;
        if (!mod.tryingToConnect) {
            MC.execute(() -> MC.getToastManager().addToast(new NotificationToast("DPTBot", "Connecting to DPTBot failed!", CommonColors.RED, SoundEvents.BAT_TAKEOFF)));
        }
    }

//    public void sendModMessage(String type, String message) {
//        if (this.isOpen() && MC.player != null) {
//            this.send(GSON.toJson(Map.of("type", type, "text", message)));
//        }
//    }

    public void sendModMessage(String type, Map<String, Object> data) {
        data = new HashMap<>(data);
        data.put("type", type);
        data.put("version", DPTB2Utils.VERSION);
//        DPTB2Utils.LOGGER.info("Sending message to DPTBot: {}", data);
        if (this.isOpen() && MC.player != null) {
            this.send(GSON.toJson(data));
        }
    }

    public void retryConnection() {
        mod.tryingToConnect = true;
        mod.scheduleTask( 1200, () -> {
            if ((mod.websocketClient == null || mod.websocketClient.isClosed()) && mod.tryingToConnect && mod.shouldConnect()) {
                String host = mod.getStringConfig("others.dptbotHost");
                int port = mod.getIntConfig("others.dptbotPort");

                DPTB2Utils.LOGGER.info("Attempting Websocket connection to wss://{}:{}", host, port);
                mod.websocketClient = new DiscordWebSocketClient(String.format("wss://%s:%d", host, port));
                mod.websocketClient.setSocketFactory(TRUSTED_CONTEXT.getSocketFactory());
                mod.websocketClient.connect();
            }
        });
    }
}