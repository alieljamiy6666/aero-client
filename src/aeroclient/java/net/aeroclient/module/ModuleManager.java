package net.aeroclient.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.hud.ArmorStatusModule;
import net.aeroclient.module.hud.BossBarModule;
import net.aeroclient.module.hud.CompassBarModule;
import net.aeroclient.module.hud.DayCounterModule;
import net.aeroclient.module.hud.ItemCounterModule;
import net.aeroclient.module.hud.LightLevelModule;
import net.aeroclient.module.hud.MemoryUsageModule;
import net.aeroclient.module.hud.ReachDisplayModule;
import net.aeroclient.module.hud.ScoreboardModule;
import net.aeroclient.module.hud.SessionStatsModule;
import net.aeroclient.module.hud.SessionTimerModule;
import net.aeroclient.module.hud.TabListModule;
import net.aeroclient.module.hud.FpsGraphModule;
import net.aeroclient.module.hud.PingGraphModule;
import net.aeroclient.module.hud.BiomeDisplayModule;
import net.aeroclient.module.hud.WorldTimeModule;
import net.aeroclient.module.hud.WeatherDisplayModule;
import net.aeroclient.module.hud.NetherCoordsModule;
import net.aeroclient.module.hud.ServerTpsModule;
import net.aeroclient.module.hud.HeldItemInfoModule;
import net.aeroclient.module.hud.PackDisplayModule;
import net.aeroclient.module.hud.DeathCoordinatesModule;
import net.aeroclient.module.hud.BreakProgressModule;
import net.aeroclient.module.hud.ClockModule;
import net.aeroclient.module.hud.CoordinatesModule;
import net.aeroclient.module.hud.CpsModule;
import net.aeroclient.module.hud.FoodPreviewModule;
import net.aeroclient.module.hud.FpsModule;
import net.aeroclient.module.hud.HungerSaturationModule;
import net.aeroclient.module.hud.KeystrokesModule;
import net.aeroclient.module.hud.PingModule;
import net.aeroclient.module.hud.PlayingStatusModule;
import net.aeroclient.module.hud.PotionEffectsModule;
import net.aeroclient.module.hud.ServerInfoModule;
import net.aeroclient.module.hud.SpeedModule;
import net.aeroclient.module.chat.AutoGGModule;
import net.aeroclient.module.chat.JoinLeaveFilterModule;
import net.aeroclient.module.chat.SpamFilterModule;
import net.aeroclient.module.chat.ChatFilterModule;
import net.aeroclient.module.chat.ChatColorsModule;
import net.aeroclient.module.chat.ClickableCoordinatesModule;
import net.aeroclient.module.chat.PrivateMessageAlertsModule;
import net.aeroclient.module.chat.ChatSearchModule;
import net.aeroclient.module.chat.ChatHeadsModule;
import net.aeroclient.module.chat.ChatStyleModule;
import net.aeroclient.module.chat.ChatSizeModule;
import net.aeroclient.module.chat.ChatScrollSpeedModule;
import net.aeroclient.module.chat.EmotePickerModule;
import net.aeroclient.module.chat.ChatLoggerModule;
import net.aeroclient.module.chat.QuickRepliesModule;
import net.aeroclient.module.utility.WaypointsModule;
import net.aeroclient.module.utility.NotepadModule;
import net.aeroclient.module.utility.CommandHotkeysModule;
import net.aeroclient.social.SocialModule;
import net.aeroclient.module.render.FovChangerModule;
import net.aeroclient.module.render.OverlayTweaksModule;
import net.aeroclient.module.render.TntTimerModule;
import net.aeroclient.module.render.LootBeamsModule;
import net.aeroclient.module.utility.ScreenTweaksModule;
import net.aeroclient.module.utility.NickHiderModule;
import net.aeroclient.module.utility.SmoothScrollingModule;
import net.aeroclient.module.utility.AutoReconnectModule;
import net.aeroclient.module.utility.QuickRejoinModule;
import net.aeroclient.module.utility.ServerFavoritesModule;
import net.aeroclient.module.utility.DurabilityWarningModule;
import net.aeroclient.module.utility.AfkTimerModule;
import net.aeroclient.module.utility.ParkourStopwatchModule;
import net.aeroclient.module.utility.EventCountdownModule;
import net.aeroclient.module.utility.CompactF3Module;
import net.aeroclient.module.utility.FullscreenKeyModule;
import net.aeroclient.module.utility.FriendsModule;
import net.aeroclient.module.utility.ServerNotesModule;
import net.aeroclient.module.utility.InventorySearchModule;
import net.aeroclient.module.utility.RecentServersModule;
import net.aeroclient.module.utility.BreakReminderModule;
import net.aeroclient.module.utility.WorldBackupModule;
import net.aeroclient.module.utility.SessionRecapModule;
import net.aeroclient.module.utility.ItemGuideModule;
import net.aeroclient.module.utility.BuildToolsModule;
import net.aeroclient.module.misc.PhotoModeModule;
import net.aeroclient.module.misc.MenuBackgroundModule;
import net.aeroclient.module.performance.BatterySaverModule;
import net.aeroclient.module.performance.AutoTuneModule;
import net.aeroclient.module.utility.MusicPlayerModule;
import net.aeroclient.module.utility.SoundFilterModule;
import net.aeroclient.module.utility.ScreenshotClipboardModule;
import net.aeroclient.module.utility.CopyCoordinatesModule;
import net.aeroclient.module.utility.ClockAlarmModule;
import net.aeroclient.module.utility.BetterTooltipsModule;
import net.aeroclient.module.chat.BetterChatModule;
import net.aeroclient.module.chat.ChatCopyModule;
import net.aeroclient.module.chat.ChatStackingModule;
import net.aeroclient.module.chat.ChatTimestampsModule;
import net.aeroclient.module.cosmetics.CosmeticsModule;
import net.aeroclient.module.cosmetics.HatsModule;
import net.aeroclient.module.cosmetics.WingsModule;
import net.aeroclient.module.cosmetics.AeroPlusModule;
import net.aeroclient.module.cosmetics.CompanionPetModule;
import net.aeroclient.module.cosmetics.NameColorModule;
import net.aeroclient.module.cosmetics.TrailsModule;
import net.aeroclient.module.chat.NameMentionModule;
import net.aeroclient.module.misc.NotificationsModule;
import net.aeroclient.module.chat.PasswordHiderModule;
import net.aeroclient.module.misc.ScreenshotManagerModule;
import net.aeroclient.module.misc.TestModule;
import net.aeroclient.module.performance.AnimatedTexturesModule;
import net.aeroclient.module.performance.AutoRenderDistanceModule;
import net.aeroclient.module.performance.BackgroundFpsModule;
import net.aeroclient.module.performance.ChunkBatchingModule;
import net.aeroclient.module.performance.BlockEntityDistanceModule;
import net.aeroclient.module.performance.DynamicFpsModule;
import net.aeroclient.module.performance.EntityCullingModule;
import net.aeroclient.module.performance.EntityDistanceModule;
import net.aeroclient.module.performance.FastBiomeColorsModule;
import net.aeroclient.module.performance.FastTextModule;
import net.aeroclient.module.performance.FasterChunkLoadingModule;
import net.aeroclient.module.performance.ParticleLimitModule;
import net.aeroclient.module.performance.RenderScaleModule;
import net.aeroclient.module.performance.SkyCloudsModule;
import net.aeroclient.module.performance.SmartChunkUpdatesModule;
import net.aeroclient.module.performance.SmartLeavesModule;
import net.aeroclient.module.pvp.ComboCounterModule;
import net.aeroclient.module.pvp.CrosshairModule;
import net.aeroclient.module.pvp.HitColorModule;
import net.aeroclient.module.pvp.LowFireShieldModule;
import net.aeroclient.module.pvp.HitSoundsModule;
import net.aeroclient.module.pvp.HitParticlesModule;
import net.aeroclient.module.pvp.KillEffectsModule;
import net.aeroclient.module.pvp.SwordSwingModule;
import net.aeroclient.module.pvp.AttackCooldownModule;
import net.aeroclient.module.pvp.BowChargeModule;
import net.aeroclient.module.pvp.ArrowTrailsModule;
import net.aeroclient.module.pvp.KillCounterModule;
import net.aeroclient.module.pvp.TotemPopModule;
import net.aeroclient.module.pvp.OldAnimationsModule;
import net.aeroclient.module.pvp.ToggleSprintModule;
import net.aeroclient.module.render.BlockOutlineModule;
import net.aeroclient.module.render.FullbrightModule;
import net.aeroclient.module.render.NametagsModule;
import net.aeroclient.module.render.ParticleMultiplierModule;
import net.aeroclient.module.render.TimeChangerModule;
import net.aeroclient.module.render.WeatherToggleModule;
import net.aeroclient.module.render.ZoomModule;
import net.aeroclient.module.render.MotionBlurModule;
import net.aeroclient.module.render.MenuBlurModule;
import net.aeroclient.module.render.ItemPhysicsModule;
import net.aeroclient.module.render.GlintColorModule;
import net.aeroclient.module.render.CustomSkyModule;
import net.aeroclient.module.render.CustomFogModule;
import net.aeroclient.module.render.ClearWaterModule;
import net.aeroclient.module.render.NoHurtShakeModule;
import net.aeroclient.module.render.LowHealthWarningModule;
import net.aeroclient.module.render.HandViewModule;
import net.aeroclient.module.render.HotbarStyleModule;
import net.aeroclient.module.render.DamageNumbersModule;
import net.aeroclient.module.render.HitboxColorsModule;
import net.aeroclient.module.render.ChunkBordersModule;
import net.aeroclient.module.render.ArmorHiderModule;
import net.aeroclient.module.render.HidePotionParticlesModule;
import net.aeroclient.module.render.CustomCloudsModule;
import net.aeroclient.module.render.SunMoonSizeModule;
import net.aeroclient.module.render.HideHandModule;
import net.aeroclient.module.render.RainSnowDensityModule;
import net.aeroclient.module.render.NoPumpkinOverlayModule;
import net.aeroclient.module.render.NoPortalOverlayModule;
import net.aeroclient.module.render.BetterGrassModule;
import net.aeroclient.module.render.ViewBobbingModule;
import net.aeroclient.module.render.CustomWaterColorModule;
import net.aeroclient.module.render.ColorFilterModule;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.EnumPlatformType;
import net.minecraft.client.Minecraft;

