package weebify.dptb2utils.gui.widget;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.Consumer;

public class HudScaleSliderWidget extends AbstractSliderButton {
    public static final float MIN_SCALE = 0.5f;
    public static final float MAX_SCALE = 2.5f;
    public static final float STEP = 0.05f;

    private final Consumer<Float> onScaleChange;
    private float currentScale;

    public HudScaleSliderWidget(int x, int y, int width, int height, float initialScale, Consumer<Float> onScaleChange) {
        super(x, y, width, height, Component.empty(), toSliderValue(initialScale));
        this.onScaleChange = onScaleChange;
        this.currentScale = snapAndClamp(initialScale);
        this.updateMessage();
    }

    public static float snapAndClamp(float scale) {
        float clamped = Mth.clamp(scale, MIN_SCALE, MAX_SCALE);
        return Math.round(clamped / STEP) * STEP;
    }

    private static double toSliderValue(float scale) {
        float clamped = snapAndClamp(scale);
        return (clamped - MIN_SCALE) / (MAX_SCALE - MIN_SCALE);
    }

    public void setScale(float scale) {
        this.currentScale = snapAndClamp(scale);
        this.value = toSliderValue(this.currentScale);
        this.updateMessage();
    }

    @Override
    protected void updateMessage() {
        this.setMessage(Component.literal(String.format("Scale: %.2fx", this.currentScale)));
    }

    @Override
    protected void applyValue() {
        float raw = (float) (MIN_SCALE + this.value * (MAX_SCALE - MIN_SCALE));
        this.currentScale = snapAndClamp(raw);
        this.value = toSliderValue(this.currentScale);
        this.updateMessage();
        if (this.onScaleChange != null) {
            this.onScaleChange.accept(this.currentScale);
        }
    }
}
