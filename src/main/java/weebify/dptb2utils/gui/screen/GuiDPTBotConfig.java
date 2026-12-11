package weebify.dptb2utils.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import weebify.dptb2utils.DPTB2Utils;
import weebify.dptb2utils.utils.DiscordWebSocketClient;
import weebify.dptb2utils.utils.ExternalIndicatorManager;
import weebify.dptb2utils.utils.PatcherFontCache;

import java.awt.*;
import java.io.File;
import java.io.IOException;

public class GuiDPTBotConfig extends GuiScreen {
    private final DPTB2Utils mod;
    public GuiScreen parent;
    public GuiTextField hostInput; // public so a refetch can update them while the screen is open
    public GuiTextField portInput;
    private boolean showIPOptions = false;
    private boolean showError = false;
    private GuiTextField discColorInput;
    private GuiTextField wptbColorInput;
    private GuiTextField larpColorInput;

    public GuiDPTBotConfig(GuiScreen parent, DPTB2Utils mod) {
        this.parent = parent;
        this.mod = mod;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.buttonList.add(new GuiButton(1, width / 2 - 80 - 75, 75, 150, 20, String.format("DPTBot Connection: %s", mod.getBoolConfig("others.discordRamper") ? "ON" : "OFF")));
        this.buttonList.add(new GuiButton(2, width / 2 + 80 - 75, 75, 150, 20, String.format("Agree to Ramp: %s", mod.getBoolConfig("others.consentRamper") ? "ON" : "OFF")));
        this.buttonList.add(new GuiButton(3, width / 2 - 80 - 75, 100, 150, 20, String.format("Broadcast Notifs: %s", mod.getBoolConfig("others.broadcastToast") ? "ON" : "OFF")));
        this.buttonList.add(new GuiButton(4, width / 2 + 80 - 75, 100, 150, 20, String.format("Broadcast Chat: %s", mod.getBoolConfig("others.broadcastChat") ? "ON" : "OFF")));

        this.buttonList.add(new GuiButton(5, width / 2 - 80 - 75, 125, 150, 20, "Reset Indicator Image"));
        this.buttonList.add(new GuiButton(6, width / 2 + 80 - 75, 125, 150, 20, "Choose Indicator Image"));
        
        this.discColorInput = new GuiTextField(-3, fontRendererObj, width / 2 - 80 - 75, 150, 150, 20);
        this.discColorInput.setText(mod.getStringConfig("others.discColor"));
        
        this.wptbColorInput = new GuiTextField(-4, fontRendererObj, width / 2 - 80 - 75, 175, 150, 20);
        this.wptbColorInput.setText(mod.getStringConfig("others.wptbColor"));

        this.larpColorInput = new GuiTextField(-5, fontRendererObj, width / 2 - 80 - 75, 200, 150, 20);
        this.larpColorInput.setText(mod.getStringConfig("others.larpColor"));

        this.buttonList.add(new GuiButton(7, width / 2 - 80 - 75, 225, 150, 20, String.format("Broadcast Sounds: %s", mod.getBoolConfig("others.broadcastSounds") ? "ON" : "OFF")));
        this.buttonList.add(new GuiButton(8, width / 2 + 80 - 75, 225, 150, 20, String.format("Connect From Anywhere: %s", mod.getBoolConfig("others.connectAnywhere") ? "ON" : "OFF")));

        this.hostInput = new GuiTextField(-1, fontRendererObj, width / 2 - 80 - 75, 250, 150, 20);
        this.hostInput.setText(mod.getStringConfig("others.dptbotHost"));
        this.hostInput.setVisible(false);

        this.portInput = new GuiTextField(-2, fontRendererObj, width / 2 + 80 - 75, 250, 150, 20);
        this.portInput.setText(Integer.toString(mod.getIntConfig("others.dptbotPort")));
        this.portInput.setVisible(false);

        this.buttonList.add(new GuiButton(500, 30, this.height - 30 - 10,150, 20, String.format("Advanced Options: %s", this.showIPOptions ? "ON" : "OFF")));
        this.buttonList.add(new GuiButton(501, 30, this.height - 55 - 10,150, 20, "Refetch DPTBot IP"));
        this.buttonList.add(new GuiButton(502, 30, this.height - 80 - 10,150, 20, "Attempt Connection Reset"));

        this.buttonList.add(new GuiButton(999, width / 2 - 75, height - 30 - 10, 150, 20, I18n.format("gui.done")));
    }

