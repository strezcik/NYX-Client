package dev.nyxclient.screen.menu;

import dev.nyxclient.host.WorldHost;
import dev.nyxclient.host.WorldHost.Guest;
import dev.nyxclient.host.WorldHost.State;
import dev.nyxclient.host.WorldHost.Word;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.impl.WorldHosting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/** Opens your single player world to friends, and shows who is at the door once it is. */
public final class NyxHostScreen extends NyxPanel {
	private static final float W = 440;
	private static final List<State> STEPS = List.of(State.BACKUP, State.PROGRAM, State.ADDRESS);

	/** Someone in the list; a ban has no guest behind it. */
	private record Entry(UUID id, String name, @Nullable Guest guest, boolean here) {
	}

	private State last = State.CLOSED;
	private final Anim page = new Anim(9f, 1f, Anim.Kind.OPEN);

	public NyxHostScreen(@Nullable Screen parent) {
		super("Open to friends", parent);
		WorldHost.look();
	}

	@Override
	public void tick() {
		// The world ended while this was open.
		if (minecraft.getSingleplayerServer() == null) minecraft.gui.setScreen(null);
	}

	@Override
	protected void content(GuiGraphicsExtractor g, float t) {
		var server = minecraft.getSingleplayerServer();
		if (server == null) return;
		State s = WorldHost.state();
		if ((s == State.CLOSED || s == State.OPEN || last == State.CLOSED || last == State.OPEN) && s != last) page.snap(0).to(1);
		last = s;
		float x = Ui.width() / 2 - W / 2, top = Math.max(84, Ui.height() / 2 - 176), p = page.get(), a = stagger(1) * p;
		backButton(g, 32, 28, stagger(0), this::back);
		Ui.text(g, Type.title(title), 80, 30, Anim.white(stagger(0)));
		Ui.text(g, Type.SMALL.raw(server.getWorldData().getLevelName()), 80, 48, Anim.white(stagger(0) * 0.5f));
		g.pose().pushMatrix();
		g.pose().translate(0, (1 - p) * 8);
		if (s == State.CLOSED) closed(g, x, top, a, server.getWorldData().isAllowCommands());
		else if (s == State.OPEN) open(g, x, top, a);
		else opening(g, x, top + 60, a, s);
		g.pose().popMatrix();
	}

	private void closed(GuiGraphicsExtractor g, float x, float y, float t, boolean cheats) {
		WorldHosting m = Modules.HOSTING;
		Boolean ready = WorldHost.ready();
		card(g, x, y, W, 230, t);
		float ix = x + 10, iw = W - 20, iy = y + 10;
		counter(g, "Guests at once", String.valueOf(m.most.get().intValue()), ix, iy, iw, t, () -> m.most.set(m.most.get() - 1), () -> m.most.set(m.most.get() + 1));
		iy += 34;
		iy += option(g, "Guests may use commands", cheats ? "Teleport, game mode, give and all the others" : "This world has commands switched off, so nobody can", ix, iy, iw, m.commands.get(), t, () -> m.commands.set(!m.commands.get())) + 4;
		option(g, "Back up the world first", "The last three are kept in the folder backups", ix, iy, iw, m.backup.get(), t, () -> m.backup.set(!m.backup.get()));
		float ny = y + 138;
		Glass.fill(g, x + 22, ny, W - 44, 0.5f, 0, Anim.white(t * 0.1f));
		boolean fetch = Boolean.FALSE.equals(ready);
		Ui.text(g, Type.small("Your friends need Nyx and the same Minecraft version. Nobody sees your address."), x + 22, ny + 11, Anim.white(t * 0.55f));
		Ui.text(g, Type.small(fetch ? "Nyx needs Cloudflare's program for this. It is downloaded once from GitHub, about 60 MB." : "The connection goes through Cloudflare, which is free and needs no account."), x + 22, ny + 23, Anim.white(t * (fetch ? 0.85f : 0.55f)));
		if (!WorldHost.problem().isEmpty()) Ui.text(g, Type.small(WorldHost.problem()), x + 22, y + 200, Anim.alpha(t) << 24 | 0xFFB4AC);
		String go = fetch ? "Download and open" : "Open world";
		float bw = Ui.textWidth(Type.body(go)) + 54;
		button(g, "open", x + W - 16 - bw, y + 184, bw, 32, fetch ? '\ue0b2' : ICON_DOOR, go, true, ready == null ? t * 0.4f : t, () -> {
			if (ready != null) WorldHost.open(minecraft, fetch);
		});
	}

