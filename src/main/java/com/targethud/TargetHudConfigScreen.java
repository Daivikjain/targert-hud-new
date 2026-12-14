package com.targethud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/** Mod Menu config screen. Tabs: HUD, Style, Info, Reach, Circles, Hitbox, Glow, Colors. */
public class TargetHudConfigScreen extends Screen {
	private enum Tab {
		HUD("HUD"), STYLE("Style"), INFO("Info"), REACH("Reach"),
		CIRCLES("Circles"), HITBOX("Hitbox"), GLOW("Glow"), COLORS("Colors");

		final String label;
		Tab(String label) { this.label = label; }
	}

	private static final int COL_W = 154;
	private static final int ROW_H = 24;
	private static final int ROW_Y0 = 58;

	private static Tab tab = Tab.HUD;

	private final Screen parent;
	private TargetHudConfig cfg;
	private int slot;

	public TargetHudConfigScreen(Screen parent) {
		super(Component.literal("Target HUD Settings"));
		this.parent = parent;
	}

	// ------------------------------------------------------------------ layout helpers

	private int colX() {
		return slot % 2 == 0 ? this.width / 2 - COL_W - 3 : this.width / 2 + 3;
	}

	private int rowY() {
		return ROW_Y0 + (slot / 2) * ROW_H;
	}

	private void next() {
		slot++;
	}

	private ConfigSlider slider(String label, int min, int max, String suffix, IntSupplier get, IntConsumer set) {
		return slider(label, min, max, v -> v + suffix, get, set);
	}

	private ConfigSlider slider(String label, int min, int max, IntFunction<String> fmt, IntSupplier get, IntConsumer set) {
		ConfigSlider s = new ConfigSlider(colX(), rowY(), COL_W, 20, label, min, max, get.getAsInt(), fmt, set);
		next();
		return addRenderableWidget(s);
	}

	private static String onOff(String label, boolean on) {
		return label + ": " + (on ? "§aON" : "§cOFF");
	}

