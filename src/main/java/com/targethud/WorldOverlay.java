package com.targethud;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Everything that is drawn in the 3D world: reach circles for you and your enemy,
 * and the glowing hitbox on your current target.
 *
 * NOTE: this is the only class that touches Minecraft's world-render API, so if a future
 * Minecraft / Fabric API version changes something, this is the only file to fix.
 */
final class WorldOverlay {
	private WorldOverlay() {
	}

	static void register() {
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(WorldOverlay::render);
	}

	// ------------------------------------------------------------------ main entry

	private static void render(WorldRenderContext context) {
		TargetHudConfig cfg = TargetHudClient.getConfig();
		if (!cfg.overlayEnabled || !(cfg.circlesEnabled || cfg.hitboxEnabled)) return;

		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		Player target = TargetHudClient.getTarget(mc, cfg.overlaySeconds);
		if (target == null) return;
		Player me = mc.player;

		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = context.worldState().cameraRenderState.pos;

		AABB myBox = boxAt(me, pt);
		AABB targetBox = boxAt(target, pt);
		Vec3 myEye = me.getEyePosition(pt);
		Vec3 targetEye = target.getEyePosition(pt);

		double myReach = cfg.autoMyReach ? me.entityInteractionRange() : cfg.myReach / 10.0;
		double enemyReach = cfg.autoEnemyReach ? target.entityInteractionRange() : cfg.enemyReach / 10.0;

		// Same maths the game uses: eye position -> closest point of the other hitbox
		boolean targetInMyReach = Math.sqrt(targetBox.distanceToSqr(myEye)) <= myReach;
		boolean iAmInEnemyReach = Math.sqrt(myBox.distanceToSqr(targetEye)) <= enemyReach;

		long now = System.currentTimeMillis();

		// colours for this frame
		int hitboxColor = cfg.rainbow ? rainbow(now, cfg.rainbowSpeed) : (targetInMyReach ? cfg.hitboxIn : cfg.hitboxOut);
		int myCircleColor = targetInMyReach ? cfg.myCircleIn : cfg.myCircleOut;
		int enemyCircleColor = iAmInEnemyReach ? cfg.enemyCircleIn : cfg.enemyCircleOut;
		double pulse = cfg.hitboxPulse ? 0.65 + 0.35 * Math.sin(now / 1000.0 * 4.0 * cfg.pulseSpeed / 100.0) : 1.0;

		PoseStack stack = context.matrices();
		var queue = context.commandQueue();

		// ---- lines: hitbox, glow, circles (one submission)
		queue.submitCustomGeometry(stack, RenderTypes.lines(), (pose, buf) -> {
			Draw d = new Draw(pose, buf, cam);

			if (cfg.hitboxEnabled) {
				drawHitbox(d, cfg, targetBox.inflate(cfg.hitboxExpand / 100.0), target, pt, hitboxColor, pulse);
			}
			if (cfg.circlesEnabled) {
				if (cfg.showMyCircle) {
					drawCircle(d, cfg, me, pt, myReach, target.getBbWidth() / 2.0, myCircleColor);
				}
				if (cfg.showEnemyCircle) {
					drawCircle(d, cfg, target, pt, enemyReach, me.getBbWidth() / 2.0, enemyCircleColor);
				}
			}
		});

		// ---- translucent fill of the hitbox
		if (cfg.hitboxEnabled && cfg.hitboxFill && cfg.hitboxFillAlpha > 0) {
			AABB fillBox = targetBox.inflate(cfg.hitboxExpand / 100.0);
			int fillColor = scaleAlpha(hitboxColor, (int) (cfg.hitboxFillAlpha * 2.55 * pulse));
			queue.submitCustomGeometry(stack, RenderTypes.debugFilledBox(), (pose, buf) ->
					fillBox(new Draw(pose, buf, cam), fillBox, fillColor));
		}
	}

	// ------------------------------------------------------------------ hitbox

	private static void drawHitbox(Draw d, TargetHudConfig cfg, AABB box, Entity target, float pt, int color, double pulse) {
		float w = cfg.hitboxThickness;

		if (cfg.hitboxGlow && cfg.hitboxGlowIntensity > 0) {
			int layers = cfg.hitboxGlowLayers;
			double size = cfg.hitboxGlowSize / 100.0;
			for (int i = layers; i >= 1; i--) {
				double f = (double) i / layers;           // 1.0 = outermost layer
				double grow = size * f;
				// outer layers are fainter, inner layers brighter
				double a = cfg.hitboxGlowIntensity / 100.0 * pulse * Math.pow(1.0 - f + 1.0 / layers, 1.6) * 0.55;
				int c = scaleAlpha(color, (int) Mth.clamp(a * 255.0, 0, 255));
				d.boxLines(box.inflate(grow), c, w + (float) (f * 5.0));
			}
		}

		d.boxLines(box, scaleAlpha(color, 255), w);

		if (cfg.hitboxEyeLine) {
			double eye = target.getPosition(pt).y + target.getEyeHeight();
			d.rect(box.minX, eye, box.minZ, box.maxX, box.maxZ, scaleAlpha(color, 230), Math.max(1f, w - 1f));
		}
	}

	private static void fillBox(Draw d, AABB b, int argb) {
		float x1 = d.x(b.minX), x2 = d.x(b.maxX);
		float y1 = d.y(b.minY), y2 = d.y(b.maxY);
		float z1 = d.z(b.minZ), z2 = d.z(b.maxZ);
		// bottom, top
		d.quad(x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, argb);
		d.quad(x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, argb);
		// north, south
		d.quad(x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, argb);
		d.quad(x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, argb);
		// west, east
		d.quad(x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, argb);
		d.quad(x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, argb);
	}

