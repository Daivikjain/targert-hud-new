package com.targethud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Pick any colour: R/G/B/A sliders, a hex box and 16 presets, with a live preview. */
public class ColorPickerScreen extends Screen {
	private static final int[] PRESETS = {
			0x00FF7F, 0x3DDC84, 0x32CD32, 0xCCFF00, 0xFFFF00, 0xFFA500, 0xFF9F1C, 0xFF4D4D,
			0xFF0000, 0xFF2E93, 0xB400FF, 0x9B5CFF, 0x1E90FF, 0x00E5FF, 0xFFFFFF, 0x9A9A9A
	};

	private final Screen parent;
	private final String label;
	private final IntSupplier getter;
	private final IntConsumer setter;

	private ConfigSlider sr, sg, sb, sa;
	private EditBox hex;
	private boolean syncing;

	public ColorPickerScreen(Screen parent, String label, IntSupplier getter, IntConsumer setter) {
		super(Component.literal("Colour: " + label));
		this.parent = parent;
		this.label = label;
		this.getter = getter;
		this.setter = setter;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int left = cx - 100;
		int c = getter.getAsInt();

		sr = addRenderableWidget(new ConfigSlider(left, 40, 200, 20, "Red", 0, 255, (c >> 16) & 0xFF, v -> "" + v, v -> fromSliders()));
		sg = addRenderableWidget(new ConfigSlider(left, 62, 200, 20, "Green", 0, 255, (c >> 8) & 0xFF, v -> "" + v, v -> fromSliders()));
		sb = addRenderableWidget(new ConfigSlider(left, 84, 200, 20, "Blue", 0, 255, c & 0xFF, v -> "" + v, v -> fromSliders()));
		sa = addRenderableWidget(new ConfigSlider(left, 106, 200, 20, "Opacity", 0, 255, (c >>> 24) & 0xFF, v -> (v * 100 / 255) + "%", v -> fromSliders()));

		hex = new EditBox(this.font, left, 132, 100, 20, Component.literal("Hex"));
		hex.setMaxLength(7);
		hex.setValue(String.format("#%06X", c & 0xFFFFFF));
		hex.setResponder(this::fromHex);
		addRenderableWidget(hex);

		for (int i = 0; i < PRESETS.length; i++) {
			final int rgb = PRESETS[i];
			int bx = cx - 104 + (i % 8) * 26;
			int by = 158 + (i / 8) * 22;
			addRenderableWidget(Button.builder(
					Component.literal("██").withStyle(s -> s.withColor(rgb)),
					b -> setRgb(rgb)).bounds(bx, by, 24, 20).build());
		}

		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(cx - 50, Math.max(206, this.height - 28), 100, 20).build());
	}

	private void fromSliders() {
		int argb = (sa.current() << 24) | (sr.current() << 16) | (sg.current() << 8) | sb.current();
		setter.accept(argb);
		syncing = true;
		hex.setValue(String.format("#%06X", argb & 0xFFFFFF));
		syncing = false;
	}

	private void fromHex(String text) {
		if (syncing) return;
		String t = text.startsWith("#") ? text.substring(1) : text;
		if (t.length() != 6) return;
		try {
			setRgb(Integer.parseInt(t, 16));
		} catch (NumberFormatException ignored) {
		}
	}

	/** Set the RGB part, keep the current opacity. */
	private void setRgb(int rgb) {
		int argb = (sa.current() << 24) | (rgb & 0xFFFFFF);
		setter.accept(argb);
		syncing = true;
		sr.setCurrent((rgb >> 16) & 0xFF);
		sg.setCurrent((rgb >> 8) & 0xFF);
		sb.setCurrent(rgb & 0xFF);
		hex.setValue(String.format("#%06X", rgb & 0xFFFFFF));
		syncing = false;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		g.drawCenteredString(this.font, this.title, this.width / 2, 14, -1);

		// live preview: checkerboard-ish dark backdrop + the colour with its opacity
		int px = this.width / 2 + 108;
		g.fill(px - 1, 39, px + 41, 81, 0xFFFFFFFF);
		g.fill(px, 40, px + 40, 80, 0xFF202020);
		g.fill(px, 40, px + 40, 80, getter.getAsInt());
	}

	@Override
	public void onClose() {
		TargetHudClient.getConfig().save();
		this.minecraft.setScreen(parent);
	}
}
