package net.aeroclient.sound;

import java.util.Random;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.internal.PlatformAudio;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Ambience (our own version of the Dynamic Surroundings idea): birds sing in the trees during the day, crickets chirp
 * on warm nights, the wind blows up high, in snowy places and in storms, and waves wash near the sea. It only adds
 * sounds around you (the Ambient/Environment volume slider controls them too).
 */
public class AmbienceModule extends Module {

	private final NumberSetting volume = add(new NumberSetting("Volume (%)", "How loud the ambience is.", 60, 0, 150, 10));
	private final BooleanSetting birds = add(new BooleanSetting("Birds", "Birds in the trees during the day.", true));
	private final BooleanSetting crickets = add(new BooleanSetting("Crickets", "Crickets on warm nights.", true));
	private final BooleanSetting wind = add(new BooleanSetting("Wind", "Wind up high, in snowy places and in storms.", true));
	private final BooleanSetting waves = add(new BooleanSetting("Waves", "Waves near the sea.", true));

	private final Random random = new Random();
	private int ticks, leaves, water;
	private WindSound windSound;
	private float windWant;

	public AmbienceModule() {
		super("Ambience", "Birds by day, crickets at night, wind up high and waves by the sea.", Category.RENDER, 0);
		enabledByDefault();
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onDisable() {
		if (this.windSound != null) {
			this.windSound.stop();
			this.windSound = null;
		}
	}

	private float vol() {
		return this.volume.getFloat() / 100.0F;
	}

	private void tick() {
		Minecraft mc = this.mc;
		EntityPlayerSP p = mc.player;
		World w = mc.world;
		if (p == null || w == null || mc.isGamePaused()) {
			this.windWant = 0.0F;
			return;
		}
		ticks++;
		BlockPos at = new BlockPos(p.posX, p.posY + p.getEyeHeight(), p.posZ);
		if (ticks % 40 == 0) {
			count(w, at);
		}
		boolean outside = w.canSeeSky(at) || (w.canSeeSky(at.up(3)) && p.posY > 50);
		long time = w.getWorldTime() % 24000L;
		boolean day = time < 12300L || time > 23600L;
		boolean rain = w.isRaining();
		Biome biome = w.getBiome(at);
		float temp = biome.getFloatTemperature(at);
		float v = vol();

		if (this.birds.get() && day && !rain && outside && this.leaves >= 3 && random.nextInt(70) == 0) {
			double a = random.nextDouble() * Math.PI * 2, d = 6 + random.nextDouble() * 10;
			play(mc, SoundEvents.ENTITY_PARROT_AMBIENT, p.posX + Math.cos(a) * d, p.posY + 3 + random.nextDouble() * 6,
					p.posZ + Math.sin(a) * d, 0.12F * v, 1.35F + random.nextFloat() * 0.5F);
		}
		if (this.crickets.get() && !day && !rain && outside && temp > 0.3F && random.nextInt(35) == 0) {
			PlatformAudio.aeroCricket(0.5F * v * Math.min(1.0F, mc.gameSettings.getSoundLevel(SoundCategory.AMBIENT)
					* mc.gameSettings.getSoundLevel(SoundCategory.MASTER)), random.nextFloat() * 1.6F - 0.8F);
		}
		if (this.waves.get() && outside && this.water >= 12 && random.nextInt(90) == 0) {
			double a = random.nextDouble() * Math.PI * 2, d = 5 + random.nextDouble() * 8;
			play(mc, SoundEvents.BLOCK_WATER_AMBIENT, p.posX + Math.cos(a) * d, p.posY, p.posZ + Math.sin(a) * d,
					0.7F * v, 0.5F + random.nextFloat() * 0.25F);
		}
		// the wind: stronger up high, in snowy places and in storms (only outside)
		float want = 0.0F;
		if (this.wind.get() && outside) {
			want = MathHelper.clamp((float) (p.posY - 95.0D) / 70.0F, 0.0F, 1.0F);
			if (temp < 0.15F) {
				want += 0.25F;
			}
			if (rain) {
				want += w.isThundering() ? 0.45F : 0.2F;
			}
			want = Math.min(1.0F, want);
		}
		this.windWant = want * v;
		if (this.windWant > 0.03F && (this.windSound == null || this.windSound.isDonePlaying())) {
			this.windSound = new WindSound(this);
			mc.getSoundHandler().playSound(this.windSound);
		}
	}

	/** Self-test: how strong the wind wants to be, and whether its sound is playing. */
	public float testWind() {
		return this.windSound != null && !this.windSound.isDonePlaying() ? this.windWant : -this.windWant;
	}

	/** Leaves and water around you (a quick look at a few spots). */
	private void count(World w, BlockPos at) {
		int l = 0, wa = 0;
		for (int i = 0; i < 48; i++) {
			BlockPos p = at.add(random.nextInt(25) - 12, random.nextInt(13) - 4, random.nextInt(25) - 12);
			Material m = w.getBlockState(p).getMaterial();
			if (m == Material.LEAVES) {
				l++;
			} else if (m == Material.WATER) {
				wa++;
			}
		}
		this.leaves = l;
		this.water = wa;
	}

	private static void play(Minecraft mc, net.minecraft.util.SoundEvent sound, double x, double y, double z, float volume, float pitch) {
		if (volume > 0.001F) {
			mc.getSoundHandler().playSound(new PositionedSoundRecord(sound, SoundCategory.AMBIENT, volume, pitch,
					(float) x, (float) y, (float) z));
		}
	}

	/** The wind: a low, long sound that follows you and fades in and out. */
	private static final class WindSound extends MovingSound {
		private final AmbienceModule owner;

		WindSound(AmbienceModule owner) {
			super(SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.AMBIENT);
			this.owner = owner;
			this.repeat = true;
			this.repeatDelay = 0;
			this.volume = 0.01F;
			this.pitch = 0.55F;
			this.attenuationType = AttenuationType.NONE;
		}

		void stop() {
			this.donePlaying = true;
		}

		@Override
		public void update() {
			EntityPlayerSP p = Minecraft.getMinecraft().player;
			if (p == null || !this.owner.isEnabled()) {
				this.donePlaying = true;
				return;
			}
			this.xPosF = (float) p.posX;
			this.yPosF = (float) p.posY;
			this.zPosF = (float) p.posZ;
			this.volume += (this.owner.windWant * 0.35F - this.volume) * 0.05F;
			if (this.owner.windWant < 0.02F && this.volume < 0.01F) {
				this.donePlaying = true;
			}
		}
	}
}
