package dev.nyxclient.module;

/** Sidebar entries, in order. icon is a Lucide glyph. */
public enum Category {
	HUD("HUD", Section.CLIENT, ''),
	KEYBINDS("Keybinds", Section.CLIENT, '\ue284'),
	VISUALS("Visuals", Section.MODULES, ''),
	WORLD("World", Section.MODULES, ''),
	PLAYER("Player", Section.MODULES, ''),
	/** No cheats, but some servers don't want them: worth asking before. */
	CAREFUL("Ask first", Section.MODULES, '\ue193'),
	/** Nyx+ only; without modules they don't show. */
	COMBAT("Combat", Section.PLUS, '\ue2b4'),
	MOVEMENT("Movement", Section.PLUS, '\ue3b9'),
	RENDER("Render", Section.PLUS, '\ue536'),
	INTERFACE("Interface", Section.STYLE, '');

	public final String label;
	public final Section section;
	public final char icon;

	Category(String label, Section section, char icon) {
		this.label = label;
		this.section = section;
		this.icon = icon;
	}

	public enum Section {
		CLIENT("Client"),
		MODULES("Modules"),
		PLUS("Nyx+"),
		STYLE("Style");

		public final String label;

		Section(String label) {
			this.label = label;
		}
	}
}
