package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor Transparency: the armor of players as glass, drawn after water so nothing disappears behind it. */
@Mixin(EquipmentLayerRenderer.class)
abstract class ArmorMixin {
	private static final String RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";
	private static final String TYPE = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;";

	@Unique
	private float nyx$alpha = 1;

	@Inject(method = RENDER, at = @At("HEAD"), cancellable = true)
	private void nyx$whose(EquipmentClientInfo.LayerType layer, ResourceKey<EquipmentAsset> asset, Model<?> model, Object state, ItemStack stack, PoseStack pose, SubmitNodeCollector nodes, int light, @Nullable Identifier texture, int outline, int order, CallbackInfo ci) {
		nyx$alpha = 1;
		if (!Modules.CLEAR_ARMOR.enabled() || !(state instanceof AvatarRenderState avatar) || layer == EquipmentClientInfo.LayerType.WINGS) return;
		var player = Minecraft.getInstance().player;
		nyx$alpha = (player != null && avatar.id == player.getId() ? Modules.CLEAR_ARMOR_OWN : Modules.CLEAR_ARMOR_OTHERS).get() / 100;
		if (nyx$alpha < 0.11f) ci.cancel();
	}

	@WrapOperation(method = RENDER, at = {@At(value = "INVOKE", target = TYPE + "armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"),
		@At(value = "INVOKE", target = TYPE + "armorCutoutNoCullGlint(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;")})
	private RenderType nyx$clear(Identifier texture, Operation<RenderType> original) {
		return nyx$alpha < 1 ? RenderTypes.entityTranslucent(texture) : original.call(texture);
	}

	@WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = TYPE + "armorTrim(Lnet/minecraft/resources/Identifier;Z)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
	private RenderType nyx$clearTrim(Identifier texture, boolean decal, Operation<RenderType> original) {
		return nyx$alpha < 1 ? RenderTypes.entityTranslucent(texture) : original.call(texture, decal);
	}

	@WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"))
	private <S> void nyx$submit(OrderedSubmitNodeCollector out, Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int color, @Nullable UvMapping uv, int outline, Operation<Void> original) {
		if (nyx$alpha >= 1 || !(out instanceof SubmitNodeCollection nodes)) {
			original.call(out, model, state, pose, type, light, overlay, color, uv, outline);
			return;
		}
		if (type == RenderTypes.trimmedArmorGlint()) return;
		int faded = Math.round((color >>> 24) * nyx$alpha) << 24 | color & 0xFFFFFF;
		nodes.afterTerrain.submit(new ModelFeatureRenderer.Submit<>(type, pose.last().copy(), model, state, light, overlay, faded, uv, null));
	}
}
