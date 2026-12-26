package dev.nyxclient.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.hud.*;
import dev.nyxclient.module.impl.*;
import dev.nyxclient.ui.Palette;
import java.util.List;

public final class Modules {
	public static final Interface INTERFACE = new Interface();
	public static final Flag MENUS = new Flag("menus", Category.INTERFACE, "Nyx Menus", "Which screens Nyx replaces; off is Minecraft's own everywhere", true);
	public static final Setting.Toggle MENU_TITLE = MENUS.toggle("title", "Title screen", true);
	public static final Setting.Toggle MENU_LOCK = MENUS.toggle("lock", "Lock screen when the game starts", true);
	public static final Setting.Toggle MENU_WORLDS = MENUS.toggle("worlds", "World list", true);
	public static final Setting.Toggle MENU_SERVERS = MENUS.toggle("servers", "Server list", true);
	public static final Setting.Toggle MENU_PACKS = MENUS.toggle("packs", "Resource packs", true);
	public static final Setting.Toggle MENU_PAUSE = MENUS.toggle("pause", "Pause menu", true);
	public static final Setting.Toggle MENU_DEATH = MENUS.toggle("death", "Death screen", true);
	public static final Setting.Toggle MENU_LOADING = MENUS.toggle("loading", "Loading screens", true);
	public static final Setting.Toggle MENU_TOASTS = MENUS.toggle("toasts", "Pop-ups in the corner", true);
	public static final Setting.Toggle MENU_OTHER = MENUS.toggle("other", "Options and every other screen", true);
	public static final Flag INVENTORY = new Flag("inventory_look", Category.INTERFACE, "Nyx Inventory", "Inventories, chests and crafting; off is Minecraft's own", true);
	public static final Setting.Choice INV_PANEL = INVENTORY.choice("panel", "Panel", "Dark", "Glass", "Black", "Outline");
	public static final Setting.Choice INV_SLOTS = INVENTORY.choice("slots", "Slots", "Rounded", "Square", "Lines", "None");
	public static final Setting.Slider INV_ROUND = INVENTORY.slider("round", "Panel corners", 10, 0, 20, 1, "");
	public static final Setting.Choice INV_SCROLL = INVENTORY.choice("scroll", "Creative scrolling", "Glide", "Fade", "Instant");
	public static final Setting.Slider INV_SPEED = INVENTORY.slider("speed", "Scrolling speed", 1f, 0.3f, 3f, 0.1f, "x");
	public static final Flag ANIMATIONS = new Flag("animations", Category.INTERFACE, "Animations", "What moves; off makes every menu and the HUD instant", true);
	public static final Setting.Slider ANIM_SPEED = ANIMATIONS.slider("speed", "Speed", 1f, 0.5f, 2f, 0.1f, "x");
	public static final Setting.Toggle ANIM_OPEN = ANIMATIONS.toggle("open", "Nyx menus opening and closing", true);
	public static final Setting.Toggle ANIM_SETTLE = ANIMATIONS.toggle("settle", "Minecraft's screens opening", true);
	public static final Setting.Toggle ANIM_HOVER = ANIMATIONS.toggle("hover", "Buttons and switches", true);
	public static final Setting.Toggle ANIM_SCROLL = ANIMATIONS.toggle("scroll", "Smooth scrolling", true);
	public static final Setting.Toggle ANIM_HUD = ANIMATIONS.toggle("hud", "Health bars and HUD", true);
	public static final Setting.Toggle ANIM_ZOOM = ANIMATIONS.toggle("zoom", "Zooming in and out", true);
	public static final Flag FONT = new Flag("nyx_font", Category.INTERFACE, "Nyx Font", "Where Nyx's letters replace Minecraft's; chat has its own switch", true);
	public static final Setting.Toggle FONT_MENUS = FONT.toggle("menus", "Menus and inventories", true);
	public static final Setting.Toggle FONT_HUD = FONT.toggle("hud", "Titles, item names and the rest of the HUD", true);
	public static final Setting.Toggle FONT_WORLD = FONT.toggle("world", "Name tags, signs and holograms", true);
	public static final Flag HOTBAR = new Flag("hotbar_look", Category.HUD, "Nyx Hotbar", "How the hotbar looks and moves; off is Minecraft's own", true);
	public static final Setting.Toggle HOTBAR_BAR = HOTBAR.toggle("bar", "Nyx hotbar and XP bar", true);
	public static final Setting.Toggle HOTBAR_HEALTH = HOTBAR.toggle("health", "Health and hunger as bars", true);
	public static final Setting.Choice HOTBAR_STYLE = HOTBAR.choice("style", "Design", "Glass", "Black", "Outline", "Slots", "None");
	public static final Setting.Choice HOTBAR_SELECT = HOTBAR.choice("select", "Selected slot", "Frame", "Filled", "Line", "Glow");
	public static final Setting.Choice HOTBAR_MOTION = HOTBAR.choice("motion", "Changing slots", "Glide", "Stretch", "Fade", "Instant");
	public static final Setting.Slider HOTBAR_SPEED = HOTBAR.slider("speed", "Speed", 1f, 0.3f, 3f, 0.1f, "x");
	public static final Setting.Slider HOTBAR_ROUND = HOTBAR.slider("round", "Corners", 7, 0, 11, 1, "");
	public static final NoHurtCam NO_HURT_CAM = new NoHurtCam();
	public static final ClearWeather CLEAR_WEATHER = new ClearWeather();
	public static final ToggleSprint TOGGLE_SPRINT = new ToggleSprint();

