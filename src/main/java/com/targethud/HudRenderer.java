package com.targethud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

/** The 2D panel (name, health, ping, items, armor) - same look as TargetHUD 1.4. */
final class HudRenderer {
	private static final int SLOT = 22;

	// origin of the panel on screen, so the wave animation stays continuous
	private static int waveOriginX;
	private static int waveOriginY;

	private HudRenderer() {
	}

	static void render(GuiGraphics g) {
		TargetHudConfig cfg = TargetHudClient.getConfig();
		if (!cfg.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) return;

		Player target = TargetHudClient.getTarget(mc, cfg.displaySeconds);
		if (target == null) return;

		draw(g, mc, cfg, target.getName().getString(), Math.round(target.getHealth()), ping(mc, target), items(target));
	}

	/** Used by the config screen: shows the panel with your own data. */
	static void drawPreview(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		String name = "Steve";
		int hp = 20;
		ItemStack[] items = new ItemStack[6];
		if (mc.player != null) {
			name = mc.player.getName().getString();
			hp = Math.round(mc.player.getHealth());
			items = items(mc.player);
		}
		draw(g, mc, TargetHudClient.getConfig(), name, hp, 42, items);
	}

	private static ItemStack[] items(Player p) {
		return new ItemStack[]{
				p.getMainHandItem(), p.getOffhandItem(),
				p.getItemBySlot(EquipmentSlot.HEAD), p.getItemBySlot(EquipmentSlot.CHEST),
				p.getItemBySlot(EquipmentSlot.LEGS), p.getItemBySlot(EquipmentSlot.FEET)
		};
	}

	private static int ping(Minecraft mc, Player p) {
		ClientPacketListener conn = mc.getConnection();
		if (conn == null) return 0;
		PlayerInfo info = conn.getPlayerInfo(p.getUUID());
		return info != null ? info.getLatency() : 0;
	}

	private static void draw(GuiGraphics g, Minecraft mc, TargetHudConfig cfg, String name, int hp, int ping, ItemStack[] items) {
		int itemCount = (cfg.showHandItems ? 2 : 0) + (cfg.showArmor ? 4 : 0);
		int iconsWidth = itemCount > 0 ? itemCount * SLOT - 6 : 0;

		StringBuilder sb = new StringBuilder(shorten(name, 10));
		if (cfg.showHealth) sb.append("  ❤ ").append(hp);
		if (cfg.showPing) sb.append("  ").append(ping).append("ms");
		String text = sb.toString();
		int textWidth = mc.font.width(text);

		int w = Math.max(iconsWidth, textWidth) + 16;
		int h = itemCount > 0 ? SLOT + 16 + 6 : 21;

		float scale = cfg.scalePercent / 100f;
		int sw = Math.round(w * scale);
		int sh = Math.round(h * scale);
		int guiW = g.guiWidth();
		int guiH = g.guiHeight();
		int px = Math.max(0, Math.min(cfg.x, guiW - sw));
		int py = Math.max(0, Math.min(guiH / 2 - sh / 2 + cfg.yOffset, guiH - sh));

		int bgAlpha = Math.round(cfg.backgroundOpacity * 2.55f);
		int borderAlpha = Math.round(cfg.borderOpacity * 2.55f);
		double speed = cfg.animated ? cfg.waveSpeed / 100.0 : 0.0;
		double time = System.currentTimeMillis() * speed / 700.0;
		int[] theme = TargetHudConfig.theme(cfg.colorTheme);

		waveOriginX = px;
		waveOriginY = py;

		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		try {
			pose.translate(px, py);
			pose.scale(scale, scale);

			if (bgAlpha > 0) {
				fillRoundedRectWave(g, 0, 0, w, h, cfg.cornerRadius, bgAlpha, time, theme);
			}
			if (cfg.borderThickness > 0 && borderAlpha > 0) {
				fillRoundedRingBorder(g, 0, 0, w, h, cfg.cornerRadius, cfg.borderThickness, borderAlpha, time, theme);
			}

			int cx = w / 2;
			g.drawCenteredString(mc.font, text, cx, 6, -1);

			if (itemCount > 0) {
				int iconY = SLOT;
				int iconX = cx - iconsWidth / 2;
				int first = cfg.showHandItems ? 0 : 2;
				int last = cfg.showArmor ? 5 : 1;
				for (int i = first; i <= last; i++) {
					drawIcon(g, mc, items[i], iconX, iconY);
					iconX += SLOT;
				}
			}
		} finally {
			pose.popMatrix();
		}
	}

