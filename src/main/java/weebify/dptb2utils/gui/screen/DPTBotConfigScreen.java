package weebify.dptb2utils.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonColors;
import org.apache.commons.lang3.SystemUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import weebify.dptb2utils.DPTB2Utils;
import weebify.dptb2utils.mixin.GuiGraphicsExtractorInvoker;
import weebify.dptb2utils.utils.DiscordWebSocketClient;
import weebify.dptb2utils.utils.ExternalIndicatorManager;

import java.io.File;

public class DPTBotConfigScreen extends Screen {
    private final DPTB2Utils mod;
    public Screen parent;
    public MultiLineEditBox hostInput;
    public MultiLineEditBox portInput;
    private Button refetchIpBtn;
    private Button resetConnBtn;
    private Button indicatorBtn;
    private boolean showIPOptions = false;
    private boolean showError = false;
    private MultiLineEditBox discColorInput;
    private MultiLineEditBox wptbColorInput;
    private MultiLineEditBox larpColorInput;

    public DPTBotConfigScreen(Screen parent, DPTB2Utils mod) {
        super(Component.literal("DPTBot Settings"));
        this.parent = parent;
        this.mod = mod;
    }

    private String getConnectionLabel() {
        if (!mod.getBoolConfig("others.discordRamper")) return "Connection: OFF";
        return mod.getBoolConfig("others.connectAnywhere") ? "Connection: Anywhere" : "Connection: DPTB2 Only";
    }

    private String getBroadcastLabel() {
        boolean chat = mod.getBoolConfig("others.broadcastChat");
        boolean toast = mod.getBoolConfig("others.broadcastToast");
        if (chat && toast) return "Broadcasts: Both";
        if (chat) return "Broadcasts: Chat";
        if (toast) return "Broadcasts: Notifs";
        return "Broadcasts: OFF";
    }

