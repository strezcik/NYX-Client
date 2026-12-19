package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.Move;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
abstract class KeysMixin extends ClientInput {
	@Inject(method = "tick", at = @At("RETURN"))
	private void nyx$keys(CallbackInfo ci) {
		Input now = Move.keys(keyPresses);
		if (now.equals(keyPresses)) return;
		keyPresses = now;
		moveVector = new Vec2((now.left() ? 1 : 0) - (now.right() ? 1 : 0), (now.forward() ? 1 : 0) - (now.backward() ? 1 : 0)).normalized();
	}
}