/**
 * Keeps the list of every Aero Client module, finds them by name, category or
 * type, and turns them on and off when their keys are pressed.
 */
public final class ModuleManager {

	private final List<Module> modules = new ArrayList<>();
	private final List<Module> readOnly = Collections.unmodifiableList(modules);

	/** Registers every module and starts listening for keybinds. Called once at startup. */
	public void init() {
		// The Test Module (press K) is for developers trying things out in the
		// desktop runtime. Players on the web and offline builds don't get it.
		if (EagRuntime.getPlatformType() == EnumPlatformType.DESKTOP) {
			register(new TestModule());
		}
		// HUD modules
		register(new FpsModule());
		register(new PingModule());
		register(new CoordinatesModule());
		register(new ArmorStatusModule());
		register(new PotionEffectsModule());
		register(new ClockModule());
		register(new ServerInfoModule());
		register(new PlayingStatusModule());
		register(new SpeedModule());
		register(new KeystrokesModule());
		register(new CpsModule());
		register(new HungerSaturationModule());
		register(new FoodPreviewModule());
		register(new CompassBarModule());
		register(new ScoreboardModule()); // before Item Counter, so the scoreboard keeps its usual spot
		register(new DayCounterModule());
		register(new SessionStatsModule());
		register(new ItemCounterModule());
		register(new LightLevelModule());
		register(new MemoryUsageModule());
		register(new SessionTimerModule());
		register(new ReachDisplayModule());
		register(new BossBarModule());
		register(new TabListModule());
		register(new FpsGraphModule());
		register(new PingGraphModule());
		register(new BiomeDisplayModule());
		register(new WorldTimeModule());
		register(new WeatherDisplayModule());
		register(new NetherCoordsModule());
		register(new ServerTpsModule());
		register(new HeldItemInfoModule());
		register(new PackDisplayModule());
		register(new DeathCoordinatesModule());
		register(new BreakProgressModule());
		// PvP modules (fair play: visuals and comfort only)
		register(new ToggleSprintModule());
		register(new CrosshairModule());
		register(new HitColorModule());
		register(new ComboCounterModule());
		register(new OldAnimationsModule());
		register(new LowFireShieldModule());
		register(new HitSoundsModule());
		register(new HitParticlesModule());
		register(new KillEffectsModule());
		register(new SwordSwingModule());
		register(new AttackCooldownModule());
		register(new BowChargeModule());
		register(new ArrowTrailsModule());
		register(new KillCounterModule());
		register(new TotemPopModule());
		// Render modules (how the world looks, on your screen only)
		register(new ZoomModule());
		register(new FullbrightModule());
		register(new BlockOutlineModule());
		register(new TimeChangerModule());
		register(new WeatherToggleModule());
		register(new MotionBlurModule());
		register(new MenuBlurModule());
		register(new ItemPhysicsModule());
		register(new GlintColorModule());
		register(new CustomSkyModule());
		register(new CustomFogModule());
		register(new ClearWaterModule());
		register(new NoHurtShakeModule());
		register(new LowHealthWarningModule());
		register(new HandViewModule());
		register(new HotbarStyleModule());
		register(new DamageNumbersModule());
		register(new HitboxColorsModule());
		register(new ChunkBordersModule());
		register(new ArmorHiderModule());
		register(new HidePotionParticlesModule());
		register(new CustomCloudsModule());
		register(new SunMoonSizeModule());
		register(new HideHandModule());
		register(new RainSnowDensityModule());
		register(new NoPumpkinOverlayModule());
		register(new NoPortalOverlayModule());
		register(new BetterGrassModule());
		register(new ViewBobbingModule());
		register(new CustomWaterColorModule());
		register(new ColorFilterModule());
		register(new ParticleMultiplierModule());
		register(new NametagsModule());
		// Performance modules (the ones with no visible change are on by default; the Low-end
		// preset in Aero Settings turns on the rest)
		register(new RenderScaleModule());
		register(new net.aeroclient.module.performance.AutoSmoothModule());
		register(new net.aeroclient.vr.VRModule());
		register(new net.aeroclient.sound.SoundPhysicsModule());
		register(new net.aeroclient.sound.AmbienceModule());
		register(new net.aeroclient.module.utility.ItemListModule());
		register(new EntityCullingModule());
		register(new EntityDistanceModule());
		register(new BlockEntityDistanceModule());
		register(new FastBiomeColorsModule());
		register(new FasterChunkLoadingModule());
		register(new ChunkBatchingModule());
		register(new SmartChunkUpdatesModule());
		register(new SmartLeavesModule());
		register(new ParticleLimitModule());
		register(new AnimatedTexturesModule());
		register(new SkyCloudsModule());
		register(new FastTextModule());
		register(new DynamicFpsModule());
		register(new BackgroundFpsModule());
		register(new AutoRenderDistanceModule());
		// Misc modules (chat and screenshots)
		register(new ChatTimestampsModule());
		register(new net.aeroclient.module.chat.ServerPopupsModule());
		register(new net.aeroclient.buildplan.BuildPlansModule());
		register(new NameMentionModule());
		register(new ChatStackingModule());
		register(new ChatCopyModule());
		register(new PasswordHiderModule());
		register(new BetterChatModule());
		register(new AutoGGModule());
		register(new JoinLeaveFilterModule());
		register(new SpamFilterModule());
		register(new ChatFilterModule());
		register(new ChatColorsModule());
		register(new ClickableCoordinatesModule());
		register(new PrivateMessageAlertsModule());
		register(new ChatSearchModule());
		register(new ChatHeadsModule());
		register(new ChatStyleModule());
		register(new ChatSizeModule());
		register(new ChatScrollSpeedModule());
		register(new EmotePickerModule());
		register(new ChatLoggerModule());
		register(new QuickRepliesModule());
		register(new WaypointsModule());
		register(new NotepadModule());
		register(new CommandHotkeysModule());
		register(new AutoReconnectModule());
		register(new QuickRejoinModule());
		register(new ServerFavoritesModule());
		register(new DurabilityWarningModule());
		register(new AfkTimerModule());
		register(new ParkourStopwatchModule());
		register(new EventCountdownModule());
		register(new CompactF3Module());
		register(new FullscreenKeyModule());
		register(new FriendsModule());
		register(new ServerNotesModule());
		register(new InventorySearchModule());
		register(new RecentServersModule());
		register(new BreakReminderModule());
		register(new MusicPlayerModule());
		register(new SoundFilterModule());
		register(new ScreenshotClipboardModule());
		register(new CopyCoordinatesModule());
		register(new ClockAlarmModule());
		register(new BetterTooltipsModule());
		register(new ScreenshotManagerModule());
		register(new CosmeticsModule());
		register(new HatsModule());
		register(new WingsModule());
		register(new AeroPlusModule());
		register(new CompanionPetModule());
		register(new NameColorModule());
		register(new TrailsModule());
		register(new NotificationsModule());
		// Step 36: more mods
		register(new FovChangerModule());
		register(new OverlayTweaksModule());
		register(new ScreenTweaksModule());
		register(new NickHiderModule());
		register(new TntTimerModule());
		register(new LootBeamsModule());
		register(new SmoothScrollingModule());
		register(new SocialModule()); // Step 38: Aero Social
		register(new WorldBackupModule()); // 3.3.0: world backups
		register(new BatterySaverModule()); // 3.3.0: fewer frames on battery
		register(new AutoTuneModule()); // 3.3.0: settings that fit this computer
		register(new SessionRecapModule()); // 3.4.0: what you did, when you leave
		register(new MenuBackgroundModule()); // 3.4.0: your world behind the menus
		register(new ItemGuideModule()); // 3.6.0: how to make any item
		register(new BuildToolsModule()); // 3.6.0: fill, copy, paste and mirror in your own worlds
		register(new PhotoModeModule()); // 3.7.0: a camera around you for photos
		register(new net.aeroclient.challenges.SeasonalEventsModule()); // 3.7.0: events with free hats
		register(new net.aeroclient.challenges.ChallengeTrackerModule()); // 3.7.0: today's challenges on screen
		register(new net.aeroclient.access.AccessibilityModule()); // 3.7.0: easy-read, bigger text, contrast, read aloud
		register(new net.aeroclient.input.ControllerModule()); // 3.7.0: play with a controller
		register(new net.aeroclient.input.TouchControlsModule()); // 4.0.0: phones and tablets
		register(new net.aeroclient.emote.EmotesModule()); // 4.1.0: the emote wheel
		register(new net.aeroclient.replay.ReplayModule()); // 3.8.0: Instant Replay and recordings

		AeroClient.EVENTS.subscribe(KeyEvent.class, this::onKey);
		AeroClient.LOGGER.info("Registered " + modules.size() + " module(s)");
	}

