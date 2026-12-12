package weebify.dptb2utils.gui.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import weebify.dptb2utils.DPTB2Utils;
import weebify.dptb2utils.utils.ItemCooldownManager;

import java.util.Map;
import java.util.function.Consumer;

public class DraggableItemCooldown extends AbstractWidget {
    private enum Corner { NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    private static final int HANDLE_RADIUS = 5;
    private static final int HANDLE_DRAW = 2;
    private static final int padding = 5;
    private static final int lineHeight = 20;

    private boolean dragging = false;
    private Corner resizingCorner = Corner.NONE;
    private int dragOffsetX, dragOffsetY;
    private float anchorCornerX, anchorCornerY;

    private final Map<String, Integer> itemCooldowns;
    public final int baseWidth;
    public final int baseHeight;
    public float relX, relY;
    public float scale;
    private Consumer<Float> onScaleChange;

    public DraggableItemCooldown(float relX, float relY, float scale, Map<String, Integer> itemCooldowns) {
        super(0, 0, 0, 0, Component.nullToEmpty(""));
        int maxWidth = 0;
        for (String itemName : itemCooldowns.keySet()) {
            int ticksLeft = itemCooldowns.get(itemName);
            ItemCooldownManager.Items item = ItemCooldownManager.Items.NAME_MAP.get(itemName);
            int barWidth = (int) (0.2 * item.cooldown);
            int textWidth = Minecraft.getInstance().font.width((ticksLeft / 20) + "s");
            maxWidth = Math.max(maxWidth, padding + 20 + barWidth + 6 + textWidth + padding);
        }
        int totalHeight = itemCooldowns.size() * lineHeight + padding;

        this.baseWidth = maxWidth;
        this.baseHeight = totalHeight;
        this.setWidth(maxWidth);
        this.setHeight(totalHeight);
        this.relX = relX;
        this.relY = relY;
        this.scale = HudScaleSliderWidget.snapAndClamp(scale);
        this.itemCooldowns = itemCooldowns;
    }

    public void setOnScaleChange(Consumer<Float> onScaleChange) {
        this.onScaleChange = onScaleChange;
    }