	private static void drawIcon(GuiGraphics g, Minecraft mc, ItemStack stack, int x, int y) {
		if (stack != null && !stack.isEmpty()) {
			g.renderItem(stack, x, y);
			g.renderItemDecorations(mc.font, stack, x, y, null);
		}
	}

	private static String shorten(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}

	// ------------------------------------------------------------ wave / rounded drawing

	private static int waveColorAt(int px, int py, double time, int alpha, int[] t) {
		double k = Math.sin((px + waveOriginX) * 0.15 + (py + waveOriginY) * 0.25 + time) * 0.5 + 0.5;
		int r = (int) (t[0] + (t[3] - t[0]) * k);
		int gr = (int) (t[1] + (t[4] - t[1]) * k);
		int b = (int) (t[2] + (t[5] - t[2]) * k);
		return (alpha << 24) | (r << 16) | (gr << 8) | b;
	}

	/** Left/right pixel bounds of a rounded rectangle on row y, or null if the row is outside. */
	private static int[] roundedBoundsForRow(int x1, int y1, int x2, int y2, int r, int y) {
		if (y < y1 || y >= y2) return null;
		int h = y2 - y1;
		r = Math.min(r, Math.min((x2 - x1) / 2, h / 2));
		int dy = y - y1;
		int left = x1;
		int right = x2;
		if (dy < r) {
			int d = r - dy;
			int inset = (int) Math.round(Math.sqrt(Math.max(0.0, (double) r * r - (double) d * d)));
			left = x1 + r - inset;
			right = x2 - r + inset;
		} else if (dy >= h - r) {
			int d = dy - (h - r) + 1;
			int inset = (int) Math.round(Math.sqrt(Math.max(0.0, (double) r * r - (double) d * d)));
			left = x1 + r - inset;
			right = x2 - r + inset;
		}
		return new int[]{left, right};
	}

	private static void fillWaveRow(GuiGraphics g, int xa, int xb, int y, int step, double time, int alpha, int[] t) {
		for (int x = xa; x < xb; x += step) {
			int c = waveColorAt(x, y, time, alpha, t);
			int len = Math.min(step, xb - x);
			g.fill(x, y, x + len, y + 1, c);
		}
	}

	private static void fillRoundedRectWave(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int alpha, double time, int[] t) {
		if (x2 <= x1 || y2 <= y1) return;
		for (int y = y1; y < y2; y++) {
			int[] b = roundedBoundsForRow(x1, y1, x2, y2, r, y);
			if (b != null) fillWaveRow(g, b[0], b[1], y, 3, time, alpha, t);
		}
	}

	private static void fillRoundedRingBorder(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int th, int alpha, double time, int[] t) {
		if (x2 <= x1 || y2 <= y1) return;
		int ix1 = x1 + th, iy1 = y1 + th, ix2 = x2 - th, iy2 = y2 - th;
		int ir = Math.max(0, r - th);
		for (int y = y1; y < y2; y++) {
			int[] outer = roundedBoundsForRow(x1, y1, x2, y2, r, y);
			if (outer == null) continue;
			int[] inner = (ix2 > ix1 && iy2 > iy1) ? roundedBoundsForRow(ix1, iy1, ix2, iy2, ir, y) : null;
			if (inner == null) {
				fillWaveRow(g, outer[0], outer[1], y, 3, time, alpha, t);
			} else {
				fillWaveRow(g, outer[0], inner[0], y, 3, time, alpha, t);
				fillWaveRow(g, inner[1], outer[1], y, 3, time, alpha, t);
			}
		}
	}
}
