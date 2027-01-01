package net.minecraft.client.audio;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.biome.BiomeNether120;

/**
 * Aero Client (Minecraft 1.20): the sounds of the Nether biomes (1.20's
 * BiomeAmbientSoundsHandler). Each biome has a loop that fades in when you
 * enter it and out when you leave, a "mood" sound that comes now and then
 * from dark places around you, and rare extra sounds.
 */
public class AeroBiomeAmbience {
	/** 1.20's biome settings: mood every 6000 ticks of darkness, 8 blocks around, 2 blocks further. */
	private static final int MOOD_TICK_DELAY = 6000;
	private static final int MOOD_SEARCH = 8;
	private static final double MOOD_OFFSET = 2.0D;
	private static final double ADDITIONS_CHANCE = 0.0111D;

	private final Minecraft mc;
	private final EaglercraftRandom rand = new EaglercraftRandom();
	private final Map<BiomeNether120.Kind, Loop> loops = new LinkedHashMap<BiomeNether120.Kind, Loop>();
	private BiomeNether120.Kind previous;
	private float moodiness;

	public AeroBiomeAmbience(Minecraft mc) {
		this.mc = mc;
	}

	/** The loop playing (fading in) now, for the tests. */
	public BiomeNether120.Kind current() {
		return this.previous;
	}

	/** Whether the biome's loop is playing (for the tests). */
	public boolean isLoopPlaying(BiomeNether120.Kind kind) {
		Loop l = this.loops.get(kind);
		return l != null && !l.isDonePlaying() && this.mc.getSoundHandler().isSoundPlaying(l);
	}

	public void tick(EntityPlayerSP player) {
		for (Iterator<Loop> it = this.loops.values().iterator(); it.hasNext();) {
			if (it.next().isDonePlaying()) {
				it.remove();
			}
		}

		World world = player.world;
		BiomeNether120.Kind kind = world.provider instanceof WorldProviderHell
				? BiomeNether120.kindOf(world.getBiome(new BlockPos(player)))
				: null;

		if (kind != this.previous) {
			this.previous = kind;

			for (Loop l : this.loops.values()) {
				l.fadeOut();
			}

			if (kind != null) {
				Loop loop = this.loops.get(kind);

				if (loop == null || !this.mc.getSoundHandler().isSoundPlaying(loop)) {
					loop = new Loop(AeroSounds.NETHER_LOOP[kind.ordinal()]);
					this.loops.put(kind, loop);
					this.mc.getSoundHandler().playSound(loop);
				}

				loop.fadeIn();
			}
		}

		if (kind == null) {
			return;
		}

		if (this.rand.nextDouble() < ADDITIONS_CHANCE) {
			this.mc.getSoundHandler().playSound(new PositionedSoundRecord(
					AeroSounds.NETHER_ADDITIONS[kind.ordinal()].getSoundName(), SoundCategory.AMBIENT, 1.0F, 1.0F,
					false, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F));
		}

		int n = MOOD_SEARCH * 2 + 1;
		double eyeY = player.posY + (double) player.getEyeHeight();
		BlockPos p = new BlockPos(player.posX + (double) this.rand.nextInt(n) - (double) MOOD_SEARCH,
				eyeY + (double) this.rand.nextInt(n) - (double) MOOD_SEARCH,
				player.posZ + (double) this.rand.nextInt(n) - (double) MOOD_SEARCH);
		int sky = world.getLightFor(EnumSkyBlock.SKY, p);

		if (sky > 0) {
			this.moodiness -= (float) sky / 15.0F * 0.001F;
		} else {
			this.moodiness -= (float) (world.getLightFor(EnumSkyBlock.BLOCK, p) - 1) / (float) MOOD_TICK_DELAY;
		}

		if (this.moodiness >= 1.0F) {
			double x = (double) p.getX() + 0.5D, y = (double) p.getY() + 0.5D, z = (double) p.getZ() + 0.5D;
			double dx = x - player.posX, dy = y - eyeY, dz = z - player.posZ;
			double d = Math.max(0.01D, (double) MathHelper.sqrt(dx * dx + dy * dy + dz * dz));
			double r = d + MOOD_OFFSET;
			this.mc.getSoundHandler().playSound(new PositionedSoundRecord(AeroSounds.NETHER_MOOD[kind.ordinal()],
					SoundCategory.AMBIENT, 1.0F, 1.0F, (float) (player.posX + dx / d * r),
					(float) (eyeY + dy / d * r), (float) (player.posZ + dz / d * r)));
			this.moodiness = 0.0F;
		} else {
			this.moodiness = Math.max(this.moodiness, 0.0F);
		}
	}

	/** Leaving the world: the loops stop. */
	public void reset() {
		for (Loop l : this.loops.values()) {
			this.mc.getSoundHandler().stopSound(l);
		}

		this.loops.clear();
		this.previous = null;
		this.moodiness = 0.0F;
	}

	/** 1.20's LoopSoundInstance: a looping, non-positional sound that fades over 2 seconds. */
	public static class Loop extends MovingSound {
		private int fadeDirection;
		private int fade;

		public Loop(SoundEvent event) {
			super(event, SoundCategory.AMBIENT);
			this.repeat = true;
			this.repeatDelay = 0;
			this.volume = 0.0001F;
			this.attenuationType = ISound.AttenuationType.NONE;
		}

		public void update() {
			if (this.fade < 0) {
				this.donePlaying = true;
			}

			this.fade += this.fadeDirection;
			this.volume = Math.max(0.0001F, MathHelper.clamp((float) this.fade / 40.0F, 0.0F, 1.0F));
		}

		public void fadeOut() {
			this.fade = Math.min(this.fade, 40);
			this.fadeDirection = -1;
		}

		public void fadeIn() {
			this.fade = Math.max(0, this.fade);
			this.fadeDirection = 1;
		}
	}
}
