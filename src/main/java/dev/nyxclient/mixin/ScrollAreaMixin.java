package dev.nyxclient.mixin;

import dev.nyxclient.ui.SmoothScroll;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla jumps a list by a whole step per wheel notch; this glides there instead. */
@Mixin(AbstractScrollArea.class)
abstract class ScrollAreaMixin extends AbstractWidget implements SmoothScroll {
	@Shadow
	public abstract double scrollAmount();

	@Shadow
	public abstract void setScrollAmount(double amount);

	@Shadow
	protected abstract double scrollRate();

	@Shadow
	public abstract int maxScrollAmount();

	@Unique
	private double nyx$target = Double.NaN, nyx$set;
	@Unique
	private long nyx$last;

	ScrollAreaMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	@Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
	private void nyx$wheel(double mx, double my, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
		if (!visible || !VanillaStyle.enabled()) return;
		double from = Double.isNaN(nyx$target) ? scrollAmount() : nyx$target;
		nyx$target = Mth.clamp(from - sy * scrollRate(), 0, maxScrollAmount());
		nyx$set = scrollAmount();
		nyx$last = System.nanoTime();
		cir.setReturnValue(true);
	}

	@Override
	public void nyx$step() {
		if (Double.isNaN(nyx$target)) return;
		// Something else moved it (dragging, keyboard selection): that wins.
		if (scrollAmount() != nyx$set) {
			nyx$target = Double.NaN;
			return;
		}
		long now = System.nanoTime();
		double dt = Math.min((now - nyx$last) / 1e9, 0.1);
		nyx$last = now;
		double v = scrollAmount() + (nyx$target - scrollAmount()) * (1 - Math.exp(-dt * 16));
		if (Math.abs(nyx$target - v) < 0.25) {
			v = nyx$target;
			nyx$target = Double.NaN;
		}
		setScrollAmount(v);
		nyx$set = scrollAmount();
	}
}
