package net.aeroclient.onboarding;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.clickgui.ClickGuiScreen;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Theme;
import net.lax1dude.eaglercraft.Base64;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.lax1dude.eaglercraft.profile.CustomSkin;
import net.lax1dude.eaglercraft.profile.DefaultSkins;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.SkinConverter;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;

/**
 * The Aero Launcher's setup (Welcome, Profile & Skin, Performance, Controls & HUD, Finish) happens on the
 * website before the game starts. It leaves its choices in the browser's storage as "aerosetup"; the first time
 * the game starts after that, they're put in place here: your name and skin, the graphics preset, the Aero menu
 * key, the accent color and a few mods. Then the note is removed, so it only happens once.
 *
 * <p>The other way round, {@link #writeProfile()} leaves "aeroprofile" (your name and your skin's face) for the
 * launcher, which shows your skin's head as your profile picture.
 */
public final class LauncherSetup {

	private static final String SETUP_KEY = "aerosetup";
	private static final String PROFILE_KEY = "aeroprofile";

	/** True when the launcher picked your name this time: the game doesn't open the profile screen first. */
	public static boolean nameFromLauncher = false;

	private LauncherSetup() {
	}

	/** Puts the launcher's setup in place, if there is one waiting. Called once, while Aero Client starts. */
	public static void apply() {
		byte[] data = EagRuntime.getStorage(SETUP_KEY);
		if (data == null || data.length == 0) {
			return;
		}
		JSONObject o;
		try {
			o = new JSONObject(new String(data, StandardCharsets.UTF_8));
		} catch (Throwable t) {
			EagRuntime.setStorage(SETUP_KEY, null);
			return;
		}
		List<String> did = new ArrayList<>();
		try {
			boolean profile = false;
			String name = o.optString("name", "").trim();
			if (name.matches("[A-Za-z0-9_]{3,16}")) {
				EaglerProfile.setName(name);
				nameFromLauncher = true;
				profile = true;
				did.add("name");
			}
			JSONObject skin = o.optJSONObject("skin");
			if (skin != null && applySkin(skin)) {
				profile = true;
				did.add("skin");
			}
			if (profile) {
				EaglerProfile.save();
			}
			String preset = o.optString("preset", "");
			if (applyPreset(preset)) {
				did.add("preset " + preset);
			}
			int fps = o.optInt("fps", 0); // a frame rate cap (vsync off), e.g. for a slow computer
			if (fps >= 10 && fps <= 250) {
				Minecraft.getMinecraft().gameSettings.limitFramerate = fps;
				Minecraft.getMinecraft().gameSettings.enableVsync = false;
				Minecraft.getMinecraft().gameSettings.saveOptions();
				did.add("fps " + fps);
			}
			int key = o.optInt("menuKey", 0);
			if (key > 1 && key < 256) {
				ClickGuiScreen.MENU_KEY = key;
				did.add("menu key " + ClickGuiScreen.menuKeyName());
			}
			Integer accent = color(o.optString("accent", ""));
			if (accent != null) {
				Theme.setAccent(accent);
				did.add("accent");
			}
			JSONObject mods = o.optJSONObject("modules");
			if (mods != null) {
				for (Iterator<String> it = mods.keys(); it.hasNext();) {
					String n = it.next();
					Module m = AeroClient.MODULES.getModule(n);
					if (m != null && mods.opt(n) instanceof Boolean) {
						m.setEnabled(mods.getBoolean(n));
					}
				}
				did.add("mods");
			}
			if (o.optBoolean("finished", false)) {
				Onboarding.setupDone(); // the launcher asked everything: the game's own setup isn't needed
				did.add("finished");
			}
			ConfigManager.markDirty();
			AeroClient.LOGGER.info("Aero Client: applied the launcher's setup (" + String.join(", ", did) + ")");
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Aero Client: couldn't apply all of the launcher's setup");
			AeroClient.LOGGER.error(t);
		}
		EagRuntime.setStorage(SETUP_KEY, null);
	}

