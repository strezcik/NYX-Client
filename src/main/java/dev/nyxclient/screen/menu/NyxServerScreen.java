package dev.nyxclient.screen.menu;

import dev.nyxclient.host.TunnelGuest;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Multiplayer: saved servers as cards that fill in live as each one answers its ping. */
public final class NyxServerScreen extends NyxListScreen<ServerData> {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(5,
		new ThreadFactoryBuilder().setNameFormat("Nyx Server Pinger #%d").setDaemon(true).build());

	private static final char STAR = '\ue176', ICON_KEY = '\ue0fd';

	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private ServerList servers;
	private final List<ServerData> list = new ArrayList<>();
	/** Servers whose ping was already added to their history. */
	private final java.util.Set<ServerData> noted = new java.util.HashSet<>();
	private final Map<ServerData, FaviconTexture> icons = new HashMap<>();
	private final Map<ServerData, byte[]> iconBytes = new HashMap<>();

	/** The open dialog, or null. */
	private @Nullable Dialog dialog;
	private final Anim dialogAnim = new Anim(14f, 0f, Anim.Kind.OPEN);

	public NyxServerScreen(Screen parent) {
		super(Component.translatable("multiplayer.title"), parent, "Search servers");
	}

	@Override
	protected void init() {
		super.init();
		if (servers == null) reload();
	}

	private void reload() {
		pinger.removeAll();
		icons.values().forEach(FaviconTexture::close);
		icons.clear();
		iconBytes.clear();
		servers = new ServerList(minecraft);
		servers.load();
		list.clear();
		for (int i = 0; i < servers.size(); i++) list.add(servers.get(i));
		favoritesFirst();
		noted.clear();
		selected = null;
		list.forEach(this::ping);
	}

	/** Favourites on top, otherwise in the saved order. */
	private void favoritesFirst() {
		list.sort(java.util.Comparator.comparing((ServerData d) -> !ServerNotes.of(d.ip).favorite));
	}

	private void favorite(ServerData d) {
		ServerNotes.Note n = ServerNotes.of(d.ip);
		n.favorite = !n.favorite;
		ServerNotes.save();
		list.clear();
		for (int i = 0; i < servers.size(); i++) list.add(servers.get(i));
		favoritesFirst();
	}

	@Override
	protected boolean pinned(ServerData d) {
		return ServerNotes.of(d.ip).favorite;
	}

	@Override
	protected void move(ServerData d, int to) {
		list.remove(d);
		list.add(to, d);
	}

	@Override
	protected void saveOrder() {
		for (int i = 0; i < list.size(); i++) servers.replace(i, list.get(i));
		servers.save();
	}

	private void ping(ServerData d) {
		noted.remove(d);
		d.setState(ServerData.State.PINGING);
		d.motd = Component.empty();
		d.status = Component.empty();
		d.ping = -1;
		PING_POOL.submit(() -> {
			try {
				pinger.pingServer(d, () -> minecraft.execute(() -> {
					// The answer may come after this screen was left.
					if (servers != null) servers.save();
				}), () -> d.setState(
					d.protocol == SharedConstants.getCurrentVersion().protocolVersion() ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE),
					EventLoopGroupHolder.remote(minecraft.options.useNativeTransport()));
			} catch (UnknownHostException e) {
				d.setState(ServerData.State.UNREACHABLE);
				d.motd = Component.literal("Can't resolve the address");
			} catch (Exception e) {
				d.setState(ServerData.State.UNREACHABLE);
				d.motd = Component.literal("Can't connect to the server");
			}
		});
	}

	@Override
	public void tick() {
		pinger.tick();
		for (ServerData d : list) {
			if (d.state() == ServerData.State.SUCCESSFUL && d.ping >= 0 && noted.add(d)) ServerNotes.ping(d.ip, (int) d.ping);
		}
	}

	@Override
	public void removed() {
		super.removed();
		ServerNotes.save();
		pinger.removeAll();
		icons.values().forEach(FaviconTexture::close);
		icons.clear();
		iconBytes.clear();
		// Coming back (e.g. after a failed join) reloads and pings afresh.
		servers = null;
	}

	@Override
	protected @Nullable List<ServerData> entries() {
		return list;
	}

	@Override
	protected String heading() {
		return "Multiplayer";
	}