	// ------------------------------------------------------------------ circles

	private static void drawCircle(Draw d, TargetHudConfig cfg, Entity owner, float pt, double reach, double otherHalfWidth, int color) {
		Vec3 p = owner.getPosition(pt);
		double radius = reach + (cfg.circleIncludeHitbox ? otherHalfWidth : 0.0);
		double y = p.y + owner.getBbHeight() * (cfg.circleHeight / 100.0) + 0.03;
		int segs = cfg.circleSegments;
		float w = cfg.circleThickness;

		if (cfg.circleGlow && cfg.circleGlowIntensity > 0) {
			for (int i = 3; i >= 1; i--) {
				int a = (int) Mth.clamp(cfg.circleGlowIntensity / 100.0 * 255.0 * 0.35 / i, 0, 255);
				ring(d, p.x, y, p.z, radius, segs, scaleAlpha(color, a), w + i * 3.5f, cfg.circleStyle);
			}
		}
		ring(d, p.x, y, p.z, radius, segs, scaleAlpha(color, 255), w, cfg.circleStyle);
	}

	private static void ring(Draw d, double cx, double cy, double cz, double r, int segs, int color, float w, int style) {
		for (int i = 0; i < segs; i++) {
			if (style == 1 && (i / 2) % 2 == 1) continue; // dashed
			if (style == 2 && i % 2 == 1) continue;       // dotted
			double a1 = Math.PI * 2.0 * i / segs;
			double a2 = Math.PI * 2.0 * (i + 1) / segs;
			d.line(cx + Math.cos(a1) * r, cy, cz + Math.sin(a1) * r,
					cx + Math.cos(a2) * r, cy, cz + Math.sin(a2) * r, color, w);
		}
	}

	// ------------------------------------------------------------------ small helpers

	private static AABB boxAt(Entity e, float pt) {
		Vec3 now = e.getPosition(pt);
		Vec3 cur = e.position();
		return e.getBoundingBox().move(now.x - cur.x, now.y - cur.y, now.z - cur.z);
	}

	private static int rainbow(long ms, int speedPercent) {
		float h = (ms * speedPercent / 100.0f / 4000.0f) % 1.0f;
		return 0xFF000000 | Mth.hsvToRgb(h, 0.9f, 1.0f);
	}

	static int withAlpha(int argb, int alpha) {
		return (Mth.clamp(alpha, 0, 255) << 24) | (argb & 0xFFFFFF);
	}

	/** Alpha stored in the colour (0-255) is multiplied in, so the colour picker's alpha slider matters. */
	private static int scaleAlpha(int argb, int alpha) {
		int own = (argb >>> 24) & 0xFF;
		return withAlpha(argb, own * alpha / 255);
	}

	/**
	 * Wraps a vertex buffer. All coordinates are given in world space and converted to
	 * camera-relative floats (avoids jitter far from the world origin).
	 */
	private static final class Draw {
		private final PoseStack.Pose pose;
		private final VertexConsumer buf;
		private final Vec3 cam;

		Draw(PoseStack.Pose pose, VertexConsumer buf, Vec3 cam) {
			this.pose = pose;
			this.buf = buf;
			this.cam = cam;
		}

		float x(double v) { return (float) (v - cam.x); }
		float y(double v) { return (float) (v - cam.y); }
		float z(double v) { return (float) (v - cam.z); }

		void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
			float ax = x(x1), ay = y(y1), az = z(z1);
			float bx = x(x2), by = y(y2), bz = z(z2);
			float dx = bx - ax, dy = by - ay, dz = bz - az;
			float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
			if (len < 1.0e-6f) return;
			dx /= len; dy /= len; dz /= len;
			buf.addVertex(pose, ax, ay, az).setColor(argb).setNormal(pose, dx, dy, dz).setLineWidth(width);
			buf.addVertex(pose, bx, by, bz).setColor(argb).setNormal(pose, dx, dy, dz).setLineWidth(width);
		}

		void boxLines(AABB b, int argb, float w) {
			// bottom
			line(b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, argb, w);
			line(b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, argb, w);
			line(b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, argb, w);
			line(b.minX, b.minY, b.maxZ, b.minX, b.minY, b.minZ, argb, w);
			// top
			line(b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, argb, w);
			line(b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, argb, w);
			line(b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, argb, w);
			line(b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, argb, w);
			// pillars
			line(b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, argb, w);
			line(b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, argb, w);
			line(b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, argb, w);
			line(b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, argb, w);
		}

		/** Horizontal rectangle at height y. */
		void rect(double minX, double y, double minZ, double maxX, double maxZ, int argb, float w) {
			line(minX, y, minZ, maxX, y, minZ, argb, w);
			line(maxX, y, minZ, maxX, y, maxZ, argb, w);
			line(maxX, y, maxZ, minX, y, maxZ, argb, w);
			line(minX, y, maxZ, minX, y, minZ, argb, w);
		}

		void quad(float x1, float y1, float z1, float x2, float y2, float z2,
				  float x3, float y3, float z3, float x4, float y4, float z4, int argb) {
			buf.addVertex(pose, x1, y1, z1).setColor(argb);
			buf.addVertex(pose, x2, y2, z2).setColor(argb);
			buf.addVertex(pose, x3, y3, z3).setColor(argb);
			buf.addVertex(pose, x4, y4, z4).setColor(argb);
		}
	}
}