    public void setScale(float scale) {
        this.scale = HudScaleSliderWidget.snapAndClamp(scale);
        Minecraft client = Minecraft.getInstance();
        clampAndSync(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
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

    private boolean isAlignLeft() {
        return DPTB2Utils.getInstance().getStringConfig("itemCooldown.textAlign").equals("left");
    }

    private void clampAndSync(int screenWidth, int screenHeight) {
        int sw = scaledWidth();
        int sh = scaledHeight();
        int minX = isAlignLeft() ? 0 : sw;
        int maxX = isAlignLeft() ? Math.max(0, screenWidth - sw) : screenWidth;
        int clampedX = Math.max(minX, Math.min(this.getX(), maxX));
        int clampedY = Math.max(0, Math.min(this.getY(), Math.max(0, screenHeight - sh)));
        this.setX(clampedX);
        this.setY(clampedY);
        if (screenWidth > 0) this.relX = (float) clampedX / screenWidth;
        if (screenHeight > 0) this.relY = (float) clampedY / screenHeight;
    }

    private int boxLeft() {
        return isAlignLeft() ? getX() : getX() - scaledWidth();
    }

    private int boxRight() {
        return isAlignLeft() ? getX() + scaledWidth() : getX();
    }

    private Corner getCornerAt(double mouseX, double mouseY) {
        int left = boxLeft();
        int top = getY();
        int right = boxRight();
        int bottom = top + scaledHeight();

        if (Math.abs(mouseX - left) <= HANDLE_RADIUS && Math.abs(mouseY - top) <= HANDLE_RADIUS) return Corner.TOP_LEFT;
        if (Math.abs(mouseX - right) <= HANDLE_RADIUS && Math.abs(mouseY - top) <= HANDLE_RADIUS) return Corner.TOP_RIGHT;
        if (Math.abs(mouseX - left) <= HANDLE_RADIUS && Math.abs(mouseY - bottom) <= HANDLE_RADIUS) return Corner.BOTTOM_LEFT;
        if (Math.abs(mouseX - right) <= HANDLE_RADIUS && Math.abs(mouseY - bottom) <= HANDLE_RADIUS) return Corner.BOTTOM_RIGHT;
        return Corner.NONE;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Minecraft mc = Minecraft.getInstance();
        DPTB2Utils mod = DPTB2Utils.getInstance();
        boolean alignLeft = isAlignLeft();

        graphics.pose().pushMatrix();
        graphics.pose().translate(getX(), getY());
        graphics.pose().scale(scale, scale);

        if (mod.getBoolConfig("itemCooldown.renderBackground")) {
            graphics.fill(
                    alignLeft ? 0 : -baseWidth,
                    0,
                    alignLeft ? baseWidth : 0,
                    baseHeight,
                    0x63000000
            );
        }

        int i = 0;
        for (Map.Entry<String, Integer> entry : itemCooldowns.entrySet()) {
            String itemName = entry.getKey();
            int ticksLeft = entry.getValue();
            ItemCooldownManager.Items item = ItemCooldownManager.Items.NAME_MAP.get(itemName);

            int x = alignLeft ? padding : -padding - 16;
            int y = padding + i * lineHeight;
            graphics.blit(RenderPipelines.GUI_TEXTURED, item.texture, x, y, 0, 0, 16, 16, 16, 16);

            int barWidth = (int) (0.2 * item.cooldown);
            int barHeight = 8;
            int barX = alignLeft ? x + 20 : x - 4 - barWidth;
            int barY = y + 4;
            int total = item.cooldown;
            float progress = (float) ticksLeft / total;
            int filled = (int) (barWidth * progress);

            graphics.fill(barX, barY, barX + barWidth, barY + barHeight, 0xFF555555);
            if (alignLeft) graphics.fill(barX, barY, barX + filled, barY + barHeight, lerpColor(0xFF55FF55, 0xFFFF5555, progress));
            else graphics.fill(barX + barWidth - filled, barY, barX + barWidth, barY + barHeight, lerpColor(0xFF55FF55, 0xFFFF5555, progress));

            int seconds = ticksLeft / 20;
            String text = seconds + "s";
            int textX = alignLeft ? barX + barWidth + 6 : barX - 6 - mc.font.width(text);
            graphics.text(mc.font, text, textX, barY, 0xFFFFFFFF, mod.getBoolConfig("itemCooldown.textShadow"));

            i++;
        }

        graphics.pose().popMatrix();

        int left = boxLeft();
        int top = getY();
        int right = boxRight();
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

    private static int lerpColor(int startColor, int endColor, float t) {
        t = Math.max(0.0f, Math.min(1.0f, t));

        int a1 = (startColor >> 24) & 0xFF;
        int r1 = (startColor >> 16) & 0xFF;
        int g1 = (startColor >> 8) & 0xFF;
        int b1 = startColor & 0xFF;

        int a2 = (endColor >> 24) & 0xFF;
        int r2 = (endColor >> 16) & 0xFF;
        int g2 = (endColor >> 8) & 0xFF;
        int b2 = endColor & 0xFF;

        int a = (int) (a1 + (a2 - a1) * t);
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        if (getCornerAt(mouseX, mouseY) != Corner.NONE) return true;
        return mouseX >= boxLeft() && mouseX < boxRight() &&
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
                int left = boxLeft();
                int top = getY();
                int right = boxRight();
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
            boolean alignLeft = isAlignLeft();
            int newLeft = switch (resizingCorner) {
                case TOP_LEFT, BOTTOM_LEFT -> Math.round(anchorCornerX - sw);
                case TOP_RIGHT, BOTTOM_RIGHT -> Math.round(anchorCornerX);
                default -> boxLeft();
            };
            int newTop = switch (resizingCorner) {
                case TOP_LEFT, TOP_RIGHT -> Math.round(anchorCornerY - sh);
                case BOTTOM_LEFT, BOTTOM_RIGHT -> Math.round(anchorCornerY);
                default -> getY();
            };

            this.setX(alignLeft ? newLeft : newLeft + sw);
            this.setY(newTop);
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