	@Override
	protected String subheading() {
		if (list.isEmpty()) return "No saved servers";
		long online = list.stream().filter(d -> d.state() == ServerData.State.SUCCESSFUL).count();
		return (list.size() == 1 ? "1 server" : list.size() + " servers") + "  ·  " + online + " online";
	}

	@Override
	protected boolean matches(ServerData d, String q) {
		return d.name.toLowerCase(Locale.ROOT).contains(q) || d.ip.toLowerCase(Locale.ROOT).contains(q);
	}

	private @Nullable FaviconTexture icon(ServerData d) {
		byte[] bytes = d.getIconBytes();
		if (!Arrays.equals(bytes, iconBytes.get(d))) {
			iconBytes.put(d, bytes);
			if (bytes == null) {
				FaviconTexture old = icons.remove(d);
				if (old != null) old.close();
			} else {
				FaviconTexture icon = icons.computeIfAbsent(d, k -> FaviconTexture.forServer(minecraft.getTextureManager(), k.ip));
				try {
					icon.upload(NativeImage.read(bytes));
				} catch (Throwable t) {
					LOGGER.warn("Invalid icon for server {} ({})", d.name, d.ip, t);
					icons.remove(d).close();
				}
			}
		}
		return icons.get(d);
	}

	@Override
	protected void card(GuiGraphicsExtractor g, ServerData d, float x, float y, float w, float h, float a, float hover, boolean sel) {
		float is = 40;
		FaviconTexture icon = icon(d);
		if (icon != null) {
			Glass.image(g, icon.textureLocation(), x + 10, y + 10, is, is, 10, Anim.white(a));
		} else {
			// No favicon: the name's first letter on a quiet tile.
			Glass.fill(g, x + 10, y + 10, is, is, 10, Anim.white(a * 0.09f));
			String letter = d.name.isBlank() ? "?" : d.name.strip().substring(0, 1).toUpperCase(Locale.ROOT);
			float lw = Text.width(Face.DISPLAY_BOLD, 17, letter, 0);
			Text.draw(g, Face.DISPLAY_BOLD, 17, letter, x + 10 + is / 2f - lw / 2f, y + 10 + is / 2f - 10.5f, Anim.white(a * 0.85f), 0);
		}
		Glass.stroke(g, x + 10, y + 10, is, is, 10, Anim.white(a * 0.14f));
		if (hover > 0.01f) {
			Glass.fill(g, x + 10, y + 10, is, is, 10, Anim.alpha(a * 0.55f * hover) << 24);
			// Only the icon under the cursor plays; the rest of the card just selects.
			boolean onIcon = Ui.inside(mx, my, x + 10, y + 10, is, is);
			float pv = anim(List.of("play", d), onIcon);
			Text.icon(g, ICON_PLAY, 16 + 2 * pv, x + 10 + is / 2f + 1, y + 10 + is / 2f, Anim.white(a * hover * (0.75f + 0.25f * pv)));
		}

		float tx = x + 62, right = x + w - 16;
		ServerData.State state = d.state();
		boolean pinging = state == ServerData.State.PINGING || state == ServerData.State.INITIAL;

		// Right side: signal bars and player count.
		float barsX = right - 22;
		signal(g, d, barsX, y + 12, a);
		float statusRight = barsX - 10;
		if (pinging) {
			skeleton(g, statusRight - 44, y + 14, 44, 8, 4, a);
		} else if (state == ServerData.State.SUCCESSFUL && d.players != null) {
			Component pc = Type.small(d.players.online() + " / " + d.players.max());
			Ui.text(g, pc, statusRight - Ui.textWidth(pc), y + 13, Anim.white(a * 0.75f));
		} else if (state == ServerData.State.INCOMPATIBLE) {
			Component vc = Type.SMALL.raw(d.version.getString());
			Ui.text(g, vc, statusRight - Ui.textWidth(vc), y + 13, Anim.white(a * 0.6f));
		}
		if (state == ServerData.State.SUCCESSFUL && d.ping >= 0) {
			Component ms = Type.small(d.ping + " ms");
			Ui.text(g, ms, right - Ui.textWidth(ms), y + 36, Anim.white(a * 0.4f));
			history(g, ServerNotes.of(d.ip).pings, right - Ui.textWidth(ms) - 8, y + 44, a);
		}

		float room = statusRight - 60 - tx;
		float star = anim(List.of("star", d), ServerNotes.of(d.ip).favorite);
		if (star > 0.01f) Text.icon(g, STAR, 9 * star, tx + 5, y + 18.5f, Anim.white(a * star));
		Ui.textClipped(g, Type.BODY.raw(d.name), tx + 14 * star, y + 13, room - 14 * star, Anim.white(a));
		if (pinging) {
			skeleton(g, tx, y + 31, Math.min(220, room), 7, 3.5f, a);
		} else {
			String motd = ChatFormatting.stripFormatting(d.motd.getString());
			String line = motd == null ? "" : motd.lines().map(String::strip).filter(s -> !s.isEmpty()).findFirst().orElse("");
			if (state == ServerData.State.INCOMPATIBLE && line.isEmpty()) line = "Different game version";
			Ui.textClipped(g, Type.small(line), tx, y + 29, x + w - 70 - tx, Anim.white(a * (state == ServerData.State.UNREACHABLE ? 0.5f : 0.68f)));
		}
		Ui.textClipped(g, Type.SMALL.raw(d.ip), tx, y + 41, room, Anim.white(a * 0.32f));
	}

