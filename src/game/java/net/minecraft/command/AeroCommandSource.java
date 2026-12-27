package net.minecraft.command;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's CommandSourceStack for /execute: who runs a command (as), where
 * (at, positioned, in), which way it faces (rotated, facing) and from which point (anchored). Messages go to
 * whoever ran /execute, with their permission. It also notes the results of what it runs, for /execute store.
 */
public class AeroCommandSource implements ICommandSender {
	public final ICommandSender base;
	@Nullable
	public final Entity entity;
	public final Vec3d pos;
	public final float yaw, pitch;
	public final World world;
	public final boolean eyes;
	/** What the last command reported: the query result or affected count (or -1), and how many succeeded. */
	public int lastResult = -1, lastAffected = -1;

	public AeroCommandSource(ICommandSender base, @Nullable Entity entity, Vec3d pos, float yaw, float pitch, World world, boolean eyes) {
		this.base = base instanceof AeroCommandSource ? ((AeroCommandSource) base).base : base;
		this.entity = entity;
		this.pos = pos;
		this.yaw = yaw;
		this.pitch = pitch;
		this.world = world;
		this.eyes = eyes;
	}

	/** How a command source starts: the sender's entity, position, rotation and world. */
	public static AeroCommandSource of(ICommandSender sender) {
		if (sender instanceof AeroCommandSource) {
			return (AeroCommandSource) sender;
		}

		Entity e = sender.getCommandSenderEntity();
		return new AeroCommandSource(sender, e, sender.getPositionVector(), e != null ? e.rotationYaw : 0.0F,
				e != null ? e.rotationPitch : 0.0F, sender.getEntityWorld(), false);
	}

	/** The same source, with no results noted yet. */
	public AeroCommandSource fresh() {
		return new AeroCommandSource(this.base, this.entity, this.pos, this.yaw, this.pitch, this.world, this.eyes);
	}

	public AeroCommandSource withEntity(@Nullable Entity e) {
		return new AeroCommandSource(this.base, e, this.pos, this.yaw, this.pitch, this.world, this.eyes);
	}

	public AeroCommandSource withPos(Vec3d p) {
		return new AeroCommandSource(this.base, this.entity, p, this.yaw, this.pitch, this.world, this.eyes);
	}

	public AeroCommandSource withRotation(float yaw, float pitch) {
		return new AeroCommandSource(this.base, this.entity, this.pos, yaw, pitch, this.world, this.eyes);
	}

	public AeroCommandSource withWorld(World w) {
		return new AeroCommandSource(this.base, this.entity, this.pos, this.yaw, this.pitch, w, this.eyes);
	}

	public AeroCommandSource withAnchor(boolean eyes) {
		return new AeroCommandSource(this.base, this.entity, this.pos, this.yaw, this.pitch, this.world, eyes);
	}

	/** The position the anchor points to: the feet (the position), or the executing entity's eyes. */
	public Vec3d anchorPos() {
		return this.eyes && this.entity != null ? this.pos.addVector(0.0D, (double) this.entity.getEyeHeight(), 0.0D) : this.pos;
	}

	public String getName() {
		return this.entity != null ? this.entity.getName() : this.base.getName();
	}

	public ITextComponent getDisplayName() {
		return this.entity != null ? this.entity.getDisplayName() : new TextComponentString(this.getName());
	}

	public void addChatMessage(ITextComponent component) {
		this.base.addChatMessage(component);
	}

	public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
		return this.base.canCommandSenderUseCommand(permLevel, commandName);
	}

	public BlockPos getPosition() {
		return new BlockPos(this.pos);
	}

	public Vec3d getPositionVector() {
		return this.pos;
	}

	public World getEntityWorld() {
		return this.world;
	}

	@Nullable
	public Entity getCommandSenderEntity() {
		return this.entity;
	}

	public boolean sendCommandFeedback() {
		return this.base.sendCommandFeedback();
	}

	public void setCommandStat(CommandResultStats.Type type, int amount) {
		if (type == CommandResultStats.Type.QUERY_RESULT) {
			this.lastResult = amount;
		} else if (type != CommandResultStats.Type.SUCCESS_COUNT) {
			this.lastAffected = amount;
		}
	}

	public MinecraftServer getServer() {
		return this.base.getServer();
	}
}
