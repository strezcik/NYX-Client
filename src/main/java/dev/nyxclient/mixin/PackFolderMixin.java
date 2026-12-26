package dev.nyxclient.mixin;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.validation.DirectoryValidator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Resource packs may lie in folders, one level deep. Their id is file/folder/name. */
@Mixin(FolderRepositorySource.class)
abstract class PackFolderMixin {
	@Shadow
	@Final
	private Path folder;
	@Shadow
	@Final
	private PackType packType;
	@Shadow
	@Final
	private PackSource packSource;
	@Shadow
	@Final
	private DirectoryValidator validator;

	@Inject(method = "loadPacks", at = @At("TAIL"))
	private void nyx$folders(Consumer<Pack> result, CallbackInfo ci) {
		if (packType != PackType.CLIENT_RESOURCES || !Files.isDirectory(folder)) return;
		try (DirectoryStream<Path> all = Files.newDirectoryStream(folder, p -> Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) && !Files.exists(p.resolve("pack.mcmeta")))) {
			for (Path in : all) {
				FolderRepositorySource.discoverPacks(in, validator, (content, resources) -> {
					String name = content.getFileName().toString();
					Pack pack = Pack.readMetaAndCreate(new PackLocationInfo("file/" + in.getFileName() + "/" + name, Component.literal(name), packSource, Optional.empty()), resources, packType, new PackSelectionConfig(false, Pack.Position.TOP, false));
					if (pack != null) result.accept(pack);
				});
			}
		} catch (IOException e) {
			LogUtils.getLogger().warn("Couldn't look for packs in the folders of {}", folder, e);
		}
	}
}