	/** The last pings as tiny bars ending at rx: shows whether a server is steady. */
	private static void history(GuiGraphicsExtractor g, List<Integer> pings, float rx, float base, float a) {
		if (pings.size() < 2) return;
		int max = 50;
		for (int p : pings) max = Math.max(max, p);
		float x = rx - pings.size() * 3;
		for (int i = 0; i < pings.size(); i++) {
			float h = Math.max(1, 9f * pings.get(i) / max);
			Glass.fill(g, x + i * 3, base - h, 2, h, 0.5f, Anim.white(a * (0.15f + 0.35f * i / pings.size())));
		}
	}

	/** Five bars: a travelling wave while pinging, filled by latency after, an x when unreachable. */
	private void signal(GuiGraphicsExtractor g, ServerData d, float x, float y, float a) {
		ServerData.State state = d.state();
		if (state == ServerData.State.UNREACHABLE) {
			Text.icon(g, ICON_WIFI_OFF, 13, x + 11, y + 6, Anim.white(a * 0.45f));
			return;
		}
		int lit = 0;
		if (state == ServerData.State.SUCCESSFUL) {
			long p = d.ping;
			lit = p < 0 ? 0 : p < 150 ? 5 : p < 300 ? 4 : p < 600 ? 3 : p < 1000 ? 2 : 1;
		}
		float time = Sky.seconds();
		for (int i = 0; i < 5; i++) {
			float bh = 3 + i * 2;
			float bx = x + i * 4.5f, by = y + 11 - bh;
			float alpha;
			if (state == ServerData.State.PINGING || state == ServerData.State.INITIAL) {
				alpha = 0.15f + 0.55f * Math.max(0f, (float) Math.sin(time * 6f - i * 0.8f));
			} else if (state == ServerData.State.INCOMPATIBLE) {
				alpha = 0.18f;
			} else {
				// Lit bars rise in one after another.
				float on = animTo(new BarKey(d, i), i < lit ? 1f : 0f, 10f - i);
				alpha = 0.16f + 0.74f * on;
			}
			Glass.fill(g, bx, by, 3, bh, 1, Anim.white(a * alpha));
		}
	}

	private record BarKey(ServerData d, int i) {
	}

	@Override
	protected List<Action> actions() {
		ServerData s = selected;
		boolean confirm = confirming();
		return List.of(
			new Action(ICON_PLAY, "Join", s != null, true, () -> activate(s)),
			new Action(ICON_LOGIN, "Direct", true, false, () -> openDialog(Dialog.Kind.DIRECT, null)),
			new Action(ICON_KEY, "Code", true, false, () -> openDialog(Dialog.Kind.CODE, null)),
			new Action(ICON_PLUS, "Add", true, false, () -> openDialog(Dialog.Kind.ADD, null)),
			new Action(STAR, s != null && ServerNotes.of(s.ip).favorite ? "Unfavorite" : "Favorite", s != null, false, () -> favorite(s)),
			new Action(ICON_PENCIL, "Edit", s != null, false, () -> openDialog(Dialog.Kind.EDIT, s)),
			new Action(confirm ? ICON_CHECK : ICON_TRASH, confirm ? "Remove?" : "Delete", s != null, false, () -> delete(s)),
			new Action(ICON_REFRESH, "Refresh", true, false, this::reload)
		);
	}

