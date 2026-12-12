package weebify.dptb2utils.utils;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import weebify.dptb2utils.DPTB2Utils;
import weebify.dptb2utils.gui.screen.MicroTimerConfigScreen;

public class MicroTimerManager {
    public static int eventTimer = -1;
    public static int trafficTimer = -1;
    public static int doorTimer = -1;
    public static int blessingTimer = -1;
    public static int bankTimer = -1;
    public static String lastEvent = "N/A";
    public static String currentTraffic = "N/A";
    public static String currentDoor = "N/A";
    public static String bankStatus = "N/A";

    public static void reset() {
        eventTimer = -1;
        trafficTimer = -1;
        doorTimer = -1;
        blessingTimer = -1;
        bankTimer = -1;
        lastEvent = "N/A";
        currentTraffic = "N/A";
        currentDoor = "N/A";
        bankStatus = "N/A";
    }

    public static final String eventPrefix = "Last event: ";
    public static final String blessingPrefix = "Button Blessing: ";
    public static final String trafficPrefix = "Traffic light: ";
    public static final String doorPrefix = "Door: ";
    public static final String bankPrefix = "Bank: ";
    public static String[] EVENTS_LIST = {
            "§7§lMAYHEM",
            "§f§lDISABLED",
            "§c§lIMMUNITY",
            "§a§lJUMP BOOST",
            "§b§lSLIPPERY ICE",
            "§f§lNOTHING"
    };
    public static String[] LIGHTS_LIST = {
            "§a§lGREEN",
            "§c§lRED"
    };
    public static String[] BANK_LIST = {
            "§a§lOPEN",
            "§c§lCLOSED"
    };


    public static String eventTickToTime(int ticks) {
        if (ticks < 0) {
            return "N/A";
        }

        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        int hours = minutes / 60;
        minutes %= 60;

        String timeString = hours > 0 ? String.format("%02d:%02d:%02d", hours, minutes, seconds) : String.format("%02d:%02d", minutes, seconds);


        if (ticks >= 6000) return "§c" + timeString;
        else if (ticks >= 5100) return "§6" + timeString;
        else if (ticks >= 4200) return "§e" + timeString;
        return timeString;
    }

    public static String trafficTickToTime(int ticks, boolean isGreen) {
        if (ticks < 0) {
            return "N/A";
        }

        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        int hours = minutes / 60;
        minutes %= 60;

        String timeString = hours > 0 ? String.format("%02d:%02d:%02d", hours, minutes, seconds) : String.format("%02d:%02d", minutes, seconds);

        if (!isGreen) return "§c" + timeString;

        if (ticks <= 160) return "§6" + timeString;
        if (ticks <= 320) return "§e" + timeString;
        return timeString;
    }

    public static String doorTickToTime(int ticks) {
        if (ticks < 0) {
            return "N/A";
        }

        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        int hours = minutes / 60;
        minutes %= 60;

        String timeString = hours > 0 ? String.format("%02d:%02d:%02d", hours, minutes, seconds) : String.format("%02d:%02d", minutes, seconds);

        if (ticks >= 12000) return "§c" + timeString;
        else if (ticks >= 11100) return "§6" + timeString;
        else if (ticks >= 10200) return "§e" + timeString;
        return timeString;
    }

    public static String blessingTickToTime(int ticks) {
        if (ticks < 0) {
            return "N/A";
        }

        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        int hours = minutes / 60;
        minutes %= 60;

        String timeString = hours > 0 ? String.format("%02d:%02d:%02d", hours, minutes, seconds) : String.format("%02d:%02d", minutes, seconds);

        if (ticks <= 60) return "§c" + timeString;
        if (ticks <= 100) return "§6" + timeString;
        if (ticks <= 200) return "§e" + timeString;
        return timeString;
    }

    public static String bankTickToTime(int ticks) {
        if (ticks < 0) {
            return "N/A";
        }

        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        int hours = minutes / 60;
        minutes %= 60;

        String timeString = hours > 0 ? String.format("%02d:%02d:%02d", hours, minutes, seconds) : String.format("%02d:%02d", minutes, seconds);

        if (ticks <= 20) return "§a" + timeString;
        return timeString;
    }