	public static final Zoom ZOOM = new Zoom();
	public static final Freelook FREELOOK = new Freelook();
	public static final Crosshair CROSSHAIR = new Crosshair();
	public static final TimeChanger TIME = new TimeChanger();
	public static final Flag FULLBRIGHT = new Flag("fullbright", Category.WORLD, "Fullbright", "Lights up caves and nights", false);
	public static final Setting.Slider FULLBRIGHT_LEVEL = FULLBRIGHT.slider("level", "Strength", 100, 10, 100, 5, "%");
	public static final Flag OVERLAYS = new Flag("overlays", Category.VISUALS, "Clear View", "Hides things that cover your screen", false);
	public static final Setting.Toggle NO_PUMPKIN = OVERLAYS.toggle("pumpkin", "Hide pumpkin and frost", true);
	public static final Setting.Toggle NO_PORTAL = OVERLAYS.toggle("portal", "Hide portal and nausea swirl", true);
	public static final Setting.Toggle NO_VIGNETTE = OVERLAYS.toggle("vignette", "Hide vignette", true);
	public static final Flag HAND = new Flag("hand", Category.VISUALS, "Hand View", "Where the items you hold sit, how big they are and how they are turned", false);
	public static final Setting.Slider HAND_X = HAND.slider("x", "Sideways", 0f, -1f, 1f, 0.01f, "");
	public static final Setting.Slider HAND_Y = HAND.slider("y", "Height", 0f, -1f, 1f, 0.01f, "");
	public static final Setting.Slider HAND_Z = HAND.slider("z", "Distance", 0f, -1f, 1f, 0.01f, "");
	public static final Setting.Slider HAND_SIZE = HAND.slider("size", "Size", 1f, 0.3f, 2.5f, 0.05f, "x");
	public static final Setting.Slider HAND_ROLL = HAND.slider("roll", "Roll", 0f, -90f, 90f, 1f, "°");
	public static final Setting.Slider HAND_PITCH = HAND.slider("pitch", "Pitch", 0f, -90f, 90f, 1f, "°");
	public static final Setting.Slider HAND_YAW = HAND.slider("yaw", "Yaw", 0f, -90f, 90f, 1f, "°");
	public static final Setting.Toggle HAND_MAIN = HAND.toggle("main", "Main hand", true);
	public static final Setting.Toggle HAND_OFF = HAND.toggle("off", "Off hand", true);
	public static final Setting.Toggle HAND_MIRROR = HAND.toggle("mirror", "Mirror the off hand", true);
	public static final Setting.Toggle OLD_SWING = HAND.toggle("old_swing", "Swing while using items (1.7 style)", false);
	public static final Flag LOW_TOTEM = new Flag("low_totem", Category.VISUALS, "Low Totem", "Totems in your hands sit lower and out of your view", false);
	public static final Setting.Slider TOTEM_LOWER = LOW_TOTEM.slider("lower", "Lower by", 45, 0, 100, 5, "%");
	public static final Setting.Slider TOTEM_SIZE = LOW_TOTEM.slider("size", "Size", 100, 30, 150, 5, "%");
	public static final Flag LOW_SHIELD = new Flag("low_shield", Category.VISUALS, "Low Shield", "Your shield sits lower, also while you block", false);
	public static final Setting.Slider SHIELD_LOWER = LOW_SHIELD.slider("lower", "Lower by", 45, 0, 100, 5, "%");
	public static final Setting.Slider SHIELD_BLOCKING = LOW_SHIELD.slider("blocking", "Lower by while blocking", 45, 0, 100, 5, "%");
	public static final Setting.Slider SHIELD_SIZE = LOW_SHIELD.slider("size", "Size", 100, 30, 150, 5, "%");
	public static final Flag LOW_POP = new Flag("low_totem_pop", Category.VISUALS, "Low Totem Pop", "The totem that flies at you when it saves you, lower and smaller", false);
	public static final Setting.Slider POP_LOWER = LOW_POP.slider("lower", "Lower by", 60, 0, 100, 5, "%");
	public static final Setting.Slider POP_SIZE = LOW_POP.slider("size", "Size, 0 hides it", 50, 0, 150, 5, "%");
	public static final Flag SWING = new Flag("swing_speed", Category.VISUALS, "Swing Speed", "How fast your arm swings on your screen; your hits stay the same", false);
	public static final Setting.Slider SWING_SPEED = SWING.slider("speed", "Speed", 0.7f, 0.2f, 3f, 0.1f, "x");
	public static final Flag LOW_FIRE = new Flag("low_fire", Category.VISUALS, "Low Fire", "A smaller fire on your screen and on burning blocks", false);
	public static final Setting.Slider FIRE_LOWER = LOW_FIRE.slider("lower", "Lower by", 60, 0, 100, 5, "%");
	public static final Setting.Slider FIRE_ALPHA = LOW_FIRE.slider("alpha", "Strength", 100, 0, 100, 5, "%");
	public static final Setting.Choice FIRE_BLOCKS = LOW_FIRE.choice("blocks", "Burning blocks", "Low", "Half", "Flat", "Normal");
	public static final Flag GLINT = new Flag("custom_glint", Category.VISUALS, "Custom Glint", "Another shine for enchanted items and armor", false);
	public static final Setting.Choice GLINT_STYLE = GLINT.choice("style", "Style", "Silk", "Classic", "Lines", "Stars", "Smoke");
	public static final Setting.Choice GLINT_COLOR = GLINT.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider GLINT_STRENGTH = GLINT.slider("strength", "Strength", 70, 0, 150, 5, "%");
	public static final Setting.Slider GLINT_SPEED = GLINT.slider("speed", "Speed", 1, 0, 4, 0.1f, "x");
	public static final Setting.Slider GLINT_SIZE = GLINT.slider("size", "Size", 1, 0.3f, 4, 0.1f, "x");
	public static final Flag CLEAR_ARMOR = new Flag("armor_transparency", Category.VISUALS, "Armor Transparency", "See players through their armor. Clear armor has no enchantment shine", false);
	public static final Setting.Slider CLEAR_ARMOR_OWN = CLEAR_ARMOR.slider("own", "Your armor", 50, 0, 100, 5, "%");
	public static final Setting.Slider CLEAR_ARMOR_OTHERS = CLEAR_ARMOR.slider("others", "Armor of others", 100, 0, 100, 5, "%");
	public static final Flag TOTEM_POP = new Flag("totem_pop", Category.VISUALS, "Totem Pop", "Particles, ring and sound when a totem saves someone", false);
	public static final Setting.Slider POP_PARTICLES = TOTEM_POP.slider("particles", "Particles", 60, 0, 200, 10, "%");
	public static final Setting.Slider POP_PARTICLE_SIZE = TOTEM_POP.slider("particle_size", "Particle size", 1, 0.3f, 2, 0.1f, "x");
	public static final Setting.Choice POP_COLOR = TOTEM_POP.choice("color", "Particle color", java.util.stream.Stream.concat(java.util.stream.Stream.of("Minecraft's"), java.util.Arrays.stream(Palette.NAMES)).toArray(String[]::new));
	public static final Setting.Toggle POP_RING = TOTEM_POP.toggle("ring", "Ring on the ground", true);
	public static final Setting.Slider POP_VOLUME = TOTEM_POP.slider("volume", "Sound", 100, 0, 100, 5, "%");
	public static final Flag NO_GHOSTS = new Flag("no_ghost_blocks", Category.PLAYER, "No Ghost Blocks", "A block you broke goes away when the server says so, so none come back", false);
	public static final Flag AURA = new Flag("hand_aura", Category.VISUALS, "Hand Aura", "A glow around the item in your hand, following its shape", false);
	public static final Setting.Choice AURA_MODE = AURA.choice("mode", "Mode", "Glow", "Breathe", "Pulse");
	public static final Setting.Choice AURA_COLOR = AURA.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider AURA_GLOW = AURA.slider("glow", "Glow", 60, 0, 100, 5, "%");
	public static final Setting.Slider AURA_RADIUS = AURA.slider("radius", "Glow size", 26, 4, 90, 2, "");
	public static final Setting.Slider AURA_RIM = AURA.slider("outline", "Outline", 85, 0, 100, 5, "%");
	public static final Setting.Slider AURA_WIDTH = AURA.slider("width", "Outline width", 2.5f, 0.5f, 8, 0.5f, "");
	public static final Setting.Slider AURA_SHEEN = AURA.slider("sheen", "Passing shine", 35, 0, 100, 5, "%");
	public static final Setting.Slider AURA_SPEED = AURA.slider("speed", "Speed", 1, 0.1f, 4, 0.1f, "x");
	public static final Setting.Toggle AURA_EMPTY = AURA.toggle("empty", "Also on an empty hand", true);
	public static final Setting.Toggle AURA_ENCHANTED = AURA.toggle("enchanted", "Only on enchanted items", false);