	@Override
	protected void activate(ServerData d) {
		if (d == null) return;
		join(d);
	}

	private void join(ServerData d) {
		goThen(() -> ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(d.ip), d, false, null));
	}

	private void delete(ServerData d) {
		if (d == null) return;
		if (!confirming()) {
			confirmAt = System.currentTimeMillis();
			return;
		}
		confirmAt = 0;
		servers.remove(d);
		servers.save();
		list.remove(d);
		FaviconTexture icon = icons.remove(d);
		if (icon != null) icon.close();
		selected = null;
	}

	@Override
	protected void empty(GuiGraphicsExtractor g, float cx, float cy, float t) {
		emptyState(g, cx, cy, ICON_GLOBE, "No servers yet", "Add one, or connect straight to an address.", t);
		float bw = 136;
		button(g, "empty:add", cx - bw - 5, cy + 64, bw, 32, ICON_PLUS, "Add server", true, t, () -> openDialog(Dialog.Kind.ADD, null));
		button(g, "empty:direct", cx + 5, cy + 64, bw, 32, ICON_LOGIN, "Direct connect", false, t, () -> openDialog(Dialog.Kind.DIRECT, null));
	}

	// ---- dialog ----

	private static final class Dialog {
		enum Kind { ADD, EDIT, DIRECT, CODE }

		final Kind kind;
		final @Nullable ServerData editing;
		final @Nullable TextInput name;
		final TextInput address;
		boolean closing, busy;
		String problem = "";

		Dialog(Kind kind, @Nullable ServerData editing, String lastAddress) {
			this.kind = kind;
			this.editing = editing;
			this.name = kind == Kind.DIRECT || kind == Kind.CODE ? null : new TextInput("Minecraft Server", '', 64);
			this.address = kind == Kind.CODE ? new TextInput("Paste the code here", ICON_KEY, 128) : new TextInput("play.example.net", ICON_GLOBE, 128);
			if (editing != null) {
				name.setValue(editing.name);
				address.setValue(editing.ip);
			} else if (kind == Kind.DIRECT) {
				address.setValue(lastAddress);
			}
			(name != null ? name : address).setFocused(true);
		}

		String title() {
			return switch (kind) {
				case ADD -> "Add server";
				case EDIT -> "Edit server";
				case DIRECT -> "Direct connect";
				case CODE -> "Join a friend's world";
			};
		}

		boolean valid() {
			return !busy && (kind == Kind.CODE ? TunnelGuest.valid(address.value()) : ServerAddress.isValidAddress(address.value().strip()));
		}

		void cycleFocus() {
			if (name == null) return;
			boolean onName = name.focused();
			name.setFocused(!onName);
			address.setFocused(onName);
		}
	}

	private void openDialog(Dialog.Kind kind, @Nullable ServerData editing) {
		dialog = new Dialog(kind, editing, minecraft.options.lastMpIp);
		dialogAnim.snap(0f).to(1f);
	}

	private void closeDialog() {
		if (dialog == null) return;
		dialog.closing = true;
		dialogAnim.to(0f);
	}

	private void submit() {
		Dialog d = dialog;
		if (d == null || d.closing || !d.valid()) return;
		String ip = d.address.value().strip();
		String name = d.name == null ? "" : d.name.value().strip();
		if (name.isEmpty()) name = Component.translatable("selectServer.defaultName").getString();
		switch (d.kind) {
			case DIRECT -> {
				minecraft.options.lastMpIp = ip;
				minecraft.options.save();
				closeDialog();
				join(new ServerData(Component.translatable("selectServer.defaultName").getString(), ip, ServerData.Type.OTHER));
				return;
			}
			case CODE -> {
				d.busy = true;
				d.problem = "";
				TunnelGuest.join(minecraft, this, ip, why -> {
					d.busy = false;
					d.problem = why;
				});
				return;
			}
			case ADD -> {
				ServerData data = new ServerData(name, ip, ServerData.Type.OTHER);
				servers.add(data, false);
				servers.save();
				list.add(data);
				favoritesFirst();
				selected = data;
				ping(data);
			}
			case EDIT -> {
				ServerData data = d.editing;
				boolean moved = !data.ip.equals(ip);
				data.name = name;
				data.ip = ip;
				servers.save();
				if (moved) {
					favoritesFirst();
					iconBytes.remove(data);
					FaviconTexture icon = icons.remove(data);
					if (icon != null) icon.close();
					ping(data);
				}
			}
		}
		closeDialog();
	}

	@Override
	protected boolean contentInteractive() {
		return dialog == null;
	}

	@Override
	protected void extractOverlay(GuiGraphicsExtractor g) {
		Dialog d = dialog;
		if (d == null) return;
		float t = dialogAnim.get();
		if (d.closing && t < 0.02f) {
			dialog = null;
			return;
		}
		float w = Ui.width(), h = Ui.height();
		Glass.fill(g, 0, 0, w, h, 0, Anim.alpha(t * 0.55f) << 24);
		// Everything behind is inert while the dialog is up.
		hit(0, 0, w, h, () -> {
		});

		float cw = 360, ch = d.name == null ? 168 : 222;
		float s = 0.94f + 0.06f * t;
		float cx = w / 2f, cy = h / 2f;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy + (1f - t) * 8f);
		g.pose().scale(s, s);
		g.pose().translate(-cx, -cy);
		float x = cx - cw / 2f, y = cy - ch / 2f;
		Glass.glow(g, x, y + 8, cw, ch, 18, 40, Anim.alpha(t * 0.6f) << 24);
		Glass.fill(g, x, y, cw, ch, 18, Anim.alpha(t * 0.92f) << 24 | 0x0D0D10);
		Glass.stroke(g, x, y, cw, ch, 18, Anim.white(t * 0.22f));

		Ui.text(g, Type.title(Component.literal(d.title())), x + 22, y + 22, Anim.white(t));
		float fy = y + 56;
		if (d.name != null) {
			Ui.text(g, Type.small("Name"), x + 22, fy, Anim.white(t * 0.55f));
			d.name.draw(g, x + 20, fy + 14, cw - 40, 32, t, hover(x + 20, fy + 14, cw - 40, 32));
			TextInput n = d.name;
			hit(x + 20, fy + 14, cw - 40, 32, () -> {
				n.setFocused(true);
				d.address.setFocused(false);
			});
			fy += 54;
		}
		Ui.text(g, Type.small(d.kind == Dialog.Kind.CODE ? "The code from your friend" : "Address"), x + 22, fy, Anim.white(t * 0.55f));
		d.address.draw(g, x + 20, fy + 14, cw - 40, 32, t, hover(x + 20, fy + 14, cw - 40, 32));
		hit(x + 20, fy + 14, cw - 40, 32, () -> {
			if (d.name != null) d.name.setFocused(false);
			d.address.setFocused(true);
		});

		if (d.busy || !d.problem.isEmpty()) Ui.text(g, Type.small(d.busy ? "Looking for the world" : d.problem), x + 22, y + ch - 39, d.busy ? Anim.white(t * 0.55f) : Anim.alpha(t) << 24 | 0xFFB4AC);
		float by = y + ch - 50, bw = 100;
		button(g, "dialog:cancel", x + cw - 20 - bw * 2 - 8, by, bw, 32, (char) 0, "Cancel", false, t, this::closeDialog);
		String ok = d.kind == Dialog.Kind.DIRECT || d.kind == Dialog.Kind.CODE ? "Join" : "Save";
		float okA = d.valid() ? t : t * 0.4f;
		button(g, "dialog:ok", x + cw - 20 - bw, by, bw, 32, (char) 0, ok, true, okA, this::submit);
		g.pose().popMatrix();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		Dialog d = dialog;
		if (d != null) {
			int key = event.key();
			if (key == InputConstants.KEY_ESCAPE) {
				closeDialog();
			} else if (key == InputConstants.KEY_TAB) {
				d.cycleFocus();
			} else if (key == InputConstants.KEY_RETURN) {
				submit();
			} else if (d.name != null && d.name.focused()) {
				d.name.keyPressed(event);
			} else {
				d.address.keyPressed(event);
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		Dialog d = dialog;
		if (d != null) {
			return d.name != null && d.name.focused() ? d.name.charTyped(event) : d.address.charTyped(event);
		}
		return super.charTyped(event);
	}
}
