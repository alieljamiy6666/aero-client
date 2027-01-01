package net.minecraft.tileentity;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.BlockSculkShrieker;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.monster.EntityWarden;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.AeroVibrations;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sculk shrieker's listening and warnings.
 * <p>
 * Each player has a warning level (0 to 4, see
 * {@link EntityPlayer#aeroWardenWarning}). A shrieker that can summon only
 * shrieks when it can warn: no warden within 48 blocks and no player within 16
 * shrieked at in the last 10 seconds. The warning level goes up by one for all
 * the players within 16 blocks (to the highest of theirs plus one). When the
 * shriek ends the players within 40 blocks get Darkness, and a warden answers:
 * from afar for levels 1 to 3, and at level 4 one digs its way out nearby.
 */
public class TileEntitySculkShrieker extends TileEntity implements ITickable, AeroVibrations.Listener {
	public static final int RANGE = 8;
	public int warningLevel;
	private AeroVibrations.Travelling travelling;

	public void update() {
		if (this.world != null && !this.world.isRemote) {
			this.travelling = AeroVibrations.tick(this.world, this, this.travelling);
		}
	}

	public Vec3d aeroListenPos() {
		return new Vec3d(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D);
	}

	public int aeroListenRange() {
		return RANGE;
	}

	private boolean shrieking() {
		IBlockState s = this.world.getBlockState(this.pos);
		return !(s.getBlock() instanceof BlockSculkShrieker) || s.getValue(BlockSculkShrieker.SHRIEKING).booleanValue();
	}

	public boolean aeroCanHear(World world, AeroVibrations.Event e) {
		return e.frequency == AeroVibrations.SENSOR_CLICK && !this.shrieking()
				&& AeroVibrations.playerOf(e.source) != null;
	}

	public void aeroHear(World world, AeroVibrations.Event e, float distance) {
		EntityPlayer p = AeroVibrations.playerOf(e.source);

		if (p != null) {
			this.tryShriek(world, p);
		}
	}

	private boolean canSummon() {
		IBlockState s = this.world.getBlockState(this.pos);
		return s.getBlock() instanceof BlockSculkShrieker && s.getValue(BlockSculkShrieker.CAN_SUMMON).booleanValue();
	}

	/** Whether this one answers with wardens: it can summon, not on peaceful, and the doWardenSpawning rule. */
	public boolean canRespond(World world) {
		return this.canSummon() && world.getDifficulty() != EnumDifficulty.PEACEFUL
				&& (!world.getGameRules().hasRule("doWardenSpawning") || world.getGameRules().getBoolean("doWardenSpawning"));
	}

	public void tryShriek(World world, EntityPlayer player) {
		if (player == null || player.isSpectator() || this.shrieking()) {
			return;
		}

		this.warningLevel = 0;

		if (!this.canRespond(world) || this.tryToWarn(world, player)) {
			this.shriek(world, player);
		}
	}

	private boolean tryToWarn(World world, EntityPlayer player) {
		int level = tryWarn(world, this.pos, player);

		if (level < 0) {
			return false;
		}

		this.warningLevel = level;
		return true;
	}

	/** 1.20's WardenSpawnTracker.tryWarn: the new warning level, or -1 when it can't warn. */
	public static int tryWarn(World world, BlockPos pos, EntityPlayer player) {
		if (!world.getEntitiesWithinAABB(EntityWarden.class, new AxisAlignedBB(pos).expandXyz(48.0D)).isEmpty()) {
			return -1;
		}

		List<EntityPlayer> list = new ArrayList<EntityPlayer>();
		double cx = pos.getX() + 0.5D, cy = pos.getY() + 0.5D, cz = pos.getZ() + 0.5D;

		for (EntityPlayer p : world.playerEntities) {
			if (!p.isSpectator() && p.isEntityAlive() && p.getDistanceSq(cx, cy, cz) < 256.0D) {
				list.add(p);
			}
		}

		if (!list.contains(player)) {
			list.add(player);
		}

		int max = 0;

		for (EntityPlayer p : list) {
			if (p.aeroWardenCooldown > 0) {
				return -1;
			}

			max = Math.max(max, p.aeroWardenWarning);
		}

		int level = Math.min(4, max + 1);

		for (EntityPlayer p : list) {
			p.aeroWardenWarning = level;
			p.aeroWardenTicksSinceWarning = 0;
			p.aeroWardenCooldown = 200;
		}

		return level;
	}

	private void shriek(World world, EntityPlayer source) {
		IBlockState s = world.getBlockState(this.pos);
		world.setBlockState(this.pos, s.withProperty(BlockSculkShrieker.SHRIEKING, Boolean.TRUE), 2);
		world.scheduleUpdate(this.pos, s.getBlock(), BlockSculkShrieker.SHRIEK_TICKS);
		// the shriek: its sound and rings (event 3007, see RenderGlobal)
		world.playEvent(3007, this.pos, 0);
		AeroVibrations.emit(world, this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D,
				AeroVibrations.SHRIEK, source, null);
	}

	/** When the shriek ends: a warden answers (or comes), and Darkness for the players within 40 blocks. */
	public void tryRespond(World world) {
		if (this.canRespond(world) && this.warningLevel > 0) {
			if (!this.trySummonWarden(world)) {
				this.playWardenReplySound(world);
			}

			EntityWarden.applyDarknessAround(world, new Vec3d(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D,
					this.pos.getZ() + 0.5D), 40.0D);
		}
	}

	private void playWardenReplySound(World world) {
		SoundEvent s = this.warningLevel == 1 ? AeroSounds.WARDEN_NEARBY_CLOSE
				: this.warningLevel == 2 ? AeroSounds.WARDEN_NEARBY_CLOSER
						: this.warningLevel == 3 ? AeroSounds.WARDEN_NEARBY_CLOSEST : AeroSounds.WARDEN_LISTENING_ANGRY;
		BlockPos p = this.pos.add(world.rand.nextInt(21) - 10, world.rand.nextInt(21) - 10, world.rand.nextInt(21) - 10);
		world.playSound(null, p, s, SoundCategory.HOSTILE, 5.0F, 1.0F);
	}

	private boolean trySummonWarden(World world) {
		return this.warningLevel >= 4 && EntityWarden.trySpawnNear(world, this.pos, 20, 5, 6) != null;
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.warningLevel = compound.getInteger("warning_level");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setInteger("warning_level", this.warningLevel);
		return compound;
	}
}
