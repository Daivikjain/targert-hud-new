package com.targethud;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Integer slider with a live label, e.g. "Size: 120%". */
public class ConfigSlider extends AbstractSliderButton {
	private final String label;
	private final int min;
	private final int max;
	private final IntFunction<String> format;
	private final IntConsumer onChange;

	public ConfigSlider(int x, int y, int width, int height, String label, int min, int max, int value,
						IntFunction<String> format, IntConsumer onChange) {
		super(x, y, width, height, Component.empty(),
				(double) (Mth.clamp(value, min, max) - min) / Math.max(1, max - min));
		this.label = label;
		this.min = min;
		this.max = max;
		this.format = format;
		this.onChange = onChange;
		updateMessage();
	}

	public int current() {
		return min + (int) Math.round(this.value * (max - min));
	}

	/** Move the handle from code (does not fire the change callback). */
	public void setCurrent(int v) {
		this.value = (double) (Mth.clamp(v, min, max) - min) / Math.max(1, max - min);
		updateMessage();
	}

	@Override
	public void updateMessage() {
		setMessage(Component.literal(label + ": " + format.apply(current())));
	}

	@Override
	public void applyValue() {
		if (onChange != null) onChange.accept(current());
	}
}
