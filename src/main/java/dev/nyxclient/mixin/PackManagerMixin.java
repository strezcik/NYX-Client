package dev.nyxclient.mixin;

import com.google.common.hash.HashCode;
import dev.nyxclient.ui.KeptPacks;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPackManager.class)
abstract class PackManagerMixin implements KeptPacks {
	@Shadow
	@Final
	private PackLoadFeedback packLoadFeedback;
	@Shadow
	@Final
	private List<?> packs;
	@Shadow
	private ServerPackManager.PackPromptStatus packPromptStatus;
	@Unique
	private final Set<UUID> nyx$kept = new HashSet<>();

	@Shadow
	public abstract void popPack(UUID id);

	@Override
	public void nyx$keep() {
		for (Object o : List.copyOf(packs)) {
			ServerPackAccess pack = (ServerPackAccess) o;
			if (pack.nyx$removed()) continue;
			// Without a hash nothing tells whether the file is still the same next time.
			if (pack.nyx$path() != null && pack.nyx$hash() != null) nyx$kept.add(pack.nyx$id());
			else popPack(pack.nyx$id());
		}
		if (!nyx$kept.isEmpty()) HOLDING.add(this);
	}

	@Override
	public void nyx$settle() {
		List.copyOf(nyx$kept).forEach(this::popPack);
		nyx$kept.clear();
	}

	@Inject(method = "pushPack", at = @At("HEAD"), cancellable = true)
	private void nyx$again(UUID id, URL url, HashCode hash, CallbackInfo ci) {
		if (nyx$kept.isEmpty()) return;
		if (nyx$kept.contains(id) && packPromptStatus == ServerPackManager.PackPromptStatus.ALLOWED) {
			for (Object o : packs) {
				ServerPackAccess pack = (ServerPackAccess) o;
				if (pack.nyx$removed() || !pack.nyx$id().equals(id) || !pack.nyx$hash().equals(hash)) continue;
				nyx$kept.remove(id);
				packLoadFeedback.reportUpdate(id, PackLoadFeedback.Update.ACCEPTED);
				packLoadFeedback.reportUpdate(id, PackLoadFeedback.Update.DOWNLOADED);
				packLoadFeedback.reportFinalResult(id, PackLoadFeedback.FinalResult.APPLIED);
				ci.cancel();
				return;
			}
		}
		nyx$settle();
	}

	@Inject(method = {"popAll", "rejectServerPacks"}, at = @At("HEAD"))
	private void nyx$gone(CallbackInfo ci) {
		nyx$settle();
	}
}
