package dev.nyxclient.ui;

import dev.nyxclient.Nyx;
import dev.nyxclient.ui.text.Face;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/**
 * Nyx's text styles. A style rides on a Component as a font tag; Ui.text reads the tag and
 * draws the text with Nyx's own renderer, never with Minecraft's bitmap font.
 */
public final class Type {
	/** A face at a size in units; shift nudges it down (positive) or up to sit on the layout line. */
	public record Style(Face face, float size, float shift, FontDescription tag) {
		Style(Face face, float size, float shift, String id) {
			this(face, size, shift, new FontDescription.Resource(Identifier.fromNamespaceAndPath(Nyx.ID, id)));
		}

		public MutableComponent of(Component text) {
			return raw(Lang.tr(text));
		}

		/** Names, addresses and whatever else somebody typed: never translated. */
		public MutableComponent raw(Component text) {
			return text.copy().withStyle(s -> s.withFont(tag));
		}

		public MutableComponent raw(String text) {
			return raw(Component.literal(text));
		}
	}

	public static final Style BODY = new Style(Face.SEMIBOLD, 8.5f, 0f, "body");
	public static final Style SMALL = new Style(Face.MEDIUM, 7f, 0.5f, "small");
	public static final Style TITLE = new Style(Face.DISPLAY_BOLD, 13f, -1f, "title");
	public static final Style ICON = new Style(Face.ICON, 8f, 0.5f, "icon");
	public static final Style DISPLAY = new Style(Face.DISPLAY_SEMIBOLD, 56f, 0f, "display");
	private static final Style[] ALL = {BODY, SMALL, TITLE, ICON, DISPLAY};

	private Type() {
	}

	/** The style a component was tagged with; untagged text is body. */
	public static Style of(Component text) {
		FontDescription font = text.getStyle().getFont();
		for (Style s : ALL) {
			if (s.tag.equals(font)) return s;
		}
		return BODY;
	}

	/** Labels and module names (Inter SemiBold, 8.5 units). */
	public static MutableComponent body(Component text) {
		return BODY.of(text);
	}

	public static MutableComponent body(String text) {
		return body(Component.literal(text));
	}

	/** Descriptions and captions (Inter Medium, 7 units). */
	public static MutableComponent small(Component text) {
		return SMALL.of(text);
	}

	public static MutableComponent small(String text) {
		return small(Component.literal(text));
	}

	/** Headings (Inter Display Bold, 13 units). */
	public static MutableComponent title(Component text) {
		return TITLE.of(text);
	}

	/** The big clock (Inter Display SemiBold, 56 units). */
	public static MutableComponent display(String text) {
		return DISPLAY.of(Component.literal(text));
	}

	/** A Lucide icon. */
	public static MutableComponent icon(char glyph) {
		return ICON.of(Component.literal(String.valueOf(glyph)));
	}
}
