package weebify.dptb2utils.gui.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import weebify.dptb2utils.DPTB2Utils;
import weebify.dptb2utils.utils.MicroTimerManager;

import java.util.function.Consumer;

public class DraggableMicroTimer extends AbstractWidget {
    private enum Corner { NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    private static final int HANDLE_RADIUS = 5;
    private static final int HANDLE_DRAW = 2;

    private boolean dragging = false;
    private Corner resizingCorner = Corner.NONE;
    private final String event;
    private final String eventTime, trafficTime, doorTime, blessingTime, bankTime;
    private int dragOffsetX, dragOffsetY;
    private float anchorCornerX, anchorCornerY;

    public final int baseWidth;
    public final int baseHeight;
    public float relX, relY;
    public float scale;
    private Consumer<Float> onScaleChange;

    public DraggableMicroTimer(float relX, float relY, float scale, String eventTime, String trafficTime, String doorTime, String blessingTime, String bankTime, String event) {
        super(0, 0,
                computeWidth(event, eventTime, trafficTime, doorTime, blessingTime, bankTime),
                computeHeight(),
                Component.nullToEmpty(eventTime));
        this.baseWidth = this.width;
        this.baseHeight = this.height;
        this.relX = relX;
        this.relY = relY;
        this.scale = HudScaleSliderWidget.snapAndClamp(scale);
        this.event = event;
        this.eventTime = eventTime;
        this.trafficTime = trafficTime;
        this.doorTime = doorTime;
        this.blessingTime = blessingTime;
        this.bankTime = bankTime;
    }

    public void setOnScaleChange(Consumer<Float> onScaleChange) {
        this.onScaleChange = onScaleChange;
    }