    @Override
    protected void init() {
        // Row 1 (y=75): Connection mode (DPTB2 Only / Anywhere / OFF) | Agree to Ramp
        this.addRenderableWidget(Button.builder(Component.nullToEmpty(getConnectionLabel()), (btn) -> {
            boolean ramper = mod.getBoolConfig("others.discordRamper");
            boolean anywhere = mod.getBoolConfig("others.connectAnywhere");
            if (!ramper) {
                mod.setBoolConfig("others.discordRamper", true);
                mod.setBoolConfig("others.connectAnywhere", false);
            } else if (!anywhere) {
                mod.setBoolConfig("others.connectAnywhere", true);
            } else {
                mod.setBoolConfig("others.discordRamper", false);
                mod.setBoolConfig("others.connectAnywhere", false);
            }
            btn.setMessage(Component.nullToEmpty(getConnectionLabel()));
            try {
                mod.refreshWptbStatus();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            mod.reassessRamperStatus();
        }).bounds(this.width / 2 - 80 - 75, 75, 150, 20).build());

        this.addRenderableWidget(Button.builder(Component.nullToEmpty(String.format("Agree to Ramp: %s", mod.getBoolConfig("others.consentRamper") ? "ON" : "OFF")), (btn) -> {
            btn.setMessage(Component.nullToEmpty(String.format("Agree to Ramp: %s", mod.toggleBoolConfig("others.consentRamper") ? "ON" : "OFF")));
            DPTB2Utils.LOGGER.info("consentRamper set to {}", mod.getBoolConfig("others.consentRamper"));
            mod.reassessRamperStatus();
        }).bounds(this.width / 2 + 80 - 75, 75, 150, 20).build());

        // Row 2 (y=100): Broadcasts (Both / Chat / Notifs / OFF) | Broadcast Sounds
        this.addRenderableWidget(Button.builder(Component.nullToEmpty(getBroadcastLabel()), (btn) -> {
            boolean chat = mod.getBoolConfig("others.broadcastChat");
            boolean toast = mod.getBoolConfig("others.broadcastToast");
            if (chat && toast) {
                mod.setBoolConfig("others.broadcastChat", true);
                mod.setBoolConfig("others.broadcastToast", false);
            } else if (chat) {
                mod.setBoolConfig("others.broadcastChat", false);
                mod.setBoolConfig("others.broadcastToast", true);
            } else if (toast) {
                mod.setBoolConfig("others.broadcastChat", false);
                mod.setBoolConfig("others.broadcastToast", false);
            } else {
                mod.setBoolConfig("others.broadcastChat", true);
                mod.setBoolConfig("others.broadcastToast", true);
            }
            btn.setMessage(Component.nullToEmpty(getBroadcastLabel()));
        }).bounds(this.width / 2 - 80 - 75, 100, 150, 20).build());

        this.addRenderableWidget(Button.builder(Component.nullToEmpty(String.format("Broadcast Sounds: %s", mod.getBoolConfig("others.broadcastSounds") ? "ON" : "OFF")), (btn) -> {
            btn.setMessage(Component.nullToEmpty(String.format("Broadcast Sounds: %s", mod.toggleBoolConfig("others.broadcastSounds") ? "ON" : "OFF")));
        }).bounds(this.width / 2 + 80 - 75, 100, 150, 20).build());

        // Row 3 (y=125): Indicator Image (Left-click: Choose, Right-click: Reset) + preview on right
        this.indicatorBtn = Button.builder(Component.nullToEmpty("Indicator Image"), (btn) -> {
            this.showError = false;
            new Thread(this::chooseFile).start();
        }).bounds(this.width / 2 - 80 - 75, 125, 150, 20)
                .tooltip(Tooltip.create(Component.literal("Left-click: Choose PNG\nRight-click: Reset to default")))
                .build();
        this.addRenderableWidget(this.indicatorBtn);

        // Rows 4-6 (y=150, 175, 200): Broadcast hex colors
        this.discColorInput = MultiLineEditBox.builder().setX(this.width / 2 - 80 - 75).setY(150).setPlaceholder(Component.nullToEmpty("[DISC] Color")).build(this.font, 150, 20, Component.nullToEmpty(mod.getStringConfig("others.discColor")));
        this.discColorInput.setValue(mod.getStringConfig("others.discColor"));
        this.addRenderableWidget(this.discColorInput);

        this.wptbColorInput = MultiLineEditBox.builder().setX(this.width / 2 - 80 - 75).setY(175).setPlaceholder(Component.nullToEmpty("[WPTB] Color")).build(this.font, 150, 20, Component.nullToEmpty(mod.getStringConfig("others.wptbColor")));
        this.wptbColorInput.setValue(mod.getStringConfig("others.wptbColor"));
        this.addRenderableWidget(this.wptbColorInput);

        this.larpColorInput = MultiLineEditBox.builder().setX(this.width / 2 - 80 - 75).setY(200).setPlaceholder(Component.nullToEmpty("[LARP] Color")).build(this.font, 150, 20, Component.nullToEmpty(mod.getStringConfig("others.larpColor")));
        this.larpColorInput.setValue(mod.getStringConfig("others.larpColor"));
        this.addRenderableWidget(this.larpColorInput);

        // Advanced options (tucked behind Advanced: ON/OFF)
        this.hostInput = MultiLineEditBox.builder().setX(this.width / 2 - 80 - 75).setY(225).setPlaceholder(Component.nullToEmpty("Websocket Host")).build(this.font, 150, 20, Component.nullToEmpty(mod.getStringConfig("others.dptbotHost")));
        this.hostInput.setValue(mod.getStringConfig("others.dptbotHost"));
        this.hostInput.visible = this.showIPOptions;
        this.hostInput.active = true;
        this.addRenderableWidget(this.hostInput);

        this.portInput = MultiLineEditBox.builder().setX(this.width / 2 + 80 - 75).setY(225).setPlaceholder(Component.nullToEmpty("Websocket Port")).build(this.font, 150, 20, Component.nullToEmpty(Integer.toString(mod.getIntConfig("others.dptbotPort"))));
        this.portInput.setValue(Integer.toString(mod.getIntConfig("others.dptbotPort")));
        this.portInput.visible = this.showIPOptions;
        this.portInput.active = true;
        this.addRenderableWidget(this.portInput);

        this.refetchIpBtn = Button.builder(Component.nullToEmpty("Refetch DPTBot IP"), (btn) -> {
            mod.fetchDPTBotIP();
        }).bounds(this.width / 2 - 80 - 75, 250, 150, 20).build();
        this.refetchIpBtn.visible = this.showIPOptions;
        this.addRenderableWidget(this.refetchIpBtn);

        this.resetConnBtn = Button.builder(Component.nullToEmpty("Reset Connection"), (btn) -> {
            DiscordWebSocketClient old = mod.websocketClient;
            mod.websocketClient = null;
            mod.isRamper = false;
            mod.tryingToConnect = false;
            if (old != null && !old.isClosed()) {
                old.close();
            }
            try {
                mod.refreshWptbStatus();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }).bounds(this.width / 2 + 80 - 75, 250, 150, 20).build();
        this.resetConnBtn.visible = this.showIPOptions;
        this.addRenderableWidget(this.resetConnBtn);

        this.addRenderableWidget(Button.builder(Component.nullToEmpty(String.format("Advanced: %s", this.showIPOptions ? "ON" : "OFF")), (btn) -> {
            this.showIPOptions = !this.showIPOptions;
            btn.setMessage(Component.nullToEmpty(String.format("Advanced: %s", this.showIPOptions ? "ON" : "OFF")));
            this.hostInput.visible = this.showIPOptions;
            this.portInput.visible = this.showIPOptions;
            this.refetchIpBtn.visible = this.showIPOptions;
            this.resetConnBtn.visible = this.showIPOptions;
        }).bounds(30, this.height - 30 - 10, 150, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), (btn) -> {
            assert this.minecraft != null;
            this.saveIPSettings();
            this.mod.saveSettings();
            this.minecraft.setScreen(parent);
        }).bounds(this.width / 2 - 75, this.height - 30 - 10, 150, 20).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (click.button() == 1 && this.indicatorBtn != null && this.indicatorBtn.isMouseOver(click.x(), click.y())) {
            this.showError = false;
            this.mod.setStringConfig("others.indicatorPath", this.mod.config.getDefaultConfig("others.indicatorPath"));
            ExternalIndicatorManager.image = null;
            if (this.minecraft != null) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    public void chooseFile() {
        File selected = null;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.png"));
            filters.flip();

            String path = TinyFileDialogs.tinyfd_openFileDialog(
                    "Select Indicator Image",
                    SystemUtils.getUserHome().getAbsolutePath(),
                    filters,
                    "PNG Images (*.png)",
                    false
            );

            if (path != null && !path.trim().isEmpty()) {
                selected = new File(path);
            }
        }

        File finalSelected = selected;
        Minecraft.getInstance().execute(() -> {
            if (finalSelected != null && ExternalIndicatorManager.registerExternal(finalSelected)) {
                DPTB2Utils.LOGGER.info("Successfully registered external indicator image.");
                String name = finalSelected.getName();
                if (mod.getStringConfig("others.indicatorPath").startsWith("external/") && !mod.getStringConfig("others.indicatorPath").equals("external/" + name)) {
                    ExternalIndicatorManager.unregisterTexture(Identifier.fromNamespaceAndPath(DPTB2Utils.MOD_ID, mod.getStringConfig("others.indicatorPath")));
                }
                this.mod.setStringConfig("others.indicatorPath", "external/" + name);
                DPTB2Utils.LOGGER.info("Updated indicator path in config to: {}", "external/" + name);
            } else if (finalSelected != null) {
                this.showError = true;
                DPTB2Utils.LOGGER.error("Error registering external indicator image: {}", ExternalIndicatorManager.errorMessage);
            }
        });
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.saveIPSettings();
        this.mod.saveSettings();
        super.onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        boolean res = super.keyPressed(input);
        this.saveIPSettings();
        return res;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 20, CommonColors.WHITE);
        graphics.centeredText(this.font, String.format("isRamper: %b", mod.isRamper), this.width / 2, this.height - 45 - 10, mod.isRamper ? 0xFF55FF55 : 0xFFFF5555);

        graphics.text(this.font, Component.nullToEmpty("§8[§xDISC§8] §xWeebify§f: Example Discord broadcast!"), this.width / 2 + 5, 154, DPTB2Utils.hexToInt(this.discColorInput.getValue()));
        graphics.text(this.font, Component.nullToEmpty("§8[§yWPTB§8] §yWeebify§f: Example WPTB client broadcast!"), this.width / 2 + 5, 179, DPTB2Utils.hexToInt(this.wptbColorInput.getValue()));
        graphics.text(this.font, Component.nullToEmpty("§8[§zLARP§8] §zWeebify§f: Example outside client broadcast!"), this.width / 2 + 5, 204, DPTB2Utils.hexToInt(this.larpColorInput.getValue()));

        if (this.showError) {
            graphics.centeredText(this.font, Component.nullToEmpty("Error loading custom indicator image:" + ExternalIndicatorManager.errorMessage), this.width / 2, this.height - 70, CommonColors.RED);
        }

        ((GuiGraphicsExtractorInvoker) graphics).invokeInnerBlit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(DPTB2Utils.MOD_ID, this.mod.getStringConfig("others.indicatorPath")), this.width / 2 + 5, this.width / 2 + 25, 125, 145, 0.f, 1.f, 0.f, 1.f, CommonColors.WHITE);
        graphics.text(this.font, Component.literal("L-Click: Choose | R-Click: Reset"), this.width / 2 + 32, 131, CommonColors.GRAY);
    }

    private void saveIPSettings() {
        mod.setStringConfig("others.dptbotHost", this.hostInput.getValue().strip());
        try {
            mod.setIntConfig("others.dptbotPort", Integer.parseInt(this.portInput.getValue().strip()));
        } catch (NumberFormatException e) {
            // Handle invalid port input
        }

        if (DPTB2Utils.hexToInt(this.discColorInput.getValue()) != 0) {
            mod.setStringConfig("others.discColor", this.discColorInput.getValue());
        }
        if (DPTB2Utils.hexToInt(this.wptbColorInput.getValue()) != 0) {
            mod.setStringConfig("others.wptbColor", this.wptbColorInput.getValue());
        }
        if (DPTB2Utils.hexToInt(this.larpColorInput.getValue()) != 0) {
            mod.setStringConfig("others.larpColor", this.larpColorInput.getValue());
        }
    }
}