	public void register(Module module) {
		for (Module m : modules) {
			if (m.getName().equalsIgnoreCase(module.getName())) {
				throw new IllegalArgumentException("Two modules are named " + module.getName());
			}
		}
		modules.add(module);
	}

	/** Every module (this list can't be changed). */
	public List<Module> getModules() {
		return readOnly;
	}

	/** Every module in a category. {@link Category#ALL} gives every module, FAVORITES the starred ones. */
	public List<Module> getModules(Category category) {
		if (category == Category.FAVORITES) {
			List<Module> starred = new ArrayList<>();
			for (Module m : modules) {
				if (Favorites.has(m)) {
					starred.add(m);
				}
			}
			return starred;
		}
		if (category.isView()) {
			return readOnly;
		}
		List<Module> result = new ArrayList<>();
		for (Module m : modules) {
			if (m.getCategory() == category) {
				result.add(m);
			}
		}
		return result;
	}

	/** Finds a module by name, ignoring upper/lower case. Returns null if there isn't one. */
	public Module getModule(String name) {
		for (Module m : modules) {
			if (m.getName().equalsIgnoreCase(name)) {
				return m;
			}
		}
		for (Module m : modules) { // a name from before a module was renamed (like "Toggle Sprint")
			for (String old : m.getOldNames()) {
				if (old.equalsIgnoreCase(name)) {
					return m;
				}
			}
		}
		return null;
	}

	/** Finds a module by its class, e.g. {@code getModule(TestModule.class)}. */
	@SuppressWarnings("unchecked")
	public <T extends Module> T getModule(Class<T> type) {
		for (Module m : modules) {
			if (m.getClass() == type) {
				return (T) m;
			}
		}
		return null;
	}

	/** Toggles every module whose key was just pressed (only while playing, not in menus). */
	private void onKey(KeyEvent event) {
		if (!event.isPressed() || event.isRepeat() || event.getKey() == 0
				|| Minecraft.getMinecraft().currentScreen != null) {
			return;
		}
		for (Module m : modules) {
			if (m.getKeybind() == event.getKey()) {
				m.toggle();
				net.aeroclient.toast.Toasts.moduleToggled(m);
			}
		}
	}
}
