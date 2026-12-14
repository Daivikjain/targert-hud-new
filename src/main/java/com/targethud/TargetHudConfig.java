package com.targethud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * All settings live here as plain public fields (saved to config/targethud.json).
 * Fields annotated with {@link R} are clamped automatically in {@link #validate()}.
 * Old v1.4 config files still load: missing new fields simply keep their defaults.
 */
public class TargetHudConfig {
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.FIELD)
	public @interface R {
		int min();
		int max();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("targethud.json");

	public static final String[] THEME_NAMES = {"Purple", "Ocean", "Toxic", "Sunset", "Crimson", "Mono"};
	// each theme: r1,g1,b1 -> r2,g2,b2
	private static final int[][] THEMES = {
			{155, 48, 255, 255, 62, 201},
			{0, 120, 255, 0, 230, 220},
			{40, 200, 60, 200, 255, 60},
			{255, 80, 40, 255, 200, 50},
			{150, 10, 30, 255, 60, 90},
			{90, 90, 100, 230, 230, 240}
	};

	// ------------------------------------------------------------------ HUD panel (v1.4)
	public boolean enabled = true;
	@R(min = 0, max = 10000) public int x = 10;
	@R(min = -10000, max = 10000) public int yOffset = 0;
	@R(min = 50, max = 300) public int scalePercent = 100;
	@R(min = 1, max = 60) public int displaySeconds = 5;
	@R(min = 0, max = 100) public int backgroundOpacity = 25;
	@R(min = 0, max = 100) public int borderOpacity = 100;
	@R(min = 0, max = 8) public int borderThickness = 3;
	@R(min = 0, max = 20) public int cornerRadius = 10;
	public int colorTheme = 0;
	public boolean showHealth = true;
	public boolean showPing = true;
	public boolean showHandItems = true;
	public boolean showArmor = true;
	public boolean animated = true;
	@R(min = 10, max = 300) public int waveSpeed = 100;

	// ------------------------------------------------------------------ World overlay (new)
	public boolean overlayEnabled = true;
	/** How long (seconds) after your last hit the circles / hitbox stay on that enemy. */
	@R(min = 1, max = 120) public int overlaySeconds = 8;

	// --- reach values (tenths of a block: 30 = 3.0)
	public boolean autoMyReach = true;
	@R(min = 10, max = 100) public int myReach = 30;
	public boolean autoEnemyReach = false;
	@R(min = 10, max = 100) public int enemyReach = 30;

	// --- reach circles
	public boolean circlesEnabled = true;
	public boolean showMyCircle = true;
	public boolean showEnemyCircle = true;
	/** Add the other player's half hitbox width, so the ring matches the real reach check. */
	public boolean circleIncludeHitbox = true;
	/** 0 = feet, 100 = top of the head. */
	@R(min = 0, max = 100) public int circleHeight = 0;
	@R(min = 1, max = 12) public int circleThickness = 3;
	@R(min = 16, max = 256) public int circleSegments = 96;
	/** 0 = solid, 1 = dashed, 2 = dotted */
	@R(min = 0, max = 2) public int circleStyle = 0;
	public boolean circleGlow = true;
	@R(min = 0, max = 100) public int circleGlowIntensity = 45;

	// --- hitbox
	public boolean hitboxEnabled = true;
	@R(min = 1, max = 12) public int hitboxThickness = 3;
	/** Grow / shrink the drawn box, in hundredths of a block. */
	@R(min = -10, max = 30) public int hitboxExpand = 0;
	public boolean hitboxEyeLine = true;
	public boolean hitboxFill = true;
	@R(min = 0, max = 100) public int hitboxFillAlpha = 14;
	public boolean hitboxGlow = true;
	@R(min = 1, max = 10) public int hitboxGlowLayers = 5;
	/** Outer reach of the glow, hundredths of a block. */
	@R(min = 1, max = 40) public int hitboxGlowSize = 14;
	@R(min = 0, max = 100) public int hitboxGlowIntensity = 60;
	public boolean hitboxPulse = true;
	@R(min = 10, max = 300) public int pulseSpeed = 100;
	public boolean rainbow = false;
	@R(min = 10, max = 300) public int rainbowSpeed = 100;

	// --- colours (ARGB). "In" = target is inside the relevant reach, "Out" = not.
	public int myCircleIn = 0xFF3DDC84;
	public int myCircleOut = 0xFFFF4D4D;
	public int enemyCircleIn = 0xFFFF9F1C;
	public int enemyCircleOut = 0xFF9B5CFF;
	public int hitboxIn = 0xFF00FF7F;
	public int hitboxOut = 0xFFFF3B3B;

	// ------------------------------------------------------------------ helpers
	public static int[] theme(int index) {
		return THEMES[Math.max(0, Math.min(index, THEMES.length - 1))];
	}

	public void validate() {
		try {
			for (Field f : TargetHudConfig.class.getDeclaredFields()) {
				R r = f.getAnnotation(R.class);
				if (r != null && f.getType() == int.class) {
					f.setInt(this, Math.max(r.min(), Math.min(r.max(), f.getInt(this))));
				}
			}
		} catch (IllegalAccessException ignored) {
		}
		colorTheme = Math.max(0, Math.min(colorTheme, THEMES.length - 1));
	}

	/** Restore every setting to its default. */
	public void reset() {
		TargetHudConfig fresh = new TargetHudConfig();
		try {
			for (Field f : TargetHudConfig.class.getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers())) continue;
				f.set(this, f.get(fresh));
			}
		} catch (IllegalAccessException ignored) {
		}
	}

	public static TargetHudConfig load() {
		TargetHudConfig cfg = null;
		try {
			if (Files.exists(PATH)) {
				cfg = GSON.fromJson(Files.readString(PATH), TargetHudConfig.class);
			}
		} catch (Exception e) {
			System.err.println("[TargetHUD] Could not read config, using defaults: " + e);
		}
		if (cfg == null) cfg = new TargetHudConfig();
		cfg.validate();
		cfg.save();
		return cfg;
	}

	public void save() {
		validate();
		try {
			Files.createDirectories(PATH.getParent());
			Files.writeString(PATH, GSON.toJson(this));
		} catch (IOException e) {
			System.err.println("[TargetHUD] Could not save config: " + e);
		}
	}
}