	private Button toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
		Button b = Button.builder(Component.literal(onOff(label, get.getAsBoolean())), btn -> {
			boolean now = !get.getAsBoolean();
			set.accept(now);
			btn.setMessage(Component.literal(onOff(label, now)));
		}).bounds(colX(), rowY(), COL_W, 20).build();
		next();
		return addRenderableWidget(b);
	}

	private Button cycle(String label, String[] options, IntSupplier get, IntConsumer set) {
		Button b = Button.builder(Component.literal(label + ": " + options[get.getAsInt()]), btn -> {
			int now = (get.getAsInt() + 1) % options.length;
			set.accept(now);
			btn.setMessage(Component.literal(label + ": " + options[now]));
		}).bounds(colX(), rowY(), COL_W, 20).build();
		next();
		return addRenderableWidget(b);
	}

	private Button colorButton(String label, IntSupplier get, IntConsumer set) {
		Button b = Button.builder(colorLabel(label, get.getAsInt()), btn ->
				this.minecraft.setScreen(new ColorPickerScreen(this, label, get, set)))
				.bounds(colX(), rowY(), COL_W, 20).build();
		next();
		return addRenderableWidget(b);
	}

	private static Component colorLabel(String label, int argb) {
		int rgb = argb & 0xFFFFFF;
		return Component.literal(label + "  ")
				.append(Component.literal("███").withStyle(s -> s.withColor(rgb)));
	}

	private static String tenths(int v) {
		return (v / 10) + "." + (v % 10);
	}

	// ------------------------------------------------------------------ build

	@Override
	protected void init() {
		cfg = TargetHudClient.getConfig();
		slot = 0;

		// tab row
		Tab[] tabs = Tab.values();
		int tw = Math.min(54, (this.width - 16) / tabs.length - 2);
		int total = tabs.length * (tw + 2) - 2;
		int tx = (this.width - total) / 2;
		for (int i = 0; i < tabs.length; i++) {
			final Tab t = tabs[i];
			Button b = Button.builder(Component.literal(t.label), btn -> {
				tab = t;
				rebuildWidgets();
			}).bounds(tx + i * (tw + 2), 28, tw, 20).build();
			b.active = tab != t;
			addRenderableWidget(b);
		}

		switch (tab) {
			case HUD -> {
				toggle("HUD", () -> cfg.enabled, v -> cfg.enabled = v);
				slider("X position", 0, Math.max(this.width, 100), " px", () -> cfg.x, v -> cfg.x = v);
				slider("Y offset", -this.height, this.height, " px", () -> cfg.yOffset, v -> cfg.yOffset = v);
				slider("Size", 50, 300, "%", () -> cfg.scalePercent, v -> cfg.scalePercent = v);
				slider("Show time", 1, 60, " s", () -> cfg.displaySeconds, v -> cfg.displaySeconds = v);
			}
			case STYLE -> {
				slider("Background opacity", 0, 100, "%", () -> cfg.backgroundOpacity, v -> cfg.backgroundOpacity = v);
				slider("Border opacity", 0, 100, "%", () -> cfg.borderOpacity, v -> cfg.borderOpacity = v);
				slider("Border thickness", 0, 8, " px", () -> cfg.borderThickness, v -> cfg.borderThickness = v);
				slider("Corner radius", 0, 20, " px", () -> cfg.cornerRadius, v -> cfg.cornerRadius = v);
				cycle("Color", TargetHudConfig.THEME_NAMES, () -> cfg.colorTheme, v -> cfg.colorTheme = v);
				toggle("Wave animation", () -> cfg.animated, v -> cfg.animated = v);
				slider("Wave speed", 10, 300, "%", () -> cfg.waveSpeed, v -> cfg.waveSpeed = v);
			}
			case INFO -> {
				toggle("Health", () -> cfg.showHealth, v -> cfg.showHealth = v);
				toggle("Ping", () -> cfg.showPing, v -> cfg.showPing = v);
				toggle("Hand items", () -> cfg.showHandItems, v -> cfg.showHandItems = v);
				toggle("Armor", () -> cfg.showArmor, v -> cfg.showArmor = v);
			}
			case REACH -> {
				toggle("Overlay (H: HUD, J: this)", () -> cfg.overlayEnabled, v -> cfg.overlayEnabled = v);
				slider("Keep on target", 1, 120, " s", () -> cfg.overlaySeconds, v -> cfg.overlaySeconds = v);
				toggle("Reach circles", () -> cfg.circlesEnabled, v -> cfg.circlesEnabled = v);
				toggle("Hitbox", () -> cfg.hitboxEnabled, v -> cfg.hitboxEnabled = v);
				toggle("My reach: auto", () -> cfg.autoMyReach, v -> cfg.autoMyReach = v);
				slider("My reach", 10, 100, v -> tenths(v) + " blocks", () -> cfg.myReach, v -> cfg.myReach = v);
				toggle("Enemy reach: auto", () -> cfg.autoEnemyReach, v -> cfg.autoEnemyReach = v);
				slider("Enemy reach", 10, 100, v -> tenths(v) + " blocks", () -> cfg.enemyReach, v -> cfg.enemyReach = v);
			}
			case CIRCLES -> {
				toggle("My circle", () -> cfg.showMyCircle, v -> cfg.showMyCircle = v);
				toggle("Enemy circle", () -> cfg.showEnemyCircle, v -> cfg.showEnemyCircle = v);
				toggle("Add hitbox width", () -> cfg.circleIncludeHitbox, v -> cfg.circleIncludeHitbox = v);
				slider("Height on body", 0, 100, "%", () -> cfg.circleHeight, v -> cfg.circleHeight = v);
				slider("Thickness", 1, 12, " px", () -> cfg.circleThickness, v -> cfg.circleThickness = v);
				slider("Smoothness", 16, 256, "", () -> cfg.circleSegments, v -> cfg.circleSegments = v);
				cycle("Style", new String[]{"Solid", "Dashed", "Dotted"}, () -> cfg.circleStyle, v -> cfg.circleStyle = v);
				toggle("Circle glow", () -> cfg.circleGlow, v -> cfg.circleGlow = v);
				slider("Circle glow strength", 0, 100, "%", () -> cfg.circleGlowIntensity, v -> cfg.circleGlowIntensity = v);
			}
			case HITBOX -> {
				toggle("Hitbox", () -> cfg.hitboxEnabled, v -> cfg.hitboxEnabled = v);
				slider("Line thickness", 1, 12, " px", () -> cfg.hitboxThickness, v -> cfg.hitboxThickness = v);
				slider("Grow / shrink", -10, 30, v -> (v / 100.0) + " blocks", () -> cfg.hitboxExpand, v -> cfg.hitboxExpand = v);
				toggle("Eye-height line", () -> cfg.hitboxEyeLine, v -> cfg.hitboxEyeLine = v);
				toggle("Filled box", () -> cfg.hitboxFill, v -> cfg.hitboxFill = v);
				slider("Fill opacity", 0, 100, "%", () -> cfg.hitboxFillAlpha, v -> cfg.hitboxFillAlpha = v);
				toggle("Rainbow", () -> cfg.rainbow, v -> cfg.rainbow = v);
				slider("Rainbow speed", 10, 300, "%", () -> cfg.rainbowSpeed, v -> cfg.rainbowSpeed = v);
			}
			case GLOW -> {
				toggle("Hitbox glow", () -> cfg.hitboxGlow, v -> cfg.hitboxGlow = v);
				slider("Glow strength", 0, 100, "%", () -> cfg.hitboxGlowIntensity, v -> cfg.hitboxGlowIntensity = v);
				slider("Glow size", 1, 40, v -> (v / 100.0) + " blocks", () -> cfg.hitboxGlowSize, v -> cfg.hitboxGlowSize = v);
				slider("Glow layers", 1, 10, "", () -> cfg.hitboxGlowLayers, v -> cfg.hitboxGlowLayers = v);
				toggle("Pulse", () -> cfg.hitboxPulse, v -> cfg.hitboxPulse = v);
				slider("Pulse speed", 10, 300, "%", () -> cfg.pulseSpeed, v -> cfg.pulseSpeed = v);
			}
			case COLORS -> {
				colorButton("Hitbox: in my reach", () -> cfg.hitboxIn, v -> cfg.hitboxIn = v);
				colorButton("Hitbox: out of reach", () -> cfg.hitboxOut, v -> cfg.hitboxOut = v);
				colorButton("My circle: in reach", () -> cfg.myCircleIn, v -> cfg.myCircleIn = v);
				colorButton("My circle: out", () -> cfg.myCircleOut, v -> cfg.myCircleOut = v);
				colorButton("Enemy circle: I'm in", () -> cfg.enemyCircleIn, v -> cfg.enemyCircleIn = v);
				colorButton("Enemy circle: I'm out", () -> cfg.enemyCircleOut, v -> cfg.enemyCircleOut = v);
			}
		}

		int by = this.height - 28;
		addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
			cfg.reset();
			rebuildWidgets();
		}).bounds(this.width / 2 - COL_W - 3, by, COL_W, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(this.width / 2 + 3, by, COL_W, 20).build());
	}

	// ------------------------------------------------------------------ render / close

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.renderBackground(g, mouseX, mouseY, delta);
		HudRenderer.drawPreview(g);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		g.drawCenteredString(this.font, this.title, this.width / 2, 10, -1);
		g.drawCenteredString(this.font, "Live preview shown at the HUD position", this.width / 2, this.height - 42, 0xFFAAAAAA);
	}

	@Override
	public void removed() {
		super.removed();
		TargetHudClient.getConfig().save();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(parent);
	}
}