	public static final Flag OUTLINE = new Flag("block_outline", Category.WORLD, "Block Outline", "The frame around the block you look at", false);
	public static final Setting.Choice OUTLINE_COLOR = OUTLINE.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider OUTLINE_ALPHA = OUTLINE.slider("alpha", "Line strength", 90, 10, 100, 5, "%");
	public static final Setting.Slider OUTLINE_WIDTH = OUTLINE.slider("width", "Thickness", 2.5f, 1, 8, 0.5f, "");
	public static final Setting.Slider OUTLINE_FILL = OUTLINE.slider("fill", "Fill", 8, 0, 60, 2, "%");
	public static final Setting.Toggle OUTLINE_GLOW = OUTLINE.toggle("glow", "Soft glow", true);
	public static final Setting.Toggle OUTLINE_GLIDE = OUTLINE.toggle("glide", "Glide between blocks", true);
	public static final Flag BREAK_FX = new Flag("break_animation", Category.WORLD, "Block Break Animation", "Shows smoothly how far you have mined", false);
	public static final Setting.Choice BREAK_STYLE = BREAK_FX.choice("style", "Style", "Fill up", "Grow", "Close in");
	public static final Setting.Choice BREAK_COLOR = BREAK_FX.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider BREAK_FILL = BREAK_FX.slider("fill", "Fill", 35, 5, 90, 5, "%");
	public static final Setting.Toggle BREAK_LINE = BREAK_FX.toggle("line", "Lines at the edges", true);
	public static final Setting.Toggle BREAK_HIDE = BREAK_FX.toggle("cracks", "Hide Minecraft's cracks", true);
	public static final Setting.Toggle BREAK_OTHERS = BREAK_FX.toggle("others", "Blocks others mine too", true);
	public static final Setting.Toggle BREAK_SHRINK = BREAK_FX.toggle("shrink", "Broken blocks shrink away", true);
	public static final Setting.Slider BREAK_TIME = BREAK_FX.slider("time", "Shrinking takes", 0.2f, 0.05f, 0.6f, 0.05f, " s");
	public static final Flag PLACE_FX = new Flag("place_animation", Category.WORLD, "Block Place Animation", "Blocks you place move into their spot", false);
	public static final Setting.Choice PLACE_STYLE = PLACE_FX.choice("style", "Style", "Grow", "Pop", "Drop", "Rise");
	public static final Setting.Slider PLACE_TIME = PLACE_FX.slider("time", "Duration", 0.18f, 0.06f, 0.5f, 0.02f, " s");
	public static final Flag LIGHT_LEVELS = new Flag("light_levels", Category.WORLD, "Light Levels", "Marks the ground where monsters can appear", false);
	public static final Setting.Choice LIGHT_STYLE = LIGHT_LEVELS.choice("style", "Style", "Numbers", "Crosses", "Squares");
	public static final Setting.Choice LIGHT_COLOR = LIGHT_LEVELS.choice("color", "Color", Palette.NAMES);
	public static final Setting.Toggle LIGHT_NIGHT = LIGHT_LEVELS.toggle("night", "Also where it is only dark at night", true);
	public static final Setting.Toggle LIGHT_ALL = LIGHT_LEVELS.toggle("all", "Numbers on safe ground too", false);
	public static final Setting.Slider LIGHT_RANGE = LIGHT_LEVELS.slider("range", "Range", 16, 6, 32, 1, " blocks");
	public static final Setting.Slider LIGHT_ALPHA = LIGHT_LEVELS.slider("alpha", "Strength", 85, 20, 100, 5, "%");
	public static final Flag FOG = new Flag("fog", Category.WORLD, "Fog", "How thick the fog is and how far away it starts", false);
	public static final Setting.Slider FOG_AIR = FOG.slider("air", "Overworld and End: distance", 1, 0.1f, 5, 0.1f, "x");
	public static final Setting.Slider FOG_AIR_ALPHA = FOG.slider("air_alpha", "Overworld and End: strength", 100, 0, 100, 5, "%");
	public static final Setting.Slider FOG_NETHER = FOG.slider("nether", "Nether: distance", 2, 0.1f, 5, 0.1f, "x");
	public static final Setting.Slider FOG_NETHER_ALPHA = FOG.slider("nether_alpha", "Nether: strength", 100, 0, 100, 5, "%");
	public static final Setting.Slider FOG_WATER = FOG.slider("water", "Water: distance", 2, 0.1f, 5, 0.1f, "x");
	public static final Setting.Slider FOG_WATER_ALPHA = FOG.slider("water_alpha", "Water: strength", 100, 0, 100, 5, "%");
	public static final Setting.Slider FOG_LAVA = FOG.slider("lava", "Lava and powder snow: distance", 2, 1, 20, 0.5f, "x");
	public static final Setting.Slider FOG_LAVA_ALPHA = FOG.slider("lava_alpha", "Lava and powder snow: strength", 100, 0, 100, 5, "%");
	public static final Setting.Choice FOG_COLOR = FOG.choice("color", "Color", java.util.stream.Stream.concat(java.util.stream.Stream.of("Minecraft's"), java.util.Arrays.stream(Palette.NAMES)).toArray(String[]::new));
	public static final Flag HITBOXES = new Flag("hitboxes", Category.WORLD, "Hitboxes", "Clean boxes around entities", false);
	public static final Setting.Choice HITBOX_COLOR = HITBOXES.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider HITBOX_WIDTH = HITBOXES.slider("width", "Thickness", 1.5f, 1, 6, 0.5f, "");
	public static final Setting.Toggle HITBOX_PLAYERS = HITBOXES.toggle("players", "Players only", false);
	public static final Setting.Toggle HITBOX_LOOK = HITBOXES.toggle("look", "Show where they look", false);
	public static final Flag CHUNKS = new Flag("chunk_borders", Category.WORLD, "Chunk Borders", "The edges of the chunk you are in", false);
	public static final Flag ITEM_PHYSICS = new Flag("item_physics", Category.WORLD, "Item Physics", "Dropped items lie on the ground", false);
	public static final Flag PARTICLES = new Flag("particles", Category.WORLD, "Particles", "More, fewer, and each kind on or off", false);
	public static final Setting.Slider PARTICLE_AMOUNT = PARTICLES.slider("amount", "Amount", 1f, 0f, 5f, 0.25f, "x");
	public static final Setting.Particles PARTICLES_OFF = PARTICLES.particles("off", "Kinds", "Search a particle");
	public static final Flag CLUTTER = new Flag("clutter_remover", Category.WORLD, "Clutter Remover", "Small plants and snow that get in the way aren't drawn; they are still there", false);
	public static final Setting.Toggle CLUTTER_GRASS = CLUTTER.toggle("grass", "Grass, ferns and bushes", true);
	public static final Setting.Toggle CLUTTER_FLOWERS = CLUTTER.toggle("flowers", "Flowers and mushrooms", true);
	public static final Setting.Toggle CLUTTER_VINES = CLUTTER.toggle("vines", "Vines and hanging roots", false);
	public static final Setting.Toggle CLUTTER_WATER = CLUTTER.toggle("water", "Seagrass and kelp", false);
	public static final Setting.Toggle CLUTTER_NETHER = CLUTTER.toggle("nether", "Nether roots and vines", false);
	public static final Setting.Toggle CLUTTER_SNOW = CLUTTER.toggle("snow", "Snow on the ground", false);
	public static final Flag ANTI_LEAK = new Flag("anti_leak", Category.WORLD, "AntiLeak", "Plain stone, bedrock and ores, so a screenshot can't give your base away", false);
	public static final Setting.Toggle ANTI_LEAK_ORES = ANTI_LEAK.toggle("ores", "Hide ores too", true);
	public static final Flag STREAM_GUARD = new Flag("stream_guard", Category.PLAYER, "Stream Guard", "Streams and recordings see plain Minecraft, only you see Nyx. Draws every frame twice, so it costs FPS. X-Ray, Custom Glint and others that change the world itself pause meanwhile", false);
	public static final Flag NAME_HIDE = new Flag("name_hide", Category.PLAYER, "Name Hide", "For streaming: your name is shown as something else, everywhere on your screen", false);
	public static final Setting.Text NAME_HIDE_AS = NAME_HIDE.text("as", "Show instead", "", "Player", 24);
	public static final Flag SPOOF = new Flag("coordinate_spoofer", Category.PLAYER, "Coordinate Spoofer", "For streaming: every X and Z on screen is moved far away, also F3 and chat", false);
	public static final Flag DEBRIS = new Flag("debris", Category.WORLD, "Netherite Color", "Ancient debris in a color you can't miss", false);
	public static final Setting.Choice DEBRIS_COLOR = DEBRIS.choice("color", "Color", "Pink", "White", "Grey", "Red", "Orange", "Yellow", "Green", "Blue", "Purple");
	public static final Setting.Toggle DEBRIS_GLOW = DEBRIS.toggle("glow", "Glows in the dark", true);
	public static final Flag SATURATION = new Flag("saturation", Category.VISUALS, "Saturation", "Stronger or softer colors", false);
	public static final Setting.Slider SATURATION_AMOUNT = SATURATION.slider("amount", "Amount", 150, 0, 300, 10, "%");
	public static final Flag SKY = new Flag("sky", Category.WORLD, "Custom Sky", "A whole new dark sky; Minecraft's own clouds and sun go away", false);
	public static final Setting.Choice SKY_STYLE = SKY.choice("style", "Sky", "Star river", "Black hole", "Eclipse", "Ringed world", "Moonlit clouds", "Silver aurora", "Smoke", "Liquid", "Contours", "Void", "Own image");
	public static final Setting.Slider SKY_BRIGHTNESS = SKY.slider("brightness", "Brightness", 100, 30, 150, 5, "%");
	public static final Setting.Slider SKY_STARS = SKY.slider("stars", "Stars", 60, 0, 100, 5, "%");
	public static final Setting.Toggle SKY_MOON = SKY.toggle("show_moon", "Moon", true);
	public static final Setting.Toggle SKY_METEORS = SKY.toggle("meteors", "Shooting stars", true);
	public static final Setting.Slider SKY_SPEED = SKY.slider("speed", "Turning speed", 20, 0, 100, 5, "%");
	public static final Setting.Toggle SKY_END = SKY.toggle("end", "Also in the End", true);
	public static final Flag BLOOM = new Flag("bloom", Category.VISUALS, "Bloom", "Bright things glow softly over their edges", false);
	public static final Setting.Slider BLOOM_STRENGTH = BLOOM.slider("strength", "Strength", 50, 5, 150, 5, "%");
	public static final Setting.Slider BLOOM_FROM = BLOOM.slider("from", "Glows from a brightness of", 70, 30, 95, 5, "%");
	public static final Setting.Slider BLOOM_SIZE = BLOOM.slider("size", "Reach", 1, 0.5f, 2.5f, 0.1f, "x");
	public static final Flag PUDDLES = new Flag("rain_puddles", Category.WORLD, "Rain Puddles", "Puddles with rings from the drops while it rains", false);
	public static final Setting.Slider PUDDLE_AMOUNT = PUDDLES.slider("amount", "How much is wet", 65, 10, 100, 5, "%");
	public static final Setting.Slider PUDDLE_RIPPLES = PUDDLES.slider("ripples", "Rings", 70, 0, 100, 5, "%");
	public static final Setting.Slider PUDDLE_SHINE = PUDDLES.slider("shine", "Strength", 90, 20, 100, 5, "%");
	public static final Flag MOTES = new Flag("ambient_particles", Category.WORLD, "Ambient Particles", "Small lights drifting in the air around you", false);
	public static final Setting.Choice MOTE_KIND = MOTES.choice("kind", "Kind", "Dust", "Fireflies", "Snow", "Embers");
	public static final Setting.Choice MOTE_COLOR = MOTES.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider MOTE_COUNT = MOTES.slider("count", "Amount", 180, 20, 800, 20, "");
	public static final Setting.Slider MOTE_SIZE = MOTES.slider("size", "Size", 1, 0.3f, 3, 0.1f, "x");
	public static final Setting.Slider MOTE_SPEED = MOTES.slider("speed", "Speed", 1, 0.1f, 4, 0.1f, "x");
	public static final Setting.Slider MOTE_ALPHA = MOTES.slider("alpha", "Brightness", 80, 10, 100, 5, "%");
	public static final Flag JUMPS = new Flag("jump_circles", Category.VISUALS, "Jump Circles", "A ring or a rising aura where somebody jumps", false);
	public static final Setting.Choice JUMP_STYLE = JUMPS.choice("style", "Style", "Ring", "Two rings", "Ripple", "Aura");
	public static final Setting.Choice JUMP_COLOR = JUMPS.choice("color", "Color", Palette.NAMES);
	public static final Setting.Choice JUMP_ON = JUMPS.choice("on", "When", "Jumping", "Landing", "Both");
	public static final Setting.Slider JUMP_SIZE = JUMPS.slider("size", "Size", 1.4f, 0.5f, 4, 0.1f, " blocks");
	public static final Setting.Slider JUMP_TIME = JUMPS.slider("time", "Duration", 0.9f, 0.3f, 3, 0.1f, " s");
	public static final Setting.Slider JUMP_ALPHA = JUMPS.slider("alpha", "Strength", 90, 10, 100, 5, "%");
	public static final Setting.Toggle JUMP_OTHERS = JUMPS.toggle("others", "Other players too", true);
	public static final Flag LOW_HEALTH = new Flag("low_health", Category.VISUALS, "Low Health Edge", "The edge of the screen closes in when you are about to die", false);
	public static final Setting.Choice LOW_HEALTH_COLOR = LOW_HEALTH.choice("color", "Color", "Red", "Black", "White", "Orange", "Purple");
	public static final Setting.Slider LOW_HEALTH_FROM = LOW_HEALTH.slider("from", "Starts at", 4, 1, 10, 0.5f, " hearts");
	public static final Setting.Slider LOW_HEALTH_SIZE = LOW_HEALTH.slider("size", "Width", 30, 10, 80, 5, "%");
	public static final Setting.Slider LOW_HEALTH_ALPHA = LOW_HEALTH.slider("alpha", "Strength", 80, 20, 100, 5, "%");
	public static final Setting.Toggle LOW_HEALTH_PULSE = LOW_HEALTH.toggle("pulse", "Heartbeat", true);
	public static final Flag KILL_FX = new Flag("kill_effect", Category.VISUALS, "Kill Effect", "Light where somebody died", false);
	public static final Setting.Choice KILL_STYLE = KILL_FX.choice("style", "Style", "Burst", "Rise", "Rings", "Pillar");
	public static final Setting.Choice KILL_COLOR = KILL_FX.choice("color", "Color", Palette.NAMES);
	public static final Setting.Choice KILL_WHO = KILL_FX.choice("who", "For", "Players", "Everything");
	public static final Setting.Toggle KILL_OWN = KILL_FX.toggle("own", "Only for those you hit yourself", false);
	public static final Setting.Slider KILL_SIZE = KILL_FX.slider("size", "Size", 1, 0.4f, 3, 0.1f, "x");
	public static final Setting.Slider KILL_TIME = KILL_FX.slider("time", "Duration", 1.2f, 0.4f, 4, 0.1f, " s");
	public static final Flag TRAILS = new Flag("trails", Category.VISUALS, "Pearl Trails", "A soft line behind pearls and arrows in flight", false);
	public static final Setting.Toggle TRAIL_PEARLS = TRAILS.toggle("pearls", "Ender pearls", true);
	public static final Setting.Toggle TRAIL_ARROWS = TRAILS.toggle("arrows", "Arrows and tridents", true);
	public static final Setting.Toggle TRAIL_OTHERS = TRAILS.toggle("others", "Everything else that is thrown", false);
	public static final Setting.Toggle TRAIL_OWN = TRAILS.toggle("own", "Only yours", false);
	public static final Setting.Choice TRAIL_COLOR = TRAILS.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider TRAIL_WIDTH = TRAILS.slider("width", "Thickness", 0.16f, 0.04f, 0.6f, 0.02f, " blocks");
	public static final Setting.Slider TRAIL_TIME = TRAILS.slider("time", "Stays for", 1.2f, 0.3f, 6, 0.1f, " s");
	public static final Setting.Slider TRAIL_ALPHA = TRAILS.slider("alpha", "Strength", 85, 10, 100, 5, "%");
	public static final HitColor HIT_COLOR = new HitColor();
	public static final Flag DAMAGE = new Flag("damage_numbers", Category.VISUALS, "Damage Numbers", "Shows how much health something lost", false);
	public static final Setting.Choice DAMAGE_COLOR = DAMAGE.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider DAMAGE_SIZE = DAMAGE.slider("size", "Size", 11, 6, 20, 1, "");
	public static final Setting.Toggle DAMAGE_HEAL = DAMAGE.toggle("heal", "Show healing too", false);
	public static final Flag TAGS = new Flag("nametags", Category.VISUALS, "Nametags", "Names in Nyx glass with health and ping", false);
	public static final Setting.Toggle TAGS_HEALTH = TAGS.toggle("health", "Show health", true);
	public static final Setting.Toggle TAGS_PING = TAGS.toggle("ping", "Show ping", true);
	public static final Setting.Toggle TAGS_GLASS = TAGS.toggle("glass", "Background", true);
	public static final Setting.Toggle TAGS_OWN = TAGS.toggle("own", "Your own name in third person", true);
	public static final Setting.Slider TAGS_SIZE = TAGS.slider("size", "Size", 1f, 0.5f, 2f, 0.05f, "x");
	public static final Flag HIDE_PLAYERS = new Flag("hide_players", Category.PLAYER, "Hide Players", "Other players become invisible to you", false);
	public static final Flag TRAJECTORY = new Flag("trajectories", Category.WORLD, "Trajectories", "Where your arrow or pearl will land. Some servers forbid it", false);
	public static final Setting.Choice TRAJECTORY_COLOR = TRAJECTORY.choice("color", "Color", Palette.NAMES);
	public static final Setting.Slider TRAJECTORY_WIDTH = TRAJECTORY.slider("width", "Thickness", 2f, 1, 6, 0.5f, "");
	public static final Flag PREVIEWS = new Flag("previews", Category.INTERFACE, "Item Previews", "See inside shulkers and maps when you hover them", true);
	public static final Setting.Toggle PREVIEW_BOXES = PREVIEWS.toggle("boxes", "Shulker boxes", true);
	public static final Setting.Toggle PREVIEW_MAPS = PREVIEWS.toggle("maps", "Maps", true);
	public static final MotionBlur MOTION_BLUR = new MotionBlur();
	public static final dev.nyxclient.module.impl.WorldHosting HOSTING = new dev.nyxclient.module.impl.WorldHosting();
	public static final Flag COSMETICS = new Flag("cosmetics", Category.PLAYER, "Cosmetics", "Capes, horns, masks and wings that only you see", false) {
		@Override
		public float previewHeight() {
			return 132;
		}

		@Override
		public void preview(net.minecraft.client.gui.GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
			dev.nyxclient.ui.Cosmetics.preview(g, x, y, w, h, a);
		}
	};
	public static final Setting.Choice CAPE = COSMETICS.choice("cape", "Cape", "Smoke", "Black sun", "Black hole", "Starfall", "Storm", "Liquid", "Contours", "Moon", "White moon", "Eclipse", "Lines", "Stars", "Off");
	public static final Setting.Choice HEAD_WEAR = COSMETICS.choice("head", "Head", "Halo", "Demon horns", "Devil horns", "Ram horns", "Spiked crown", "Off");
	public static final Setting.Choice HEAD_LOOK = COSMETICS.choice("head_look", "Head look", "White", "Black", "Clear");
	public static final Setting.Choice FACE_WEAR = COSMETICS.choice("face", "Face", "Off", "Oni mask", "Skull mask", "Gas mask", "Respirator", "Visor");
	public static final Setting.Choice FACE_LOOK = COSMETICS.choice("face_look", "Face look", "Black", "White", "Clear");
	public static final Setting.Choice WING_STYLE = COSMETICS.choice("wing_style", "Wings", "Angel", "Dragon", "Off");
	public static final Setting.Choice WING_LOOK = COSMETICS.choice("wing_look", "Wing look", "White", "Black", "Clear");
	public static final Flag CHAT = new Flag("better_chat", Category.INTERFACE, "Nyx Chat", "Nyx's look, times, tabs, highlights and more; off is Minecraft's own chat", true);
	public static final Setting.Toggle CHAT_LOOK = CHAT.toggle("look", "Nyx look", true);
	public static final Setting.Toggle CHAT_FONT = CHAT.toggle("font", "Nyx font", true);
	public static final Setting.Toggle CHAT_MOVE = CHAT.toggle("move", "Animations", true);
	public static final Setting.Toggle CHAT_TIME = CHAT.toggle("time", "Show the time", true);
	public static final Setting.Toggle CHAT_STACK = CHAT.toggle("stack", "Join repeated messages", true);
	public static final Setting.Toggle CHAT_HISTORY = CHAT.toggle("history", "Long history", true);
	public static final Setting.Toggle CHAT_COPY = CHAT.toggle("copy", "Right click copies a message", true);
	public static final Setting.Toggle CHAT_TABS = CHAT.toggle("tabs", "Tabs", true);
	public static final Setting.Toggle CHAT_NAME = CHAT.toggle("name", "Highlight your name", true);
	public static final Setting.Text CHAT_WORDS = CHAT.text("words", "Highlight words", "", "Words, with commas", 400);
	public static final Setting.Toggle CHAT_SOUND = CHAT.toggle("sound", "Sound for highlights", true);
	public static final Setting.Toggle CHAT_CALC = CHAT.toggle("calculator", "Calculator: =2+2, =nether, =overworld", true);
	public static final Flag AUTO_GG = new Flag("auto_gg", Category.PLAYER, "Auto GG", "Says gg when a game ends", false);
	public static final Setting.Text GG_TEXT = AUTO_GG.text("text", "Message", "gg", "gg", 100);
	public static final Setting.Slider GG_DELAY = AUTO_GG.slider("delay", "Wait first", 1f, 0f, 5f, 0.25f, " s");
	public static final Setting.Text GG_WORDS = AUTO_GG.text("words", "When chat says", "winner:, won the game, game over, victory", "Words, with commas", 400);
	public static final QuickTexts QUICK_TEXTS = new QuickTexts();
	public static final Friends FRIENDS = new Friends();
	public static final Flag RECONNECT = new Flag("reconnect", Category.PLAYER, "Reconnect Buttons", "Join the last server again from the disconnect screen and the pause menu", true);
	public static final dev.nyxclient.module.impl.AutoReconnect AUTO_RECONNECT = new dev.nyxclient.module.impl.AutoReconnect();
	public static final Flag SHOTS = new Flag("screenshot_tools", Category.PLAYER, "Screenshot Tools", "Larger screenshots, without the HUD, straight to the clipboard", false);
	public static final Setting.Choice SHOT_SIZE = SHOTS.choice("size", "Size", "As the window", "2x", "4x");
	public static final Setting.Toggle SHOT_HIDE = SHOTS.toggle("hide", "Leave out HUD and hand", false);
	public static final Setting.Toggle SHOT_COPY = SHOTS.toggle("copy", "Copy every screenshot", true);
	public static final Totems TOTEMS = new Totems();
	public static final Flag DEATH_SPOT = new Flag("death_spot", Category.PLAYER, "Death Coordinates", "Writes in chat where you died", true);
	public static final Flag AFK = new Flag("afk", Category.INTERFACE, "AFK Screen", "A quiet clock when you are away", false);
	public static final Setting.Slider AFK_AFTER = AFK.slider("after", "After", 5, 1, 30, 1, " min");
	public static final Flag PERFORMANCE = new Flag("performance", Category.WORLD, "Performance", "Saves work you don't see", false);
	public static final Setting.Slider BACKGROUND_FPS = PERFORMANCE.slider("background", "FPS in the background", 30, 5, 120, 5, "");
	public static final Setting.Slider ENTITY_DISTANCE = PERFORMANCE.slider("entities", "Show mobs and items up to", 64, 16, 160, 8, " blocks");
	public static final Setting.Toggle PERF_LEAVES = PERFORMANCE.toggle("leaves", "Skip faces inside trees", true);
	public static final Setting.Toggle PERF_HIDDEN = PERFORMANCE.toggle("hidden", "Skip mobs and chests behind walls", true);
	public static final Setting.Toggle PERF_REDSTONE = PERFORMANCE.toggle("redstone", "Far redstone redraws less often", true);
	public static final Setting.Slider PERF_PISTONS = PERFORMANCE.slider("pistons", "Piston movement up to", 32, 0, 68, 4, " blocks");
	public static final Flag QUICK = new Flag("quick", Category.WORLD, "Quick Start and Leave", "Less waiting when the game starts and when you leave", true);
	public static final Setting.Toggle QUICK_START = QUICK.toggle("start", "Menu right after loading", true);
	public static final Setting.Toggle QUICK_PACK = QUICK.toggle("pack", "Keep a server's textures until the next world", true);
	public static final Setting.Toggle QUICK_SAVE = QUICK.toggle("save", "Save worlds faster (files a little bigger)", true);
	public static final Flag POTATO = new Flag("potato", Category.WORLD, "Potato Mode", "Less detail for slow computers", false);
	public static final Setting.Choice POTATO_BLOCKS = POTATO.choice("blocks", "Block textures", "8 pixels", "Original", "4 pixels", "2 pixels", "One color");
	public static final Setting.Toggle POTATO_FIRE = POTATO.toggle("fire", "Low burning blocks", true);
	public static final Setting.Toggle POTATO_MENUS = POTATO.toggle("menus", "Simple Nyx menus: no blur, no glow", true);
	public static final Setting.Toggle POTATO_STILL = POTATO.toggle("still", "No Nyx animations", true);
	public static final Flag FAST_CRYSTALS = new Flag("fast_crystals", Category.CAREFUL, "Fast Crystals", "A crystal you hit is gone at once, without waiting for the server", false);
	public static final Flag FAST_ANCHORS = new Flag("fast_anchors", Category.CAREFUL, "Fast Anchors", "An anchor you blow up is gone at once, without waiting for the server", false);
	public static final PieFinder PIE_FINDER = new PieFinder();
	public static final Flag SMOOTH_F5 = new Flag("smooth_f5", Category.VISUALS, "Smooth Camera", "The camera glides between views: F5, freelook and freecam", true);
	public static final Setting.Slider CAMERA_TIME = SMOOTH_F5.slider("time", "Duration", 0.4f, 0.1f, 1.2f, 0.05f, " s");
	public static final Flag ITEM_LOCK = new Flag("item_lock", Category.PLAYER, "Item Lock", "Locked items can't be dropped by accident", true);
	public static final Setting.Items LOCKED_ITEMS = ITEM_LOCK.items("items", "Locked items", "Search an item");
	public static final Setting.Choice LOCK_DROP = ITEM_LOCK.choice("drop", "Dropping a locked item", "Press twice", "Never");
	public static final Setting.Key LOCK_KEY = ITEM_LOCK.key("lock_key", "Lock what you point at", InputConstants.KEY_L);
	public static final Flag SORT = new Flag("sort", Category.PLAYER, "Inventory Sort", "A button and a key that tidy a chest or your inventory", true);
	public static final Setting.Key SORT_KEY = SORT.key("sort_key", "Sort what you point at", InputConstants.KEY_R);
	public static final Setting.Slider SORT_SPEED = SORT.slider("speed", "Moves per tick", 2, 1, 10, 1, "");
	public static final HotbarScroll HOTBAR_SCROLL = new HotbarScroll();
	public static final ShareConfig SHARE = new ShareConfig();
	public static final Profiles PROFILES = new Profiles();
	public static final Panic PANIC = new Panic();
	public static final Spotify SPOTIFY = new Spotify();
	public static final Compass COMPASS = new Compass();
	public static final Effects EFFECTS = new Effects();
	public static final Flag BARS = new Flag("bars", Category.HUD, "Colored Bars", "Health from green to red, hunger in amber; hits flash white", true);
	public static final Setting.Slider BARS_LOW = BARS.slider("low", "Warn below", 40, 10, 70, 5, "%");
	public static final Flag SCOREBOARD = new Flag("scoreboard", Category.HUD, "Scoreboard", "The sidebar in Nyx glass", true);
	public static final Setting.Toggle SCOREBOARD_NUMBERS = SCOREBOARD.toggle("numbers", "Show score numbers", false);
	public static final Setting.Toggle SCOREBOARD_HIDE = SCOREBOARD.toggle("hide", "Hide the scoreboard", false);
	public static final Flag BOSS_BAR = new Flag("boss_bar", Category.HUD, "Boss Bar", "Slim Nyx bars for bosses and events", true);
	public static final Setting.Toggle BOSS_BAR_HIDE = BOSS_BAR.toggle("hide", "Hide boss bars", false);
	public static final Flag TAB_LIST = new Flag("tab_list", Category.HUD, "Tab List", "The player list in Nyx glass", true);
	public static final Setting.Toggle TAB_PING = TAB_LIST.toggle("ping", "Ping in milliseconds", true);