    private String showFileDialogAndReturnPath() {
        Frame frame = new Frame();
        try {
            FileDialog fd = new FileDialog(frame, "Select Indicator Image", FileDialog.LOAD);
            fd.setFile("*.png");
            fd.setVisible(true); // blocks on EDT until user dismisses dialog
            String dir = fd.getDirectory();
            String file = fd.getFile();
            if (dir != null && file != null) {
                return new File(dir, file).getAbsolutePath();
            }
            return null;
        } finally {
            frame.dispose();
        }
    }

    public void chooseFile() {
        final String[] chosenPath = new String[1];

        try {
            if (EventQueue.isDispatchThread()) {
                chosenPath[0] = showFileDialogAndReturnPath();
            } else {
                EventQueue.invokeAndWait(() -> chosenPath[0] = showFileDialogAndReturnPath());
            }
        } catch (Exception e) {
            DPTB2Utils.LOGGER.error("Error showing file dialog", e);
            ExternalIndicatorManager.errorMessage = e.toString();
            chosenPath[0] = null;
        }

        if (chosenPath[0] == null || chosenPath[0].trim().isEmpty()) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                this.showError = true;
            });
            return;
        }

        final File selected = new File(chosenPath[0]);

        Minecraft.getMinecraft().addScheduledTask(() -> {
            try {
                if (selected != null && ExternalIndicatorManager.registerExternal(selected)) {
                    String name = selected.getName();
                    if (mod.getStringConfig("others.indicatorPath").startsWith("external/")  && !mod.getStringConfig("others.indicatorPath").equals("external/" + name)) {
                        ExternalIndicatorManager.unregisterTexture(new ResourceLocation(DPTB2Utils.MOD_ID, mod.getStringConfig("others.indicatorPath")));
                    }
                    this.mod.setStringConfig("others.indicatorPath", "external/" + name);
                    this.showError = false;
                } else {
                    this.showError = true;
                }
            } catch (Throwable t) {
                DPTB2Utils.LOGGER.error("Failed to register external indicator", t);
                ExternalIndicatorManager.errorMessage = t.toString();
                this.showError = true;
            }
        });
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        this.saveIPSettings();
        this.mod.saveSettings();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch(button.id) {
            case 1:
                button.displayString = String.format("DPTBot Connection: %s", mod.toggleBoolConfig("others.discordRamper") ? "ON" : "OFF");
                this.mod.refreshWptbStatus();
                break;
            case 2:
                button.displayString = String.format("Agree to Ramp: %s", mod.toggleBoolConfig("others.consentRamper") ? "ON" : "OFF");
                mod.reassessRamperStatus();
                break;
            case 3:
                button.displayString = String.format("Broadcast Notifs: %s", mod.toggleBoolConfig("others.broadcastToast") ? "ON" : "OFF");
                break;
            case 4:
                button.displayString = String.format("Broadcast Chat: %s", mod.toggleBoolConfig("others.broadcastChat") ? "ON" : "OFF");
                break;
            case 5:
                this.showError = false;
                this.mod.setStringConfig("others.indicatorPath", this.mod.config.getDefaultConfig("others.indicatorPath"));
                ExternalIndicatorManager.image = null;
                break;
            case 6:
                this.showError = false;
                mod.scheduleTask(1, () -> new Thread(this::chooseFile).start());
                break;
            case 7:
                button.displayString = String.format("Broadcast Sounds: %s", mod.toggleBoolConfig("others.broadcastSounds") ? "ON" : "OFF");
                break;
            case 8:
                button.displayString = String.format("Connect From Anywhere: %s", mod.toggleBoolConfig("others.connectAnywhere") ? "ON" : "OFF");
                this.mod.refreshWptbStatus();
                this.mod.reassessRamperStatus();
                break;
            case 500:
                this.showIPOptions = !this.showIPOptions;
                button.displayString = String.format("Advanced Options: %s", this.showIPOptions ? "ON" : "OFF");
                this.hostInput.setVisible(this.showIPOptions);
                this.portInput.setVisible(this.showIPOptions);
                break;
            case 501:
                mod.fetchDPTBotIP();
                break;
            case 502: {
                DiscordWebSocketClient old = mod.websocketClient;
                mod.websocketClient = null;
                mod.isRamper = false;
                mod.tryingToConnect = false;
                if (old != null && !old.isClosed()) {
                    old.close();
                }
                mod.refreshWptbStatus();
                break;
            }
            case 999:
                this.saveIPSettings();
                this.mc.displayGuiScreen(this.parent);
                break;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.hostInput.drawTextBox();
        this.portInput.drawTextBox();
        this.discColorInput.drawTextBox();
        this.wptbColorInput.drawTextBox();
        this.larpColorInput.drawTextBox();
        this.drawCenteredString(fontRendererObj, "DPTBot Settings", width / 2, 20, 0xFFFFFF);
        this.drawCenteredString(fontRendererObj, String.format("isRamper: %b", mod.isRamper), this.width/2, this.height - 45 - 10, mod.isRamper ? 0xFF55FF55 : 0xFFFF5555);

        this.drawString(fontRendererObj, "§8[§xDISC§8] §xWeebify§f: Example Discord broadcast!", width/2 + 5, 154, DPTB2Utils.hexToInt(this.discColorInput.getText()));
        this.drawString(fontRendererObj, "§8[§yWPTB§8] §yWeebify§f: Example WPTB client broadcast!", width/2 + 5, 179, DPTB2Utils.hexToInt(this.wptbColorInput.getText()));
        this.drawString(fontRendererObj, "§8[§zLARP§8] §zWeebify§f: Example outside client broadcast!", width/2 + 5, 204, DPTB2Utils.hexToInt(this.larpColorInput.getText()));

        if (this.showError) {
            this.drawCenteredString(fontRendererObj, "Error loading custom indicator image:" + ExternalIndicatorManager.errorMessage, this.width/2, this.height - 70, 0xFF5555);
        }

        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(DPTB2Utils.MOD_ID, this.mod.getStringConfig("others.indicatorPath")));
        if (ExternalIndicatorManager.image != null) {
            Gui.drawScaledCustomSizeModalRect(
                    this.width/2 + 160, 125,
                    0, 0,
                    ExternalIndicatorManager.image.getWidth(), ExternalIndicatorManager.image.getHeight(),
                    20, 20,
                    ExternalIndicatorManager.image.getWidth(), ExternalIndicatorManager.image.getHeight()
            );
        } else {
            Gui.drawScaledCustomSizeModalRect(
                    this.width/2 + 160, 125,
                    0, 0,
                    256, 256,
                    20, 20,
                    256, 256
            );
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);
        this.hostInput.textboxKeyTyped(typedChar, keyCode);
        this.portInput.textboxKeyTyped(typedChar, keyCode);
        this.discColorInput.textboxKeyTyped(typedChar, keyCode);
        this.wptbColorInput.textboxKeyTyped(typedChar, keyCode);
        this.larpColorInput.textboxKeyTyped(typedChar, keyCode);
        this.saveIPSettings();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        this.hostInput.mouseClicked(mouseX, mouseY, mouseButton);
        this.portInput.mouseClicked(mouseX, mouseY, mouseButton);
        this.discColorInput.mouseClicked(mouseX, mouseY, mouseButton);
        this.wptbColorInput.mouseClicked(mouseX, mouseY, mouseButton);
        this.larpColorInput.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.hostInput.updateCursorCounter();
        this.portInput.updateCursorCounter();
        this.discColorInput.updateCursorCounter();
        this.wptbColorInput.updateCursorCounter();
        this.larpColorInput.updateCursorCounter();
    }

    private void saveIPSettings() {
        mod.setStringConfig("others.dptbotHost", this.hostInput.getText().trim());
        try {
            mod.setIntConfig("others.dptbotPort", Integer.parseInt(this.portInput.getText().trim()));
        } catch (NumberFormatException e) {
            // Handle invalid port input
        }

        String oldColors = mod.getStringConfig("others.discColor") + mod.getStringConfig("others.wptbColor") + mod.getStringConfig("others.larpColor");

        if (DPTB2Utils.hexToInt(this.discColorInput.getText()) != 0) {
            mod.setStringConfig("others.discColor", this.discColorInput.getText());
        }
        if (DPTB2Utils.hexToInt(this.wptbColorInput.getText()) != 0) {
            mod.setStringConfig("others.wptbColor", this.wptbColorInput.getText());
        }
        if (DPTB2Utils.hexToInt(this.larpColorInput.getText()) != 0) {
            mod.setStringConfig("others.larpColor", this.larpColorInput.getText());
        }

        String newColors = mod.getStringConfig("others.discColor") + mod.getStringConfig("others.wptbColor") + mod.getStringConfig("others.larpColor");
        if (!newColors.equals(oldColors)) {
            PatcherFontCache.invalidate(); // lines Patcher already cached still carry the old §x/§y/§z colour
        }
    }
}