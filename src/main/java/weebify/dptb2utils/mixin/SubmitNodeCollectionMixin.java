package weebify.dptb2utils.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import weebify.dptb2utils.DPTB2Utils;


@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin {
    @WrapOperation(
            method = "submitNameTag(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZILnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;nameTag(Lorg/joml/Matrix4f;FFLnet/minecraft/util/FormattedCharSequence;IIILnet/minecraft/client/gui/Font$DisplayMode;)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Submit;"
            )
    )
    private TextFeatureRenderer.Submit dptb2$addIndicator(
            Matrix4f tagPose, float tagX, float tagY, FormattedCharSequence tagText,
            int tagLight, int tagColor, int tagBackground, Font.DisplayMode tagMode,
            Operation<TextFeatureRenderer.Submit> original,
            @Local(argsOnly = true, name = "poseStack") PoseStack poseStack,
            @Local(argsOnly = true, name = "name") Component name,
            @Local(argsOnly = true, name = "seeThrough") boolean seeThrough
    ) {
        TextFeatureRenderer.Submit result = original.call(tagPose, tagX, tagY, tagText, tagLight, tagColor, tagBackground, tagMode);

        DPTB2Utils mod = DPTB2Utils.getInstance();
        if (!mod.isInDPTB2 || mod.websocketClient == null) return result;

        String nameString = name.getString();
        if (mod.websocketClient.clientsList.stream().noneMatch(nameString::contains)) return result;

        Identifier id = Identifier.fromNamespaceAndPath(DPTB2Utils.MOD_ID, mod.getStringConfig("others.indicatorPath"));

        // seethorugh
        RenderType iconType;
        int iconColor;
        int iconLight;
        if (tagMode == Font.DisplayMode.SEE_THROUGH) {
            iconType = RenderTypes.textSeeThrough(id);
            iconColor = 0x80FFFFFF;
            iconLight = tagLight;
        } else if (seeThrough) {
            iconType = RenderTypes.text(id);
            iconColor = CommonColors.WHITE;
            iconLight = LightCoordsUtil.lightCoordsWithEmission(tagLight, 2);
        } else {
            iconType = RenderTypes.text(id);
            iconColor = 0x80FFFFFF;
            iconLight = tagLight;
        }

        float iconX = -tagX + 2;
        float iconY = tagY;

        ((OrderedSubmitNodeCollector) (Object) this).submitCustomGeometry(poseStack, iconType, (p, vc) -> {
            // tl, bl, br, tr
            vc.addVertex(p, iconX, iconY, 0).setUv(0, 0).setLight(iconLight).setColor(iconColor);
            vc.addVertex(p, iconX, iconY + 9, 0).setUv(0, 1).setLight(iconLight).setColor(iconColor);
            vc.addVertex(p, iconX + 9, iconY + 9, 0).setUv(1, 1).setLight(iconLight).setColor(iconColor);
            vc.addVertex(p, iconX + 9, iconY, 0).setUv(1, 0).setLight(iconLight).setColor(iconColor);
        });

        return result;
    }
}