	/** Nyx+ adds its own modules; the normal build has no trace of them. */
	public static final boolean PLUS;
	private static final List<Module> ALL;

	private static final List<Module> BASE = List.of(INTERFACE, MENUS, INVENTORY, ANIMATIONS, FONT, HOTBAR, NO_HURT_CAM, CLEAR_WEATHER, TOGGLE_SPRINT,
		new Keystrokes(), new Cps(), new Fps(), new Ping(), new Tps(), new Coordinates(), COMPASS, new Armor(), new HeldItem(),
		EFFECTS, new Clock(), new Speed(), new Combat(), new Session(), new Server(), new Address(), new Target(), new Bag(), new Watermark(), SPOTIFY, SCOREBOARD, BOSS_BAR, TAB_LIST,
		ZOOM, FREELOOK, new Snaplook(), CROSSHAIR, OVERLAYS, LOW_FIRE, HAND, LOW_TOTEM, LOW_SHIELD, LOW_POP, SWING, AURA, GLINT, CLEAR_ARMOR, TOTEM_POP, FULLBRIGHT, TIME,
		TAGS, DAMAGE, HIT_COLOR, LOW_HEALTH, KILL_FX, TRAILS, OUTLINE, BREAK_FX, PLACE_FX, LIGHT_LEVELS, FOG, HITBOXES, CHUNKS, ITEM_PHYSICS, PARTICLES, CLUTTER, NO_GHOSTS, SKY, HIDE_PLAYERS,
		new Minimap(), TRAJECTORY, PREVIEWS, MOTION_BLUR, COSMETICS, STREAM_GUARD, NAME_HIDE, SPOOF, ANTI_LEAK, DEBRIS, SATURATION, BLOOM, PUDDLES, MOTES, JUMPS,
		CHAT, AUTO_GG, QUICK_TEXTS, FRIENDS, HOSTING, RECONNECT, AUTO_RECONNECT, SHOTS, TOTEMS, new Warnings(), DEATH_SPOT, AFK, PERFORMANCE, QUICK, POTATO, FAST_CRYSTALS, FAST_ANCHORS, PIE_FINDER, SMOOTH_F5, new ToggleSneak(),
		ITEM_LOCK, SORT, BARS, HOTBAR_SCROLL, SHARE, PROFILES, PANIC, new ModuleList());

	static {
		List<Module> all = new java.util.ArrayList<>(BASE);
		boolean plus = false;
		try {
			for (Object m : (List<?>) Class.forName("dev.nyxclient.plus.Plus").getField("ALL").get(null)) all.add((Module) m);
			plus = true;
		} catch (ClassNotFoundException e) {
			// Normal Nyx.
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		PLUS = plus;
		ALL = List.copyOf(all);
	}

	private Modules() {
	}

	public static List<Module> all() {
		return ALL;
	}
}
