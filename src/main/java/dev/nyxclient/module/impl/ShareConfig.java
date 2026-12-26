package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Codes;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import net.minecraft.client.Minecraft;

/** The whole setup as a code to send to a friend, and theirs to use here. */
public final class ShareConfig extends Flag {
	private final Setting.Action undo;
	private long copied, asked, refused, used;

	public ShareConfig() {
		super("share_config", Category.INTERFACE, "Share Config", "Your whole setup as a code: HUD layout, keys and every setting", true);
		action("copy", "Your config", () -> fresh(copied) ? "Copied" : "Copy code", () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(Codes.make(null));
			copied = System.currentTimeMillis();
		});
		action("paste", "A friend's config", this::pasteLabel, this::paste);
		undo = action("undo", "Go back to before the last code", () -> "Undo", this::undo);
		undo.hidden = true;
	}

	@Override
	public boolean canToggle() {
		return false;
	}

	private static boolean fresh(long since) {
		return System.currentTimeMillis() - since < 3000;
	}

	private String pasteLabel() {
		return fresh(refused) ? "No code found" : fresh(used) ? "Done" : fresh(asked) ? "Replace settings?" : "Paste code";
	}

	/** Asks once more: a code can change every setting. */
	private void paste() {
		var code = Codes.read(Minecraft.getInstance().keyboardHandler.getClipboard());
		long now = System.currentTimeMillis();
		if (code == null) refused = now;
		else if (!fresh(asked)) {
			asked = now;
			refused = used = 0;
		} else {
			asked = 0;
			used = now;
			Codes.use(code);
			undo.hidden = false;
		}
	}

	private void undo() {
		Codes.undo();
		undo.hidden = true;
	}

	@Override
	public void tick() {
		// Another profile came up: what was before the code belongs to the old one.
		if (!Codes.canUndo()) undo.hidden = true;
	}
}
