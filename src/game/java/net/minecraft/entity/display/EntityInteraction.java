package net.minecraft.entity.display;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.19.4's interaction entity: an
 * invisible box (width by height) players can hit and right-click; it keeps
 * the last of each (attack and interaction: {player, timestamp}) for commands.
 * With response it answers clicks like a mob (the arm swings).
 */
public class EntityInteraction extends Entity {
	private static final DataParameter<Float> WIDTH = EntityDataManager.<Float>createKey(6, DataSerializers.FLOAT);
	private static final DataParameter<Float> HEIGHT = EntityDataManager.<Float>createKey(7, DataSerializers.FLOAT);
	private static final DataParameter<Boolean> RESPONSE = EntityDataManager.<Boolean>createKey(8, DataSerializers.BOOLEAN);
	public NBTTagCompound attack, interaction;

	public EntityInteraction(World worldIn) {
		super(worldIn);
		this.noClip = true;
		this.setNoGravity(true);
	}

	protected void entityInit() {
		this.dataManager.register(WIDTH, Float.valueOf(1.0F));
		this.dataManager.register(HEIGHT, Float.valueOf(1.0F));
		this.dataManager.register(RESPONSE, Boolean.valueOf(false));
		this.setSize(1.0F, 1.0F);
	}

	public float width() {
		return ((Float) this.dataManager.get(WIDTH)).floatValue();
	}

	public float height() {
		return ((Float) this.dataManager.get(HEIGHT)).floatValue();
	}

	public boolean response() {
		return ((Boolean) this.dataManager.get(RESPONSE)).booleanValue();
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		super.notifyDataManagerChange(key);

		if (WIDTH.equals(key) || HEIGHT.equals(key)) {
			this.setSize(this.width(), this.height());
			this.setPosition(this.posX, this.posY, this.posZ);
		}
	}

	protected void setSize(float width, float height) {
		// (its box can be any size, even flat)
		this.width = width;
		this.height = height;
		double w = (double) width / 2.0D;
		this.setEntityBoundingBox(new AxisAlignedBB(this.posX - w, this.posY, this.posZ - w, this.posX + w, this.posY + (double) height, this.posZ + w));
	}

	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;
	}

	/** It can be pointed at and hit, but nothing bumps into it. */
	public boolean canBeCollidedWith() {
		return true;
	}

	public boolean canBePushed() {
		return false;
	}

	public boolean isImmuneToExplosions() {
		return true;
	}

	private NBTTagCompound action(EntityPlayer player) {
		NBTTagCompound a = new NBTTagCompound();
		a.setTag("player", NBTUtil.createUUIDTag(player.getUniqueID()));
		a.setLong("timestamp", this.world.getTotalWorldTime());
		return a;
	}

	/** 1.20's skipAttackInteraction: a player's hit is noted (no damage). */
	public boolean hitByEntity(Entity entityIn) {
		if (entityIn instanceof EntityPlayer) {
			if (!this.world.isRemote) {
				this.attack = this.action((EntityPlayer) entityIn);
			}

			return !this.response();
		}

		return true;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		return false;
	}

	/** 1.20's interact: a player's right-click is noted. */
	public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
		if (!this.world.isRemote) {
			this.interaction = this.action(player);
		}

		return this.response();
	}

	protected void readEntityFromNBT(NBTTagCompound tag) {
		if (tag.hasKey("width", 99)) {
			this.dataManager.set(WIDTH, Float.valueOf(tag.getFloat("width")));
		}

		if (tag.hasKey("height", 99)) {
			this.dataManager.set(HEIGHT, Float.valueOf(tag.getFloat("height")));
		}

		if (tag.hasKey("response", 99)) {
			this.dataManager.set(RESPONSE, Boolean.valueOf(tag.getBoolean("response")));
		}

		this.attack = tag.hasKey("attack", 10) ? tag.getCompoundTag("attack") : null;
		this.interaction = tag.hasKey("interaction", 10) ? tag.getCompoundTag("interaction") : null;
		this.setSize(this.width(), this.height());
	}

	protected void writeEntityToNBT(NBTTagCompound tag) {
		tag.setFloat("width", this.width());
		tag.setFloat("height", this.height());
		tag.setBoolean("response", this.response());

		if (this.attack != null) {
			tag.setTag("attack", this.attack.copy());
		}

		if (this.interaction != null) {
			tag.setTag("interaction", this.interaction.copy());
		}
	}

	public static EaglercraftUUID playerOf(NBTTagCompound action) {
		return action == null ? null : NBTUtil.getUUIDFromTag(action.getCompoundTag("player"));
	}
}
