package dev.nyxclient.module.impl;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;

/** Hold the key and scroll: the column above the held slot turns through your hand. */
public final class HotbarScroll extends Module {
	public HotbarScroll() {
		super("hotbar_scroll", Category.PLAYER, "Hotbar Scroll", "Hold the key and scroll to bring items down from your inventory", false);
		holdKey(InputConstants.KEY_X);
	}
}