    public void setScale(float scale) {
        this.scale = HudScaleSliderWidget.snapAndClamp(scale);
        Minecraft client = Minecraft.getInstance();
        clampAndSync(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
    }

    private static int computeWidth(String event, String eventTime, String trafficTime, String doorTime, String blessingTime, String bankTime) {
        Font font = Minecraft.getInstance().font;
        int width = Math.max(
                Math.max(
                        font.width(String.format("%s%s§r (%s§r)", MicroTimerManager.eventPrefix, event, eventTime)),
                        Math.max(
                                font.width(String.format("%s%s§r (%s§r)", MicroTimerManager.trafficPrefix, MicroTimerManager.LIGHTS_LIST[0], trafficTime)),
                                font.width(String.format("%s%s§r (%s§r)", MicroTimerManager.trafficPrefix, MicroTimerManager.LIGHTS_LIST[1], trafficTime))
                        )
                ),
                Math.max(
                        font.width(String.format("%s%s§r (%s§r)", MicroTimerManager.doorPrefix, "N/A", doorTime)),
                        font.width(String.format("%s%s", MicroTimerManager.blessingPrefix, blessingTime))
                )
        );
        width = Math.max(width, font.width(String.format("%s%s§r (%s§r)", MicroTimerManager.bankPrefix, bankTime, MicroTimerManager.BANK_LIST[1])));
        return width + 8;
    }

    private static int computeHeight() {
        int lineCount = 5;
        return lineCount * (Minecraft.getInstance().font.lineHeight + 3) + 5;
    }

    public void updatePosition(int screenWidth, int screenHeight) {
        this.setX((int) (screenWidth * relX));
        this.setY((int) (screenHeight * relY));
        clampAndSync(screenWidth, screenHeight);
    }

    private int scaledWidth() {
        return Math.max(1, Math.round(baseWidth * scale));
    }

    private int scaledHeight() {
        return Math.max(1, Math.round(baseHeight * scale));
    }

    private void clampAndSync(int screenWidth, int screenHeight) {
        int sw = scaledWidth();
        int sh = scaledHeight();
        int clampedX = Math.max(0, Math.min(this.getX(), Math.max(0, screenWidth - sw)));
        int clampedY = Math.max(0, Math.min(this.getY(), Math.max(0, screenHeight - sh)));
        this.setX(clampedX);
        this.setY(clampedY);
        if (screenWidth > 0) this.relX = (float) clampedX / screenWidth;
        if (screenHeight > 0) this.relY = (float) clampedY / screenHeight;
    }

    private Corner getCornerAt(double mouseX, double mouseY) {
        int left = getX();
        int top = getY();
        int right = left + scaledWidth();
        int bottom = top + scaledHeight();

        if (Math.abs(mouseX - left) <= HANDLE_RADIUS && Math.abs(mouseY - top) <= HANDLE_RADIUS) return Corner.TOP_LEFT;
        if (Math.abs(mouseX - right) <= HANDLE_RADIUS && Math.abs(mouseY - top) <= HANDLE_RADIUS) return Corner.TOP_RIGHT;
        if (Math.abs(mouseX - left) <= HANDLE_RADIUS && Math.abs(mouseY - bottom) <= HANDLE_RADIUS) return Corner.BOTTOM_LEFT;
        if (Math.abs(mouseX - right) <= HANDLE_RADIUS && Math.abs(mouseY - bottom) <= HANDLE_RADIUS) return Corner.BOTTOM_RIGHT;
        return Corner.NONE;
    }

    private void addLine(GuiGraphicsExtractor graphics, int cursorY, String line) {
        Font renderer = Minecraft.getInstance().font;
        DPTB2Utils mod = DPTB2Utils.getInstance();
        graphics.text(
                renderer, line,
                4,
                cursorY,
                CommonColors.WHITE,
                mod.getBoolConfig("microTimer.textShadow")
        );
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Font renderer = Minecraft.getInstance().font;
        DPTB2Utils mod = DPTB2Utils.getInstance();

        graphics.pose().pushMatrix();
        graphics.pose().translate(getX(), getY());
        graphics.pose().scale(scale, scale);

        if (mod.getBoolConfig("microTimer.renderBackground")) {
            graphics.fill(0, 0, baseWidth, baseHeight, 0x63000000);
        }

        int cursorY = 4;
        this.addLine(graphics, cursorY, String.format("%s%s§r (%s§r)", MicroTimerManager.eventPrefix, this.event, this.eventTime));
        cursorY += renderer.lineHeight + 3;
        this.addLine(graphics, cursorY, String.format("%s%s", MicroTimerManager.blessingPrefix, this.blessingTime));
        cursorY += renderer.lineHeight + 3;
        this.addLine(graphics, cursorY, String.format("%s%s§r (%s§r)", MicroTimerManager.trafficPrefix, MicroTimerManager.LIGHTS_LIST[0], this.trafficTime));
        cursorY += renderer.lineHeight + 3;
        this.addLine(graphics, cursorY, String.format("%s%s§r (%s§r)", MicroTimerManager.doorPrefix, "N/A", this.doorTime));
        cursorY += renderer.lineHeight + 3;
        this.addLine(graphics, cursorY, String.format("%s%s§r (%s§r)", MicroTimerManager.bankPrefix, this.bankTime, MicroTimerManager.BANK_LIST[1]));

        graphics.pose().popMatrix();

        int left = getX();
        int top = getY();
        int right = left + scaledWidth();
        int bottom = top + scaledHeight();
        Corner hovered = getCornerAt(mouseX, mouseY);

        graphics.fill(left, top, right, top + 1, 0x55FFFFFF);
        graphics.fill(left, bottom - 1, right, bottom, 0x55FFFFFF);
        graphics.fill(left, top, left + 1, bottom, 0x55FFFFFF);
        graphics.fill(right - 1, top, right, bottom, 0x55FFFFFF);

        drawHandle(graphics, left, top, hovered == Corner.TOP_LEFT || resizingCorner == Corner.TOP_LEFT);
        drawHandle(graphics, right, top, hovered == Corner.TOP_RIGHT || resizingCorner == Corner.TOP_RIGHT);
        drawHandle(graphics, left, bottom, hovered == Corner.BOTTOM_LEFT || resizingCorner == Corner.BOTTOM_LEFT);
        drawHandle(graphics, right, bottom, hovered == Corner.BOTTOM_RIGHT || resizingCorner == Corner.BOTTOM_RIGHT);
    }

    private static void drawHandle(GuiGraphicsExtractor graphics, int cx, int cy, boolean active) {
        int color = active ? 0xFFFFFF55 : 0xFFFFFFFF;
        graphics.fill(cx - HANDLE_DRAW, cy - HANDLE_DRAW, cx + HANDLE_DRAW, cy + HANDLE_DRAW, color);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        if (getCornerAt(mouseX, mouseY) != Corner.NONE) return true;
        return mouseX >= this.getX() && mouseX < this.getX() + scaledWidth() &&
               mouseY >= this.getY() && mouseY < this.getY() + scaledHeight();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();

        if (button == 0) {
            Corner corner = getCornerAt(mouseX, mouseY);
            if (corner != Corner.NONE) {
                resizingCorner = corner;
                int left = getX();
                int top = getY();
                int right = left + scaledWidth();
                int bottom = top + scaledHeight();
                switch (corner) {
                    case TOP_LEFT -> { anchorCornerX = right; anchorCornerY = bottom; }
                    case TOP_RIGHT -> { anchorCornerX = left; anchorCornerY = bottom; }
                    case BOTTOM_LEFT -> { anchorCornerX = right; anchorCornerY = top; }
                    case BOTTOM_RIGHT -> { anchorCornerX = left; anchorCornerY = top; }
                    default -> {}
                }
                return true;
            }
            if (this.isMouseOver(mouseX, mouseY)) {
                dragging = true;
                dragOffsetX = (int) (mouseX - this.getX());
                dragOffsetY = (int) (mouseY - this.getY());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (click.button() == 0 && (dragging || resizingCorner != Corner.NONE)) {
            dragging = false;
            resizingCorner = Corner.NONE;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double dx, double dy) {
        double mouseX = click.x();
        double mouseY = click.y();
        Minecraft client = Minecraft.getInstance();
        int screenWidth = client.getWindow().getGuiScaledWidth();
        int screenHeight = client.getWindow().getGuiScaledHeight();

        if (resizingCorner != Corner.NONE) {
            float sx = (float) Math.abs(mouseX - anchorCornerX) / baseWidth;
            float sy = (float) Math.abs(mouseY - anchorCornerY) / baseHeight;
            float newScale = HudScaleSliderWidget.snapAndClamp(Math.max(sx, sy));
            this.scale = newScale;

            int sw = scaledWidth();
            int sh = scaledHeight();
            switch (resizingCorner) {
                case TOP_LEFT -> {
                    this.setX(Math.round(anchorCornerX - sw));
                    this.setY(Math.round(anchorCornerY - sh));
                }
                case TOP_RIGHT -> {
                    this.setX(Math.round(anchorCornerX));
                    this.setY(Math.round(anchorCornerY - sh));
                }
                case BOTTOM_LEFT -> {
                    this.setX(Math.round(anchorCornerX - sw));
                    this.setY(Math.round(anchorCornerY));
                }
                case BOTTOM_RIGHT -> {
                    this.setX(Math.round(anchorCornerX));
                    this.setY(Math.round(anchorCornerY));
                }
                default -> {}
            }
            clampAndSync(screenWidth, screenHeight);
            if (this.onScaleChange != null) {
                this.onScaleChange.accept(this.scale);
            }
            return true;
        }

        if (dragging) {
            this.setX((int) (mouseX - dragOffsetX));
            this.setY((int) (mouseY - dragOffsetY));
            clampAndSync(screenWidth, screenHeight);
            return true;
        }
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {}
}