	/** A default skin by number, or your own picture (64x64 or the old 64x32), like the game's profile screen. */
	private static boolean applySkin(JSONObject skin) {
		if (skin.has("png")) {
			byte[] png = Base64.decodeBase64(skin.optString("png", ""));
			ImageData img = png == null || png.length == 0 ? null : ImageData.loadImageFile(png, "image/png");
			if (img == null) {
				return false;
			}
			if (img.width == 64 && img.height == 32) {
				ImageData full = new ImageData(64, 64, true);
				SkinConverter.convert64x32to64x64(img, full);
				img = full;
			}
			if (img.width != 64 || img.height != 64) {
				return false;
			}
			byte[] raw = new byte[16384];
			for (int i = 0; i < 4096; ++i) {
				int j = i << 2, k = img.pixels[i];
				raw[j] = (byte) (k >>> 24);
				raw[j + 1] = (byte) (k >>> 16);
				raw[j + 2] = (byte) (k >>> 8);
				raw[j + 3] = (byte) (k & 0xFF);
			}
			for (int y = 20; y < 32; ++y) {
				for (int x = 16; x < 40; ++x) {
					raw[(y << 8) | (x << 2)] = (byte) 0xff;
				}
			}
			String file = skin.optString("file", "Launcher skin").replaceAll("[^A-Za-z0-9_ .()-]", "");
			int k = EaglerProfile.addCustomSkin(file.isEmpty() ? "Launcher skin" : file, raw);
			if (k < 0) {
				return false;
			}
			CustomSkin s = EaglerProfile.customSkins.get(k);
			s.model = skin.optBoolean("slim", false) ? SkinModel.ALEX : SkinModel.STEVE;
			EaglerProfile.presetSkinId = -1;
			EaglerProfile.customSkinId = k;
			return true;
		}
		int preset = skin.optInt("preset", -1);
		if (preset >= 0 && preset < DefaultSkins.defaultSkinsMap.length) {
			EaglerProfile.presetSkinId = preset;
			EaglerProfile.customSkinId = -1;
			return true;
		}
		return false;
	}

	/** Chromebook / Max FPS, Balanced or Fancy: render distance, particles, graphics, smooth lighting, clouds. */
	private static boolean applyPreset(String preset) {
		GameSettings gs = Minecraft.getMinecraft().gameSettings;
		if (gs == null) {
			return false;
		}
		if ("chromebook".equals(preset)) {
			gs.renderDistanceChunks = 4;
			gs.particleSetting = 2; // minimal
			gs.fancyGraphics = false;
			gs.ambientOcclusion = 0;
			gs.clouds = 0;
			gs.entityShadows = false;
			gs.mipmapLevels = 0;
			enable("Smart Leaves", true);
			enable("Entity Culling", true);
			enable("Particle Limit", true);
		} else if ("balanced".equals(preset)) {
			gs.renderDistanceChunks = 6;
			gs.particleSetting = 1; // decreased
			gs.fancyGraphics = false;
			gs.ambientOcclusion = 1;
			gs.clouds = 1;
			gs.entityShadows = true;
		} else if ("fancy".equals(preset)) {
			gs.renderDistanceChunks = 10;
			gs.particleSetting = 0; // all
			gs.fancyGraphics = true;
			gs.ambientOcclusion = 2;
			gs.clouds = 2;
			gs.entityShadows = true;
		} else {
			return false;
		}
		gs.saveOptions();
		return true;
	}

	private static void enable(String module, boolean on) {
		Module m = AeroClient.MODULES.getModule(module);
		if (m != null) {
			m.setEnabled(on);
		}
	}

	private static Integer color(String text) {
		if (text == null || !text.matches("#[0-9A-Fa-f]{6}")) {
			return null;
		}
		return 0xFF000000 | Integer.parseInt(text.substring(1), 16);
	}

	/**
	 * Leaves your name and your skin for the launcher (its profile picture is your skin's head): the default
	 * skin's number, or for your own skin its face (the front of the head with the hat layer on top) as 64
	 * colors. Called when Aero Client starts and whenever the profile is saved.
	 */
	public static void writeProfile() {
		try {
			JSONObject o = new JSONObject();
			o.put("name", EaglerProfile.getName());
			o.put("preset", EaglerProfile.presetSkinId);
			int c = EaglerProfile.customSkinId;
			if (EaglerProfile.presetSkinId == -1 && c >= 0 && c < EaglerProfile.customSkins.size()) {
				CustomSkin s = EaglerProfile.customSkins.get(c);
				byte[] t = s.texture; // a, r, g, b for each pixel of the 64x64 skin
				StringBuilder face = new StringBuilder(384);
				for (int y = 0; y < 8; y++) {
					for (int x = 0; x < 8; x++) {
						int f = ((8 + y) * 64 + 8 + x) * 4, h = ((8 + y) * 64 + 40 + x) * 4;
						int at = (t[h] & 0xFF) >= 128 ? h : f; // the hat layer covers the face where it's drawn
						for (int k = 1; k <= 3; k++) {
							String hex = Integer.toHexString(t[at + k] & 0xFF);
							face.append(hex.length() < 2 ? "0" + hex : hex);
						}
					}
				}
				o.put("face", face.toString());
				o.put("slim", s.model == SkinModel.ALEX);
			}
			EagRuntime.setStorage(PROFILE_KEY, o.toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
		}
	}
}
