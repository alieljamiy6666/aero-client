package net.minecraft.client.audio;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;

public class MusicTicker implements ITickable {
	private final EaglercraftRandom rand = new EaglercraftRandom();
	private final Minecraft mc;
	private ISound currentMusic;
	private int timeUntilNextMusic = 100;

	public MusicTicker(Minecraft mcIn) {
		this.mc = mcIn;
	}

	/**
	 * Like the old updateEntity(), except more generic.
	 */
	public void update() {
		MusicTicker.MusicType musicticker$musictype = this.mc.getAmbientMusicType();

		if (this.currentMusic != null) {
			// Aero Client (Minecraft 1.20): most music plays to its end when you go somewhere else
			boolean replace = musicticker$musictype.replaceCurrentMusic
					&& !(musicticker$musictype == MusicType.GAME && this.mc.player != null
							&& this.mc.player.world.provider instanceof net.minecraft.world.WorldProviderHell);

			if (replace && musicticker$musictype.getMusicLocation() != null
					&& !musicticker$musictype.getMusicLocation().getSoundName().equals(this.currentMusic.getSoundLocation())) {
				this.mc.getSoundHandler().stopSound(this.currentMusic);
				this.timeUntilNextMusic = MathHelper.getInt(this.rand, 0, musicticker$musictype.getMinDelay() / 2);
			}

			if (!this.mc.getSoundHandler().isSoundPlaying(this.currentMusic)) {
				this.currentMusic = null;
				this.timeUntilNextMusic = Math.min(MathHelper.getInt(this.rand, musicticker$musictype.getMinDelay(),
						musicticker$musictype.getMaxDelay()), this.timeUntilNextMusic);
				this.aeroPlayingType = null;
			}
		}

		this.timeUntilNextMusic = Math.min(this.timeUntilNextMusic, musicticker$musictype.getMaxDelay());

		if (this.currentMusic == null && this.timeUntilNextMusic-- <= 0) {
			this.playMusic(musicticker$musictype);
		}
	}

	/**
	 * Plays a music track for the maximum allowable period of time
	 */
	public void playMusic(MusicTicker.MusicType requestedMusicType) {
		if (requestedMusicType.getMusicLocation() == null) {
			// Aero Client (Minecraft 1.20): a place with no music (the warped forest's music event is empty)
			this.timeUntilNextMusic = MathHelper.getInt(this.rand, requestedMusicType.getMinDelay(),
					requestedMusicType.getMaxDelay());
			return;
		}

		this.aeroPlayingType = requestedMusicType;
		this.currentMusic = PositionedSoundRecord.getMusicRecord(requestedMusicType.getMusicLocation());
		this.mc.getSoundHandler().playSound(this.currentMusic);
		this.timeUntilNextMusic = Integer.MAX_VALUE;
	}

	/** Aero Client: what is playing now (for the tests). */
	public MusicTicker.MusicType aeroPlayingType;

	public ISound aeroCurrentMusic() {
		return this.currentMusic;
	}

	public static enum MusicType {
		// (Aero Client: the last argument: whether it stops other music, like 1.20's replaceCurrentMusic)
		// (batch 18: the game and creative music wait like 1.20's and let a song end when you go somewhere else)
		MENU(SoundEvents.MUSIC_MENU, 20, 600, true), GAME(SoundEvents.MUSIC_GAME, 12000, 24000, false),
		CREATIVE(SoundEvents.MUSIC_CREATIVE, 12000, 24000, false), CREDITS(SoundEvents.MUSIC_CREDITS, 0, 0, true),
		NETHER(SoundEvents.MUSIC_NETHER, 1200, 3600, true), END_BOSS(SoundEvents.MUSIC_DRAGON, 0, 0, true),
		END(SoundEvents.MUSIC_END, 6000, 24000, true),
		// Aero Client (Minecraft 1.20): the Nether biomes' music. In 1.20 the warped forest's music event
		// ("music.nether.warped_forest") has no sounds, so it plays nothing (music already playing goes on)
		NETHER_WASTES(net.minecraft.init.AeroSounds.NETHER_MUSIC[0], 12000, 24000, false),
		WARPED_FOREST(null, 12000, 24000, false),
		SOUL_SAND_VALLEY(net.minecraft.init.AeroSounds.NETHER_MUSIC[1], 12000, 24000, false),
		CRIMSON_FOREST(net.minecraft.init.AeroSounds.NETHER_MUSIC[2], 12000, 24000, false),
		BASALT_DELTAS(net.minecraft.init.AeroSounds.NETHER_MUSIC[4], 12000, 24000, false),
		// Aero Client (Minecraft 1.20 batch 18): underwater music (in oceans and rivers) and the overworld biomes'
		// music (1.18-1.20's songs with some of the old ones)
		UNDER_WATER(net.minecraft.init.AeroSounds.UNDER_WATER_MUSIC, 12000, 24000, false),
		OW_BADLANDS(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[0], 12000, 24000, false),
		OW_BAMBOO_JUNGLE(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[1], 12000, 24000, false),
		OW_CHERRY_GROVE(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[2], 12000, 24000, false),
		OW_DEEP_DARK(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[3], 12000, 24000, false),
		OW_DESERT(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[4], 12000, 24000, false),
		OW_DRIPSTONE_CAVES(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[5], 12000, 24000, false),
		OW_FLOWER_FOREST(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[6], 12000, 24000, false),
		OW_FOREST(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[7], 12000, 24000, false),
		OW_FROZEN_PEAKS(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[8], 12000, 24000, false),
		OW_GROVE(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[9], 12000, 24000, false),
		OW_JAGGED_PEAKS(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[10], 12000, 24000, false),
		OW_JUNGLE(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[11], 12000, 24000, false),
		OW_LUSH_CAVES(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[12], 12000, 24000, false),
		OW_MEADOW(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[13], 12000, 24000, false),
		OW_OLD_GROWTH_TAIGA(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[14], 12000, 24000, false),
		OW_SNOWY_SLOPES(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[15], 12000, 24000, false),
		OW_SPARSE_JUNGLE(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[16], 12000, 24000, false),
		OW_STONY_PEAKS(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[17], 12000, 24000, false),
		OW_SWAMP(net.minecraft.init.AeroSounds.OVERWORLD_MUSIC[18], 12000, 24000, false);

