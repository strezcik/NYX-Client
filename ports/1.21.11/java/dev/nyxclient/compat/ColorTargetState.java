package dev.nyxclient.compat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import java.util.Optional;

public record ColorTargetState(Optional<BlendFunction> blend) {
	public static final ColorTargetState DEFAULT = new ColorTargetState(Optional.empty());

	public ColorTargetState(BlendFunction blend) {
		this(Optional.of(blend));
	}
}
