package com.targethud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public class TargetHudClient implements ClientModInitializer {
	public static final String MOD_ID = "targethud";
	public static final Identifier HUD_LAYER = Identifier.fromNamespaceAndPath(MOD_ID, "target_hud");

	private static KeyMapping toggleHudKey;
	private static KeyMapping toggleOverlayKey;
	private static TargetHudConfig config;

	// ---- current combat target (shared by the HUD panel and the world overlay)
	private static UUID lastHitTargetUuid;
	private static long lastHitTimeMs;

	public static TargetHudConfig getConfig() {
		if (config == null) config = TargetHudConfig.load();
		return config;
	}

	@Override
	public void onInitializeClient() {
		config = TargetHudConfig.load();

		toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.targethud.toggle", InputConstants.Type.KEYSYM, 72 /* H */, KeyMapping.Category.MISC));
		toggleOverlayKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.targethud.toggle_overlay", InputConstants.Type.KEYSYM, 74 /* J */, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleHudKey.consumeClick()) {
				config.enabled = !config.enabled;
				config.save();
			}
			while (toggleOverlayKey.consumeClick()) {
				config.overlayEnabled = !config.overlayEnabled;
				config.save();
			}
		});

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			Minecraft mc = Minecraft.getInstance();
			if (player == mc.player && entity instanceof Player target && target != mc.player) {
				lastHitTargetUuid = target.getUUID();
				lastHitTimeMs = System.currentTimeMillis();
			}
			return InteractionResult.PASS;
		});

		HudElementRegistry.addLast(HUD_LAYER, (graphics, deltaTracker) -> HudRenderer.render(graphics));
		WorldOverlay.register();
	}

	/** A player popping a totem refreshes the HUD timer if it is our target. */
	public static void onTotemUsed(Player player) {
		if (lastHitTargetUuid != null && lastHitTargetUuid.equals(player.getUUID())) {
			lastHitTimeMs = System.currentTimeMillis();
		}
	}

	/**
	 * The player we are currently fighting, or null if the last hit was more than
	 * {@code seconds} ago / the player left or died.
	 */
	public static Player getTarget(Minecraft mc, int seconds) {
		if (lastHitTargetUuid == null || mc.level == null) return null;
		if (System.currentTimeMillis() - lastHitTimeMs > seconds * 1000L) return null;
		Player p = mc.level.getPlayerByUUID(lastHitTargetUuid);
		if (p == null || p.isRemoved() || p.getHealth() <= 0f) return null;
		return p;
	}
}
