package breezeclient.breezeclient.client.dev;

import breezeclient.breezeclient.client.BreezClientClient;
import breezeclient.breezeclient.client.gui.ModuleScreen;
import breezeclient.breezeclient.client.gui.Tabs;
import breezeclient.breezeclient.client.gui.Toasts;
import breezeclient.breezeclient.core.Module;
import net.minecraft.client.Screenshot;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * Developer tour (BREEZ_SELFTEST=gui): joins a world, opens every GUI screen one after another and saves a screenshot of
 * each to run/screenshots, then quits. Used to check the look without a human at the keyboard.
 */
public final class GuiTour {
	private record Step(int tick, Runnable action) {}

	private static final List<Step> STEPS = new ArrayList<>();
	private static int ticks = -1;

	private GuiTour() {}

	public static boolean register() {
		if (!"gui".equalsIgnoreCase(System.getenv("BREEZ_SELFTEST"))) return false;
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> {
			ticks = 0;
			build(mc);
		});
		ClientTickEvents.END_CLIENT_TICK.register(GuiTour::tick);
		return true;
	}

	private static void shot(Minecraft mc) {
		Screenshot.grab(FabricLoader.getInstance().getGameDir().toFile(), mc.gameRenderer.mainRenderTarget(), c -> {});
	}

	private static void build(Minecraft mc) {
		int t = 100;
		STEPS.add(new Step(10, () -> {
			mc.options.pauseOnLostFocus = false;
			var be = breezeclient.breezeclient.client.Modules.blockEsp.blocks;
			be.reset();
			be.add("ancient_debris");
			be.add("spawner");
			be.find("spawner").enabled = false;
			be.find("spawner").setOpacity(0.55);
			breezeclient.breezeclient.client.gui.GuiState.HUD.put("musichud", new int[] {150, 130, 0, 0});
			BreezClientClient.MODULES.get("MusicHUD").setEnabled(true);
		}));
		STEPS.add(new Step(25, () -> SelfTest.reviveAtStart(mc)));
		STEPS.add(new Step(40, () -> { // ESP through a wall: chest and spawner behind a stone wall in front of you
			mc.gui.setScreen(null);
			mc.player.setXRot(10);
			mc.player.xRotO = 10;
			var server = mc.getSingleplayerServer();
			if (server != null) server.execute(() -> {
				for (String c : List.of("tp @s 0.5 166 0.5 0 10", "fill ~-3 ~-1 ~-3 ~3 ~-1 ~8 minecraft:stone", "fill ^-2 ^ ^2 ^2 ^2 ^2 minecraft:stone", "setblock ^-1 ^ ^4 minecraft:chest", "setblock ^1 ^ ^5 minecraft:spawner"))
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute as @a at @s run " + c);
			});
			BreezClientClient.MODULES.get("StorageESP").setEnabled(true);
			BreezClientClient.MODULES.get("SpawnerESP").setEnabled(true);
		}));
		STEPS.add(new Step(70, () -> shot(mc)));
		STEPS.add(new Step(95, () -> {
			mc.gui.setScreen(null);
			shot(mc);
		})); // the music card on the plain game view
		STEPS.add(new Step(t - 20, () -> {
			for (String n : List.of("StorageESP", "SpawnerESP", "KillSwitch", "Freecam", "PlayerESP", "SusChunks")) {
				Module m = BreezClientClient.MODULES.get(n);
				if (m != null) m.setEnabled(true);
			}
			BreezClientClient.MODULES.get("StorageESP").setKey(com.mojang.blaze3d.platform.InputConstants.KEY_G);
			BreezClientClient.MODULES.get("SpawnerESP").setChatFeedback(true);
			Toasts.show("SpawnerESP", "Enabled", 0xFF55FF55);
			Toasts.show("Amethyst geode", "Fully grown at 12 -40 88 (94%)");
		}));
		String[] tabs = {"Modules", "Config", "GUI", "Macros", "Profiles", "Waypoints", "HUD"};
		for (String tab : tabs) {
			final String name = tab;
			STEPS.add(new Step(t, () -> Tabs.open(name)));
			STEPS.add(new Step(t + 14, () -> shot(mc)));
			t += 30;
		}
		for (String module : List.of("BlockESP", "StorageESP", "SusChunks", "KillSwitch", "HitBox", "RTPBaseFinder")) {
			final String name = module;
			STEPS.add(new Step(t, () -> mc.gui.setScreen(new ModuleScreen(BreezClientClient.MODULES.get(name)))));
			if (name.equals("BlockESP")) STEPS.add(new Step(t + 7, () -> {
				try {
					var f = breezeclient.breezeclient.client.gui.BreezScreen.class.getDeclaredField("windows");
					f.setAccessible(true);
					((java.util.List<breezeclient.breezeclient.client.gui.Window>) f.get(mc.gui.screen())).get(0).scroll = 150;
				} catch (ReflectiveOperationException ignored) {
					// dev tour only
				}
			}));
			STEPS.add(new Step(t + 14, () -> shot(mc)));
			t += 30;
		}
		STEPS.add(new Step(t + 10, () -> mc.gui.setScreen(null)));
		STEPS.add(new Step(t + 30, () -> shot(mc)));
		STEPS.add(new Step(t + 60, mc::stop));
	}

	private static void tick(Minecraft mc) {
		if (ticks < 0 || mc.player == null) return;
		ticks++;
		for (Step s : STEPS) if (s.tick() == ticks) s.action().run();
	}
}