	private void opening(GuiGraphicsExtractor g, float x, float y, float t, State s) {
		String[] names = {"Backing up the world", "Getting Cloudflare's program ready", "Waiting for an address"};
		card(g, x, y, W, 170, t);
		for (int i = 0; i < 3; i++) {
			int d = STEPS.indexOf(s) - i;
			float ry = y + 18 + i * 32, k = anim(names[i], d >= 0, 10f);
			if (d == 0) busy(g, x + 30, ry + 8, t);
			else if (d > 0) Text.icon(g, ICON_CHECK, 11, x + 30, ry + 8, Anim.white(t * 0.9f));
			else Glass.stroke(g, x + 25, ry + 3, 10, 10, 5, Anim.white(t * 0.2f));
			Ui.text(g, Type.body(names[i]), x + 50, ry + 2.5f, Anim.white(t * (0.35f + 0.65f * k) * (d > 0 ? 0.6f : 1)));
		}
		button(g, "cancel", x + W - 116, y + 124, 100, 32, (char) 0, "Cancel", false, t, WorldHost::stop);
	}

	private void open(GuiGraphicsExtractor g, float x, float y, float t) {
		card(g, x, y, W, 82, t);
		String code = WorldHost.code();
		Ui.text(g, Type.small("Code for your friends"), x + 20, y + 14, Anim.white(t * 0.5f));
		float cw = W - 40, size = 14;
		Text.draw(g, Face.DISPLAY_MEDIUM, size, Text.fit(Face.DISPLAY_MEDIUM, size, code, cw), x + 20, y + 26, Anim.white(t), 0);
		float bw = 92;
		button(g, "stop", x + 16, y + 50, bw, 24, ICON_X, "Close world", false, t, WorldHost::stop);
		String copy = copied("code") ? "Copied" : "Copy";
		button(g, "copy", x + W - 16 - bw, y + 50, bw, 24, copied("code") ? ICON_CHECK : ICON_COPY, copy, true, t, () -> copy("code", code));
		button(g, "new", x + W - 24 - bw * 2, y + 50, bw, 24, ICON_REFRESH, "New code", false, t, WorldHost::renew);

		List<Entry> list = entries();
		float ly = y + 94, lh = Math.min(250, Ui.height() - ly - 24);
		card(g, x, ly, W, lh, t);
		long here = list.stream().filter(Entry::here).count();
		Ui.text(g, Type.small(Lang.tr(here == 1 ? "%s guest in the world" : "%s guests in the world", String.valueOf(here))), x + 20, ly + 14, Anim.white(t * 0.5f));
		if (list.isEmpty()) {
			emptyState(g, x + W / 2, ly + lh / 2 - 26, ICON_USERS, "Nobody here yet", "Your friends press Code in the server list and paste it.", t);
			return;
		}
		list(g, "guests", x + 10, ly + 30, W - 20, lh - 38, ROW, list.size(), t, (i, ry, a) -> {
			Entry e = list.get(i);
			Guest q = e.guest;
			if (q == null) {
				person(g, e.id, e.name, Lang.tr("Banned"), 0, x + 10, ry, W - 20, false, a, null, List.of(new Tool(ICON_REFRESH, "Lift the ban", () -> WorldHost.unban(e.id))));
			} else if (q.waiting()) {
				float glow = 0.05f + 0.03f * (float) Math.sin(dev.nyxclient.ui.Sky.seconds() * 4);
				Glass.fill(g, x + 10, ry, W - 20, ROW - 4, 11, Anim.white(a * glow));
				person(g, e.id, e.name, Lang.tr("Wants to join"), 1, x + 10, ry, W - 196, false, a, null, List.of());
				button(g, "no" + e.id, x + W - 184, ry + 8, 78, 24, (char) 0, "Refuse", false, a, () -> WorldHost.answer(q, false));
				button(g, "yes" + e.id, x + W - 98, ry + 8, 78, 24, (char) 0, "Let in", true, a, () -> WorldHost.answer(q, true));
			} else {
				Tool ban = new Tool(ICON_BAN, "Ban for good", () -> WorldHost.ban(q));
				List<Tool> tools = q.word == Word.YES ? List.of(new Tool(ICON_USER_X, e.here ? "Remove" : "Don't let in again", () -> WorldHost.answer(q, false)), ban)
					: List.of(new Tool(ICON_CHECK, "Let in next time", () -> WorldHost.answer(q, true)), ban);
				String about = e.here ? "In the world" : q.word == Word.YES ? "May come in" : q.word == Word.NO ? "Refused" : "Knocked, but left";
				person(g, e.id, e.name, Lang.tr(about), e.here ? 1 : 0.3f, x + 10, ry, W - 20, false, a, null, tools);
			}
		});
	}

	private List<Entry> entries() {
		List<Entry> out = new ArrayList<>();
		var net = minecraft.getConnection();
		for (Guest q : WorldHost.guests()) out.add(new Entry(q.id, q.name, q, net != null && net.getPlayerInfo(q.id) != null));
		out.sort(Comparator.comparing((Entry e) -> !e.guest.waiting()).thenComparing(e -> !e.here).thenComparing(e -> e.name));
		WorldHost.bans().forEach((id, name) -> out.add(new Entry(id, name, null, false)));
		return out;
	}
}
