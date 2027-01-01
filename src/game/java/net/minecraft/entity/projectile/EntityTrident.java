package net.minecraft.entity.projectile;

import net.minecraft.enchantment.EnchantmentAero120;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a thrown trident (1.20's ThrownTrident). It
 * flies like an arrow but hardly slows in water, always does 8 damage (plus
 * Impaling against water animals), hits only one thing, and stays where it
 * lands for its thrower to pick up. With Loyalty it flies back to its
 * thrower; with Channeling, in a thunderstorm, what it hits is struck by
 * lightning.
 */
public class EntityTrident extends EntityArrow {
	private static final DataParameter<Byte> LOYALTY = EntityDataManager.<Byte>createKey(7, DataSerializers.BYTE);
	private static final DataParameter<Boolean> FOIL = EntityDataManager.<Boolean>createKey(8, DataSerializers.BOOLEAN);
	private ItemStack tridentItem = new ItemStack(AeroItems.TRIDENT);
	private boolean dealtDamage;
	public int returningTicks;

	public EntityTrident(World worldIn) {
		super(worldIn);
	}

	public EntityTrident(World worldIn, double x, double y, double z) {
		super(worldIn, x, y, z);
	}

	public EntityTrident(World worldIn, EntityLivingBase shooter, ItemStack stack) {
		super(worldIn, shooter);
		this.tridentItem = stack.copy();
		this.dataManager.set(LOYALTY, Byte.valueOf((byte) EnchantmentAero120.level("loyalty", stack)));
		this.dataManager.set(FOIL, Boolean.valueOf(stack.hasEffect()));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(LOYALTY, Byte.valueOf((byte) 0));
		this.dataManager.register(FOIL, Boolean.FALSE);
	}

	public boolean isFoil() {
		return ((Boolean) this.dataManager.get(FOIL)).booleanValue();
	}

	public int getLoyalty() {
		return ((Byte) this.dataManager.get(LOYALTY)).byteValue();
	}

	protected ItemStack getArrowStack() {
		return this.tridentItem.copy();
	}

	/** 1.20's getWaterInertia: a trident barely slows in water. */
	protected float aeroWaterDrag() {
		return 0.99F;
	}

	public void onUpdate() {
		if (this.timeInGround > 4) {
			this.dealtDamage = true;
		}

		Entity owner = this.shootingEntity;
		int loyalty = this.getLoyalty();

		if (loyalty > 0 && (this.dealtDamage || this.noClip) && owner != null) {
			if (!this.isAcceptibleReturnOwner()) {
				if (!this.world.isRemote && this.pickupStatus == EntityArrow.PickupStatus.ALLOWED) {
					this.entityDropItem(this.getArrowStack(), 0.1F);
				}

				this.setDead();
				return;
			}

			// fly back to the thrower, through blocks
			this.noClip = true;
			this.inGround = false;
			Vec3d toOwner = new Vec3d(owner.posX - this.posX, owner.posY + (double) owner.getEyeHeight() - this.posY,
					owner.posZ - this.posZ);
			this.posY += toOwner.yCoord * 0.015D * (double) loyalty;

			if (this.world.isRemote) {
				this.lastTickPosY = this.posY;
			}

			double pull = 0.05D * (double) loyalty;
			Vec3d dir = toOwner.normalize();
			this.motionX = this.motionX * 0.95D + dir.xCoord * pull;
			this.motionY = this.motionY * 0.95D + dir.yCoord * pull;
			this.motionZ = this.motionZ * 0.95D + dir.zCoord * pull;

			if (this.returningTicks == 0) {
				this.playSound(AeroSounds.TRIDENT_RETURN, 10.0F, 1.0F);
			}

			++this.returningTicks;

			// (the shake from hitting the ground still wears off: it stops the thrower picking it up)
			if (this.arrowShake > 0) {
				--this.arrowShake;
			}

			this.onEntityUpdate();
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;
			this.prevRotationYaw = this.rotationYaw;
			this.prevRotationPitch = this.rotationPitch;
			this.posX += this.motionX;
			this.posY += this.motionY;
			this.posZ += this.motionZ;
			float f = MathHelper.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
			this.rotationYaw = (float) (MathHelper.atan2(this.motionX, this.motionZ) * (180D / Math.PI));
			this.rotationPitch = (float) (MathHelper.atan2(this.motionY, (double) f) * (180D / Math.PI));
			this.setPosition(this.posX, this.posY, this.posZ);
			return;
		}

		super.onUpdate();
	}

	private boolean isAcceptibleReturnOwner() {
		Entity owner = this.shootingEntity;
		return owner != null && owner.isEntityAlive() && !(owner instanceof EntityPlayerMP && ((EntityPlayerMP) owner).isSpectator());
	}

	protected Entity findEntityOnPath(Vec3d start, Vec3d end) {
		return this.dealtDamage ? null : super.findEntityOnPath(start, end);
	}

	protected void onHit(RayTraceResult result) {
		Entity entity = result.entityHit;

		if (entity == null) {
			// Aero Client (Minecraft 1.20): a trident breaks pointed dripstone
			if (result.typeOfHit == RayTraceResult.Type.BLOCK && result.getBlockPos() != null) {
				net.minecraft.block.BlockPointedDripstone.onTridentHit(this.world, result.getBlockPos());
			}

			super.onHit(result);
			return;
		}

		float damage = BASE_DAMAGE;

		if (entity instanceof EntityLivingBase) {
			damage += EnchantmentHelper.getModifierForCreature(this.tridentItem,
					((EntityLivingBase) entity).getCreatureAttribute());
		}

		Entity owner = this.shootingEntity;
		DamageSource source = new EntityDamageSourceIndirect("trident", this, owner == null ? this : owner).setProjectile();
		this.dealtDamage = true;
		SoundEvent sound = AeroSounds.TRIDENT_HIT;

		if (entity.attackEntityFrom(source, damage)) {
			if (entity instanceof EntityEnderman) {
				return;
			}

			if (entity instanceof EntityLivingBase) {
				EntityLivingBase living = (EntityLivingBase) entity;

				if (owner instanceof EntityLivingBase) {
					EnchantmentHelper.applyThornEnchantments(living, owner);
					EnchantmentHelper.applyArthropodEnchantments((EntityLivingBase) owner, living);
				}

				this.arrowHit(living);
			}
		}

		this.motionX *= -0.01D;
		this.motionY *= -0.1D;
		this.motionZ *= -0.01D;
		float volume = 1.0F;

		if (!this.world.isRemote && this.world.isThundering() && EnchantmentAero120.level("channeling", this.tridentItem) > 0) {
			BlockPos at = new BlockPos(entity);

			if (this.world.canSeeSky(at)) {
				EntityLightningBolt bolt = new EntityLightningBolt(this.world, (double) at.getX() + 0.5D, (double) at.getY(),
						(double) at.getZ() + 0.5D, false);

				// Aero Client (Minecraft 1.20): the thrower caused it (channeled_lightning)
				if (this.shootingEntity instanceof net.minecraft.entity.player.EntityPlayerMP) {
					bolt.aeroCause = (net.minecraft.entity.player.EntityPlayerMP) this.shootingEntity;
				}

				this.world.addWeatherEffect(bolt);
				sound = AeroSounds.TRIDENT_THUNDER;
				volume = 5.0F;
			}
		}

		this.playSound(sound, volume, 1.0F);
	}

	public static final float BASE_DAMAGE = 8.0F;

	protected SoundEvent hitSound() {
		return AeroSounds.TRIDENT_HIT_GROUND;
	}

	public void onCollideWithPlayer(EntityPlayer player) {
		Entity owner = this.shootingEntity;

		if (owner != null && owner != player) {
			return; // (only its thrower picks it up)
		}

		if (!this.world.isRemote && this.noClip && owner == player && this.arrowShake <= 0
				&& (this.pickupStatus == EntityArrow.PickupStatus.ALLOWED
						? player.inventory.addItemStackToInventory(this.getArrowStack())
						: this.pickupStatus == EntityArrow.PickupStatus.CREATIVE_ONLY)) {
			player.onItemPickup(this, 1);
			this.setDead();
			return;
		}

		super.onCollideWithPlayer(player);
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setTag("Trident", this.tridentItem.writeToNBT(new NBTTagCompound()));
		compound.setBoolean("DealtDamage", this.dealtDamage);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);

		if (compound.hasKey("Trident", 10)) {
			this.tridentItem = new ItemStack(compound.getCompoundTag("Trident"));
		}

		this.dealtDamage = compound.getBoolean("DealtDamage");
		this.dataManager.set(LOYALTY, Byte.valueOf((byte) EnchantmentAero120.level("loyalty", this.tridentItem)));
		this.dataManager.set(FOIL, Boolean.valueOf(this.tridentItem.hasEffect()));
	}

	/** 1.20's tickDespawn: a Loyalty trident thrown by a player never despawns. */
	protected boolean aeroDespawns() {
		return this.pickupStatus != EntityArrow.PickupStatus.ALLOWED || this.getLoyalty() <= 0;
	}

	/** (for tests) */
	public String aeroDebug() {
		return String.format("at %.1f %.1f %.1f loyalty %d dealt %s noClip %s inGround %s timeInGround %d owner %s", this.posX,
				this.posY, this.posZ, this.getLoyalty(), this.dealtDamage, this.noClip, this.inGround, this.timeInGround,
				this.shootingEntity);
	}

	public boolean isInRangeToRenderDist(double distance) {
		return true;
	}
}