		/** This game's biomes (1.12's names) whose 1.20 biome has its own music, and that music. */
		private static final String[][] BIOME_MUSIC = { { "badlands", "mesa", "mesa_rock", "mesa_clear_rock", "mutated_mesa",
				"mutated_mesa_rock", "mutated_mesa_clear_rock" }, { "bamboo_jungle", "bamboo_jungle", "bamboo_jungle_hills" },
				{ "cherry_grove", "cherry_grove" }, { "deep_dark", "deep_dark" }, { "desert", "desert", "desert_hills", "mutated_desert" },
				{ "dripstone_caves", "dripstone_caves" }, { "flower_forest", "mutated_forest" },
				{ "forest", "forest", "forest_hills", "birch_forest", "birch_forest_hills", "mutated_birch_forest", "mutated_birch_forest_hills",
						"roofed_forest", "mutated_roofed_forest" },
				{ "frozen_peaks", "frozen_peaks" }, { "grove", "grove" }, { "jagged_peaks", "jagged_peaks" },
				{ "jungle", "jungle", "jungle_hills", "mutated_jungle" }, { "lush_caves", "lush_caves" }, { "meadow", "meadow" },
				{ "old_growth_taiga", "redwood_taiga", "redwood_taiga_hills", "mutated_redwood_taiga", "mutated_redwood_taiga_hills" },
				{ "snowy_slopes", "snowy_slopes" }, { "sparse_jungle", "jungle_edge", "mutated_jungle_edge" }, { "stony_peaks", "stony_peaks" },
				{ "swamp", "swampland", "mutated_swampland", "mangrove_swamp" } };
		private static java.util.Map<net.minecraft.world.biome.Biome, MusicType> byBiome;
		private static java.util.Set<net.minecraft.world.biome.Biome> underwater;

		/** An overworld biome's own music (1.20's), or GAME. */
		public static MusicType overworld(net.minecraft.world.biome.Biome b) {
			if (byBiome == null) {
				java.util.Map<net.minecraft.world.biome.Biome, MusicType> m = new java.util.HashMap<net.minecraft.world.biome.Biome, MusicType>();

				for (String[] row : BIOME_MUSIC) {
					MusicType t = valueOf("OW_" + row[0].toUpperCase());

					for (int i = 1; i < row.length; ++i) {
						net.minecraft.world.biome.Biome x = net.minecraft.world.biome.Biome.REGISTRY
								.getObject(new net.minecraft.util.ResourceLocation(row[i]));

						if (x != null) {
							m.put(x, t);
						}
					}
				}

				byBiome = m;
			}

			MusicType t = byBiome.get(b);
			return t != null ? t : GAME;
		}

		/** Whether 1.20 plays the underwater music in this biome (#minecraft:plays_underwater_music: oceans, rivers). */
		public static boolean playsUnderwaterMusic(net.minecraft.world.biome.Biome b) {
			if (underwater == null) {
				java.util.Set<net.minecraft.world.biome.Biome> s = new java.util.HashSet<net.minecraft.world.biome.Biome>();
				java.util.List<String> tag = net.minecraft.command.AeroCommandSyntax.biomeTag("minecraft:plays_underwater_music");

				for (String n : tag == null ? java.util.Collections.<String>emptyList() : tag) {
					net.minecraft.world.biome.Biome x = net.minecraft.command.AeroCommandSyntax.biome(n);

					if (x != null) {
						s.add(x);
					}
				}

				underwater = s;
			}

			return underwater.contains(b);
		}

		private final SoundEvent musicLocation;
		private final int minDelay;
		private final int maxDelay;
		/** 1.20: whether coming here stops music that is still playing. */
		public final boolean replaceCurrentMusic;

		private MusicType(SoundEvent musicLocationIn, int minDelayIn, int maxDelayIn, boolean replace) {
			this.musicLocation = musicLocationIn;
			this.minDelay = minDelayIn;
			this.maxDelay = maxDelayIn;
			this.replaceCurrentMusic = replace;
		}

		/** The music of a Nether biome (1.20). */
		public static MusicType nether(net.minecraft.world.biome.BiomeNether120.Kind kind) {
			switch (kind) {
			case SOUL_SAND_VALLEY:
				return SOUL_SAND_VALLEY;
			case CRIMSON_FOREST:
				return CRIMSON_FOREST;
			case WARPED_FOREST:
				return WARPED_FOREST;
			case BASALT_DELTAS:
				return BASALT_DELTAS;
			default:
				return NETHER_WASTES;
			}
		}

		public SoundEvent getMusicLocation() {
			return this.musicLocation;
		}

		public int getMinDelay() {
			return this.minDelay;
		}

		public int getMaxDelay() {
			return this.maxDelay;
		}
	}
}
