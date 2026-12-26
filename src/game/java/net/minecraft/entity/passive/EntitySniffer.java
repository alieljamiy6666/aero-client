package net.minecraft.entity.passive;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sniffer (1.20's Sniffer). A big, gentle
 * ancient animal. Every few minutes it lifts its head to catch a scent,
 * sniffs its way to a patch of dirt or grass it hasn't dug before, digs, and
 * pulls up a torchflower seed or a pitcher pod, then is happy. Two sniffers
 * fed torchflower seeds lay a sniffer egg instead of having a baby.
 */
public class EntitySniffer extends EntityAnimal {
	public static enum State {
		IDLING, FEELING_HAPPY, SCENTING, SNIFFING, SEARCHING, DIGGING, RISING;
	}

	private static final DataParameter<Byte> STATE = EntityDataManager.<Byte>createKey(13,
			DataSerializers.BYTE);
	private static final DataParameter<BlockPos> DIG_POS = EntityDataManager.<BlockPos>createKey(14,
			DataSerializers.BLOCK_POS);

	/** 1.20's SNIFF_COOLDOWN: 8 minutes between digs. */
	public static final int SNIFF_COOLDOWN = 9600;
	public static final int SCENT_TICKS = 60, DIG_TICKS = 160, DROP_SEED_TICK = 120, RISE_TICKS = 30,
			HAPPY_TICKS = 40;

	public int sniffCooldown = 1200;
	/** Test harness only: sniff and dig right away, every time. */
	public static boolean testEager;
	/** Positions it has dug (1.20 remembers the last 20). */
	private final List<BlockPos> explored = new ArrayList<BlockPos>();
	/** Ticks since the state last changed (counted on both sides). */
	public int stateTicks;

	public EntitySniffer(World worldIn) {
		super(worldIn);
		this.setSize(1.9F, 1.75F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(2, new EntitySniffer.AISniff(this));
		this.tasks.addTask(3, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(4, new EntityAITempt(this, 1.25D, Items.TORCHFLOWER_SEEDS, false));
		this.tasks.addTask(5, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(STATE, Byte.valueOf((byte) 0));
		this.dataManager.register(DIG_POS, BlockPos.ORIGIN);
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1D);
	}

	// ---------------------------------------------------------------- state

	public State getState() {
		int i = ((Byte) this.dataManager.get(STATE)).byteValue();
		return i >= 0 && i < State.values().length ? State.values()[i] : State.IDLING;
	}

	public void setState(State state) {
		if (state != this.getState()) {
			this.dataManager.set(STATE, Byte.valueOf((byte) state.ordinal()));
			this.stateTicks = 0;
		}
	}

	public BlockPos getDigPos() {
		return (BlockPos) this.dataManager.get(DIG_POS);
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		super.notifyDataManagerChange(key);

		if (STATE.equals(key)) {
			this.stateTicks = 0;
		}
	}

	/** 1.20's SNIFFER_DIGGABLE_BLOCK tag, as far as 1.12 has those blocks. */
	public static boolean isDiggable(IBlockState state) {
		Block b = state.getBlock();
		return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.MYCELIUM;
	}

	public boolean canDig(BlockPos pos) {
		return isDiggable(this.world.getBlockState(pos)) && !this.explored.contains(pos)
				&& this.world.getBlockState(pos.up()).getMaterial() == Material.AIR;
	}

	public void onUpdate() {
		super.onUpdate();
		++this.stateTicks;

		if (this.sniffCooldown > 0) {
			--this.sniffCooldown;
		}

		if (this.world.isRemote && this.getState() == State.DIGGING) {
			// dirt flying up where the nose is in the ground
			BlockPos dig = this.getDigPos();
			IBlockState ground = this.world.getBlockState(dig);

			if (ground.getMaterial() != Material.AIR && this.stateTicks < DROP_SEED_TICK + 20) {
				for (int i = 0; i < 2; ++i) {
					this.world.spawnParticle(EnumParticleTypes.BLOCK_DUST,
							(double) dig.getX() + 0.5D + (this.rand.nextDouble() - 0.5D) * 0.8D,
							(double) dig.getY() + 1.05D,
							(double) dig.getZ() + 0.5D + (this.rand.nextDouble() - 0.5D) * 0.8D,
							(this.rand.nextDouble() - 0.5D) * 0.2D, 0.25D, (this.rand.nextDouble() - 0.5D) * 0.2D,
							Block.getStateId(ground));
				}
			}
		}
	}

	/** Starts digging right away (the test harness). */
	public void digNow(BlockPos pos) {
		this.dataManager.set(DIG_POS, pos);
		this.setState(State.DIGGING);
		this.playSound(AeroSounds.SNIFFER_DIGGING, 2.0F, 1.0F);
	}

	/** 1.20's loot table gameplay/sniffer_digging: a torchflower seed or a pitcher pod. */
	public void dropSeed(BlockPos pos) {
		ItemStack seed = new ItemStack(this.rand.nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD);
		EntityItem item = new EntityItem(this.world, (double) pos.getX() + 0.5D, (double) pos.getY() + 1.1D,
				(double) pos.getZ() + 0.5D, seed);
		item.setDefaultPickupDelay();
		this.world.spawnEntityInWorld(item);
		this.playSound(AeroSounds.SNIFFER_DROP_SEED, 1.0F, 1.0F);
		this.explored.add(pos);

		while (this.explored.size() > 20) {
			this.explored.remove(0);
		}
	}

	// ---------------------------------------------------------------- breeding

	/** Aero Client (Minecraft 1.20): Little Sniffs, feeding a snifflet (player_interacted_with_entity). */
	public boolean processInteract(EntityPlayer player, net.minecraft.util.EnumHand hand) {
		boolean feed = this.isChild() && this.isBreedingItem(player.getHeldItem(hand));
		boolean done = super.processInteract(player, hand);

		if (done && feed && !this.world.isRemote) {
			net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "husbandry/feed_snifflet");
		}

		return done;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Items.TORCHFLOWER_SEEDS;
	}

	public boolean canMateWith(EntityAnimal otherAnimal) {
		return otherAnimal != this && otherAnimal instanceof EntitySniffer && this.isInLove() && otherAnimal.isInLove();
	}

	/**
	 * 1.20's Sniffer.spawnChildFromBreeding: the pair lays a sniffer egg (it
	 * hatches into a baby), so no baby comes out here.
	 */
	@Nullable
	public EntityAgeable createChild(EntityAgeable ageable) {
		// Aero Client (Minecraft 1.20): bred_animals (no baby: the pair lays an egg), for Two by Two
		net.minecraft.entity.player.EntityPlayerMP who = this.func_191993_do() != null ? this.func_191993_do()
				: ageable instanceof EntityAnimal ? ((EntityAnimal) ageable).func_191993_do() : null;

		if (who != null && ageable instanceof EntityAnimal) {
			who.addStat(net.minecraft.stats.StatList.ANIMALS_BRED);
			net.minecraft.advancements.CriteriaTriggers.field_192134_n.func_192168_a(who, this, (EntityAnimal) ageable, (EntityAgeable) null);
		}

		this.setGrowingAge(6000);
		ageable.setGrowingAge(6000);
		this.resetInLove();

		if (ageable instanceof EntityAnimal) {
			((EntityAnimal) ageable).resetInLove();
		}

		BlockPos pos = new BlockPos(this);

		if (this.world.getBlockState(pos).getBlock().isReplaceable(this.world, pos)
				&& net.minecraft.block.AeroBlocks.SNIFFER_EGG != null) {
			this.world.setBlockState(pos, net.minecraft.block.AeroBlocks.SNIFFER_EGG.getDefaultState(), 3);
		} else {
			this.entityDropItem(new ItemStack(net.minecraft.block.AeroBlocks.SNIFFER_EGG), 0.0F);
		}

		this.playSound(AeroSounds.SNIFFER_EGG_PLOP, 1.0F, (this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F + 0.5F);
		this.world.spawnEntityInWorld(new EntityXPOrb(this.world, this.posX, this.posY, this.posZ,
				this.rand.nextInt(7) + 1));
		return null;
	}

	protected void consumeItemFromStack(EntityPlayer player, ItemStack stack) {
		super.consumeItemFromStack(player, stack);
		this.playSound(AeroSounds.SNIFFER_EAT, 1.0F, 1.0F);
	}

	// ---------------------------------------------------------------- sounds

	protected SoundEvent getAmbientSound() {
		return this.getState() == State.IDLING ? AeroSounds.SNIFFER_IDLE : null;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.SNIFFER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.SNIFFER_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(AeroSounds.SNIFFER_STEP, 0.15F, 1.0F);
	}

	public int getTalkInterval() {
		return 200;
	}

	public float getEyeHeight() {
		return this.height * 0.6F;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (super.attackEntityFrom(source, amount)) {
			if (!this.world.isRemote) {
				this.setState(State.IDLING);
			}

			return true;
		}

		return false;
	}

	// ---------------------------------------------------------------- saving

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("AeroSniffCooldown", this.sniffCooldown);
		NBTTagList list = new NBTTagList();

		for (BlockPos p : this.explored) {
			list.appendTag(new NBTTagLong(p.toLong()));
		}

		compound.setTag("AeroExplored", list);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.sniffCooldown = compound.getInteger("AeroSniffCooldown");
		NBTTagList list = compound.getTagList("AeroExplored", 4);
		this.explored.clear();

		for (int i = 0; i < list.tagCount(); ++i) {
			this.explored.add(BlockPos.fromLong(((NBTTagLong) list.get(i)).getLong()));
		}
	}

	// ---------------------------------------------------------------- the sniffing

	/**
	 * 1.20's sniffer brain, as one task: scent (head up) → sniff its way to a
	 * diggable block → dig (the seed comes up after 6 seconds) → rise → feel
	 * happy. Then it rests for 8 minutes.
	 */
	static class AISniff extends EntityAIBase {
		private final EntitySniffer sniffer;
		private BlockPos target;
		private int searchTicks;
		private boolean done;

		AISniff(EntitySniffer sniffer) {
			this.sniffer = sniffer;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntitySniffer s = this.sniffer;
			return ((s.sniffCooldown <= 0 || testEager) && s.onGround && !s.isChild() && !s.isInLove() && !s.isInWater()
					&& s.getAITarget() == null && (testEager || s.getRNG().nextInt(40) == 0)) || s.getState() == State.DIGGING;
		}

		public void startExecuting() {
			this.done = false;
			this.searchTicks = 0;

			if (this.sniffer.getState() == State.DIGGING) {
				this.target = this.sniffer.getDigPos();
				return;
			}

			this.target = null;
			this.sniffer.setState(State.SCENTING);
			this.sniffer.playSound(AeroSounds.SNIFFER_SCENTING, 1.0F, 1.0F);
			this.sniffer.getNavigator().clearPathEntity();
		}

		public boolean continueExecuting() {
			return !this.done && !this.sniffer.isInWater() && this.sniffer.getAITarget() == null;
		}

		public void resetTask() {
			if (this.sniffer.getState() != State.IDLING) {
				if (this.sniffer.getState() == State.DIGGING) {
					this.sniffer.playSound(AeroSounds.SNIFFER_DIGGING_STOP, 1.0F, 1.0F);
				}

				this.sniffer.setState(State.IDLING);
			}

			this.sniffer.sniffCooldown = this.done ? SNIFF_COOLDOWN : 600;
		}

		private BlockPos findTarget() {
			EntitySniffer s = this.sniffer;
			BlockPos base = new BlockPos(s);

			for (int i = 0; i < 40; ++i) {
				BlockPos p = base.add(s.getRNG().nextInt(21) - 10, s.getRNG().nextInt(5) - 3,
						s.getRNG().nextInt(21) - 10);

				if (s.canDig(p) && p.distanceSq(base) > 4.0D) {
					return p;
				}
			}

			BlockPos under = base.down();
			return s.canDig(under) ? under : null;
		}

		public void updateTask() {
			EntitySniffer s = this.sniffer;
			int t = s.stateTicks;

			switch (s.getState()) {
			case SCENTING:
				if (t >= SCENT_TICKS) {
					this.target = this.findTarget();

					if (this.target == null) {
						s.setState(State.FEELING_HAPPY);
					} else {
						s.setState(State.SEARCHING);
						s.getNavigator().tryMoveToXYZ((double) this.target.getX() + 0.5D, (double) this.target.getY() + 1.0D,
								(double) this.target.getZ() + 0.5D, 1.25D);
					}
				}

				break;

			case SEARCHING:
			case SNIFFING:
				++this.searchTicks;
				s.getLookHelper().setLookPosition((double) this.target.getX() + 0.5D, (double) this.target.getY() + 1.0D,
						(double) this.target.getZ() + 0.5D, 10.0F, 40.0F);

				if (this.searchTicks % 40 == 1) {
					s.playSound(AeroSounds.SNIFFER_SEARCHING, 1.0F, 1.0F);
				}

				double dx = (double) this.target.getX() + 0.5D - s.posX, dz = (double) this.target.getZ() + 0.5D - s.posZ;

				if (dx * dx + dz * dz < 6.25D) {
					s.getNavigator().clearPathEntity();
					s.rotationYaw = s.renderYawOffset = s.rotationYawHead = (float) (MathHelper.atan2(dz, dx)
							* (180D / Math.PI)) - 90.0F;

					if (s.canDig(this.target)) {
						s.digNow(this.target);
					} else {
						s.setState(State.FEELING_HAPPY);
					}
				} else if (this.searchTicks > 300) {
					this.done = true;
				} else if (s.getNavigator().noPath()) {
					s.getNavigator().tryMoveToXYZ((double) this.target.getX() + 0.5D, (double) this.target.getY() + 1.0D,
							(double) this.target.getZ() + 0.5D, 1.25D);
				}

				break;

			case DIGGING:
				s.getNavigator().clearPathEntity();

				if (t % 40 == 39 && t < DROP_SEED_TICK) {
					s.playSound(AeroSounds.SNIFFER_DIGGING, 2.0F, 1.0F);
				}

				if (t == DROP_SEED_TICK) {
					s.dropSeed(s.getDigPos());
				}

				if (t >= DIG_TICKS) {
					s.setState(State.RISING);
				}

				break;

			case RISING:
				if (t >= RISE_TICKS) {
					s.setState(State.FEELING_HAPPY);
					s.playSound(AeroSounds.SNIFFER_HAPPY, 1.0F, 1.0F);
				}

				break;

			case FEELING_HAPPY:
				if (t >= HAPPY_TICKS) {
					this.done = true;
				}

				break;

			default:
				this.done = true;
			}
		}
	}
}
