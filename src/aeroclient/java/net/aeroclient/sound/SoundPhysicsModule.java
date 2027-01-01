package net.aeroclient.sound;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.internal.IAudioHandle;
import net.lax1dude.eaglercraft.internal.PlatformAudio;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Sound Physics (our own version of the idea): caves and rooms echo (more in big caves, none under open sky),
 * sounds behind blocks are muffled (wool muffles more, glass less), and everything sounds muffled underwater. It
 * looks at the blocks around you a few times a second. Web version (the desktop test version plays normally).
 */
public class SoundPhysicsModule extends Module {

	private static SoundPhysicsModule instance;

	private final NumberSetting echo = add(new NumberSetting("Echo (%)",
			"How much caves and rooms echo.", 100, 0, 200, 10));
	private final BooleanSetting muffle = add(new BooleanSetting("Muffle Through Walls",
			"Sounds behind blocks sound muffled.", true));
	private final BooleanSetting underwater = add(new BooleanSetting("Muffle Underwater",
			"Everything sounds muffled with your head underwater.", true));

	private int ticks;
	private static boolean headInWater;

	// 26 directions around you (the faces, edges and corners of a cube)
	private static final double[][] DIRECTIONS = new double[26][];
	static {
		int n = 0;
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if (x != 0 || y != 0 || z != 0) {
						double len = Math.sqrt(x * x + y * y + z * z);
						DIRECTIONS[n++] = new double[] { x / len, y / len, z / len };
					}
				}
			}
		}
	}

	public SoundPhysicsModule() {
		super("Sound Physics", "Caves echo, sounds behind walls are muffled, and underwater sounds muffled.",
				Category.RENDER, 0);
		instance = this;
		enabledByDefault();
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onEnable() {
		PlatformAudio.aeroSetSoundPhysics(true);
	}

	@Override
	protected void onDisable() {
		PlatformAudio.aeroSetSoundPhysics(false);
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	private void tick() {
		if (++ticks % 10 != 0) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			PlatformAudio.aeroSetRoom(0.0F);
			return;
		}
		PlatformAudio.aeroSetSoundPhysics(true); // (the sound system may have started after this was turned on)
		headInWater = this.underwater.get() && mc.player.isInsideOfMaterial(Material.WATER);
		PlatformAudio.aeroSetRoom(room(mc) * this.echo.getFloat() / 100.0F);
	}

	/** How much echo where you are: how closed in you are, how big the space is, and whether the sky is open. */
	private static float room(Minecraft mc) {
		Vec3d eye = mc.player.getPositionEyes(1.0F);
		int hits = 0;
		double total = 0;
		for (double[] d : DIRECTIONS) {
			for (double t = 0.75D; t <= 20.0D; t += 0.75D) {
				BlockPos p = new BlockPos(eye.xCoord + d[0] * t, eye.yCoord + d[1] * t, eye.zCoord + d[2] * t);
				if (solid(mc.world.getBlockState(p))) {
					hits++;
					total += t;
					break;
				}
			}
		}
		if (hits == 0) {
			return 0.0F;
		}
		float closed = hits / 26.0F;
		float size = (float) MathHelper.clamp(total / hits / 12.0D, 0.25D, 1.0D);
		boolean sky = mc.world.canSeeSky(new BlockPos(eye.xCoord, eye.yCoord, eye.zCoord));
		return (float) Math.pow(closed, 1.5D) * size * (sky ? 0.2F : 1.0F) * 0.6F;
	}

	/** Self-test: how muffled a sound at (x, y, z) would be, and how much echo there is where you are. */
	public static float testOcclusion(float x, float y, float z) {
		return occlusion(Minecraft.getMinecraft(), x, y, z);
	}

	public static float testRoom() {
		return room(Minecraft.getMinecraft());
	}

	private static boolean solid(IBlockState st) {
		Material m = st.getMaterial();
		return m.isSolid() && m.blocksMovement() && st.isFullCube();
	}

	/** A sound started (at x, y, z): how muffled it is. */
	public static void played(IAudioHandle handle, float x, float y, float z) {
		if (!on() || handle == null) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			return;
		}
		float amount = instance.muffle.get() ? occlusion(mc, x, y, z) : 0.0F;
		if (headInWater) {
			amount = Math.max(amount, 0.75F);
		}
		PlatformAudio.aeroSetOcclusion(handle, amount);
	}

	/** Blocks between your ears and the sound (the sound's own block and yours don't count). */
	private static float occlusion(Minecraft mc, float x, float y, float z) {
		Vec3d eye = mc.player.getPositionEyes(1.0F);
		double dx = x - eye.xCoord, dy = y - eye.yCoord, dz = z - eye.zCoord;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (dist < 1.0D || dist > 48.0D) {
			return 0.0F;
		}
		double sum = 0;
		BlockPos last = null;
		BlockPos own = new BlockPos(eye.xCoord, eye.yCoord, eye.zCoord), source = new BlockPos(x, y, z);
		for (double t = 0.3D; t < dist - 0.6D; t += 0.25D) {
			BlockPos p = new BlockPos(eye.xCoord + dx / dist * t, eye.yCoord + dy / dist * t, eye.zCoord + dz / dist * t);
			if (p.equals(last) || p.equals(own) || p.equals(source)) {
				continue;
			}
			last = p;
			IBlockState st = mc.world.getBlockState(p);
			Material m = st.getMaterial();
			if (m == Material.CLOTH || m == Material.CARPET) {
				sum += 1.6D;
			} else if (m == Material.GLASS || m == Material.ICE) {
				sum += 0.3D;
			} else if (solid(st)) {
				sum += 1.0D;
			}
			if (sum > 6.0D) {
				break;
			}
		}
		return (float) (1.0D - Math.exp(-0.55D * sum));
	}
}
