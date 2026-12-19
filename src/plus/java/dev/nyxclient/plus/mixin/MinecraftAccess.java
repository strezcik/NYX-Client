package dev.nyxclient.plus.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftAccess {
	@Invoker("startAttack")
	boolean nyx$attack();

	@Invoker("startUseItem")
	void nyx$use();

	@Accessor("rightClickDelay")
	int nyx$useDelay();

	@Accessor("rightClickDelay")
	void nyx$useDelay(int ticks);
}
