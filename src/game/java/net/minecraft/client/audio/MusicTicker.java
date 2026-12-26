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
		MENU(SoundEvents.MUSIC_MENU, 20, 600, true), GAME(SoundEvents.MUSIC_GAME, 12000, 24000, true),
		CREATIVE(SoundEvents.MUSIC_CREATIVE, 1200, 3600, true), CREDITS(SoundEvents.MUSIC_CREDITS, 0, 0, true),
		NETHER(SoundEvents.MUSIC_NETHER, 1200, 3600, true), END_BOSS(SoundEvents.MUSIC_DRAGON, 0, 0, true),
		END(SoundEvents.MUSIC_END, 6000, 24000, true),
		// Aero Client (Minecraft 1.20): the Nether biomes' music. In 1.20 the warped forest's music event
		// ("music.nether.warped_forest") has no sounds, so it plays nothing (music already playing goes on)
		NETHER_WASTES(net.minecraft.init.AeroSounds.NETHER_MUSIC[0], 12000, 24000, false),
		WARPED_FOREST(null, 12000, 24000, false),
		SOUL_SAND_VALLEY(net.minecraft.init.AeroSounds.NETHER_MUSIC[1], 12000, 24000, false),
		CRIMSON_FOREST(net.minecraft.init.AeroSounds.NETHER_MUSIC[2], 12000, 24000, false),
		BASALT_DELTAS(net.minecraft.init.AeroSounds.NETHER_MUSIC[4], 12000, 24000, false);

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