    public static void initialize() {
        ClientTickEvents.START_CLIENT_TICK.register((mc) -> {
            if (!DPTB2Utils.getInstance().isInDPTB2) return;

            if (MicroTimerManager.eventTimer >= 0) {
                MicroTimerManager.eventTimer += 1;
            }
            if (MicroTimerManager.eventTimer >= 6100) {
                MicroTimerManager.eventTimer -= 6000;
                MicroTimerManager.lastEvent = "§f§lNOTHING";
            }

            if (MicroTimerManager.trafficTimer > 0) {
                MicroTimerManager.trafficTimer -= 1;
            }
            if (MicroTimerManager.doorTimer >= 0) {
                MicroTimerManager.doorTimer += 1;
            }

            if (MicroTimerManager.blessingTimer >= 0) {
                MicroTimerManager.blessingTimer -= 1;
            }

            if (MicroTimerManager.bankTimer > 0) {
                MicroTimerManager.bankTimer -= 1;
            }
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath(DPTB2Utils.MOD_ID, "micro_timer"),
                MicroTimerManager::renderMicroTimer
        );
    }

    private static void addLine(GuiGraphicsExtractor graphics, int posX, int cursorY, String line) {
        Minecraft mc = Minecraft.getInstance();
        DPTB2Utils mod = DPTB2Utils.getInstance();
        graphics.text(
                mc.font, line,
                posX + 4,
                cursorY,
                CommonColors.WHITE,
                mod.getBoolConfig("microTimer.textShadow")
        );
    }

    private static void renderMicroTimer(GuiGraphicsExtractor graphics, DeltaTracker renderTickCounter) {
        Minecraft mc = Minecraft.getInstance();
        DPTB2Utils mod = DPTB2Utils.getInstance();

        if (mod.isInDPTB2 && mod.getBoolConfig("microTimer.enabled") && !(mc.screen instanceof MicroTimerConfigScreen)) {
            int width = mc.getWindow().getGuiScaledWidth();
            int height = mc.getWindow().getGuiScaledHeight();
            int posX = (int)(mod.getFloatConfig("microTimer.posX")*width);
            int posY = (int)(mod.getFloatConfig("microTimer.posY")*height);
            float scale = Math.max(0.5f, Math.min(2.5f, mod.getFloatConfig("microTimer.scale")));

            String eventTime = MicroTimerManager.eventTickToTime(MicroTimerManager.eventTimer);
            String trafficTime = MicroTimerManager.trafficTickToTime(MicroTimerManager.trafficTimer, !MicroTimerManager.currentTraffic.equals("§c§lRED"));
            String doorTime = MicroTimerManager.doorTickToTime(MicroTimerManager.doorTimer);
            String blessingTime = MicroTimerManager.blessingTickToTime(MicroTimerManager.blessingTimer);
            String bankTime = MicroTimerManager.bankTickToTime(MicroTimerManager.bankTimer);

            boolean showTrafficDoor = mod.currentMap == 2;
            boolean showBank = mod.currentMap == 1;

            List<Integer> lineWidths = new ArrayList<>();
            lineWidths.add(mc.font.width(String.format("%s%s§r (%s§r)", eventPrefix, lastEvent, eventTime)));
            lineWidths.add(mc.font.width(String.format("%s%s", blessingPrefix, blessingTime)));

            if (showTrafficDoor) {
                lineWidths.add(mc.font.width(String.format("%s%s§r (%s§r)", trafficPrefix, currentTraffic, trafficTime)));
                lineWidths.add(mc.font.width(String.format("%s%s§r (%s§r)", doorPrefix, currentDoor, doorTime)));
            } else if (showBank) {
                lineWidths.add(mc.font.width(String.format("%s%s§r (%s§r)", bankPrefix, bankTime, bankStatus)));
            }
            int widgetWidth = Collections.max(lineWidths);
            int lineCount = 2 + (showTrafficDoor ? 2 : 0) + (showBank ? 1 : 0);
            int widgetHeight = lineCount * (mc.font.lineHeight + 3) + 5;

            graphics.pose().pushMatrix();
            graphics.pose().translate(posX, posY);
            graphics.pose().scale(scale, scale);

            if (mod.getBoolConfig("microTimer.renderBackground")) {
                graphics.fill(
                        0,
                        0,
                        widgetWidth + 8,
                        widgetHeight,
                        0x63000000
                );
            }

            int cursorY = 4;
            addLine(graphics, 0, cursorY, String.format("%s%s§r (%s§r)", eventPrefix, lastEvent, eventTime));
            cursorY += mc.font.lineHeight + 3;
            addLine(graphics, 0, cursorY, String.format("%s%s", blessingPrefix, blessingTime));

            if (showTrafficDoor) {
                cursorY += mc.font.lineHeight + 3;
                addLine(graphics, 0, cursorY, String.format("%s%s§r (%s§r)", trafficPrefix, currentTraffic, trafficTime));
                cursorY += mc.font.lineHeight + 3;
                addLine(graphics, 0, cursorY, String.format("%s%s§r (%s§r)", doorPrefix, currentDoor, doorTime));
            } else if (showBank) {
                cursorY += mc.font.lineHeight + 3;
                addLine(graphics, 0, cursorY, String.format("%s%s§r (%s§r)", bankPrefix, bankTime, bankStatus));
            }

            graphics.pose().popMatrix();
        }
    }
}