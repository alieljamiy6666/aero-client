package net.minecraft.tileentity;

import javax.annotation.Nullable;
import net.minecraft.command.CommandException;
import net.minecraft.command.CommandResultStats;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentUtils;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.World;

/**
 * A sign's text. Aero Client (Minecraft 1.20): like 1.20, both sides of a sign
 * have their own text ({@link #signText} is the front, {@link #backText} the
 * back), each side has its own dye color and can glow (glow ink sac), and
 * honeycomb waxes the sign so it can't be changed any more. Right-clicking a
 * sign edits the side the player stands on. Hanging signs
 * ({@link TileEntityHangingSign}) work the same way.
 */
public class TileEntitySign extends TileEntity {
	public final ITextComponent[] signText = new ITextComponent[] { new TextComponentString(""),
			new TextComponentString(""), new TextComponentString(""), new TextComponentString("") };

	public final ITextComponent[] backText = new ITextComponent[] { new TextComponentString(""),
			new TextComponentString(""), new TextComponentString(""), new TextComponentString("") };

	/**
	 * Which side the open edit screen changes. Set by the server just before it
	 * opens the editor and sent to the client with the sign (never saved).
	 */
	public boolean editingBack;

	/** 1.20: the text color of each side (a dye), whether it glows, and whether the sign is waxed. */
	public net.minecraft.item.EnumDyeColor frontColor = net.minecraft.item.EnumDyeColor.BLACK;
	public net.minecraft.item.EnumDyeColor backColor = net.minecraft.item.EnumDyeColor.BLACK;
	public boolean frontGlowing, backGlowing;
	public boolean waxed;

	public net.minecraft.item.EnumDyeColor getColor(boolean back) {
		return back ? this.backColor : this.frontColor;
	}

	public void setColor(boolean back, net.minecraft.item.EnumDyeColor color) {
		if (back) {
			this.backColor = color;
		} else {
			this.frontColor = color;
		}
	}

	public boolean isGlowing(boolean back) {
		return back ? this.backGlowing : this.frontGlowing;
	}

	public void setGlowing(boolean back, boolean glowing) {
		if (back) {
			this.backGlowing = glowing;
		} else {
			this.frontGlowing = glowing;
		}
	}

	/** The lines of one side. */
	public ITextComponent[] getText(boolean back) {
		return back ? this.backText : this.signText;
	}

	/** True if that side has any text (1.20 only dyes or lights up a side with text on it). */
	public boolean hasText(boolean back) {
		for (ITextComponent line : this.getText(back)) {
			if (line != null && !line.getUnformattedText().isEmpty()) {
				return true;
			}
		}

		return false;
	}

	/** 1.20's DyeColor text colors. */
	private static final int[] TEXT_COLORS = { 16777215, 16738335, 16711935, 10141901, 16776960, 12582656, 16738740,
			8421504, 13882323, 65535, 10494192, 255, 10506797, 65280, 16711680, 0 };

	/** 1.20's DyeColor.getTextColor (glowing text and the edit screen use the full color). */
	public static int textColor(net.minecraft.item.EnumDyeColor color) {
		return TEXT_COLORS[color.getMetadata()];
	}

	/** 1.20's SignRenderer.getDarkColor: a sign's text is drawn at 40% of its dye's color. */
	public static int darkTextColor(net.minecraft.item.EnumDyeColor color) {
		int c = TEXT_COLORS[color.getMetadata()];
		int r = (int) (((c >> 16) & 255) * 0.4D), g = (int) (((c >> 8) & 255) * 0.4D), b = (int) ((c & 255) * 0.4D);
		return r << 16 | g << 8 | b;
	}

	/**
	 * 1.20's SignBlock.isFacingFrontText: true if the player is on the front
	 * side of a board turned {@code rotationDegrees} (0 = text faces south).
	 */
	public static boolean isFacingFront(EntityPlayer player, float rotationDegrees, double cx, double cz) {
		float rad = rotationDegrees * 0.017453292F;
		double nx = (double) (-net.minecraft.util.math.MathHelper.sin(rad));
		double nz = (double) net.minecraft.util.math.MathHelper.cos(rad);
		return (player.posX - cx) * nx + (player.posZ - cz) * nz >= 0.0D;
	}

	private static net.minecraft.item.EnumDyeColor colorNamed(String name) {
		for (net.minecraft.item.EnumDyeColor c : net.minecraft.item.EnumDyeColor.values()) {
			if (c.getName().equals(name)) {
				return c;
			}
		}

		return net.minecraft.item.EnumDyeColor.BLACK;
	}

	/**
	 * The index of the line currently being edited. Only used on client side, but
	 * defined on both. Note this is only really used when the > < are going to be
	 * visible.
	 */
	public int lineBeingEdited = -1;
	private boolean isEditable = true;
	private EntityPlayer player;
	private final CommandResultStats stats = new CommandResultStats();

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);

		for (int i = 0; i < 4; ++i) {
			String s = ITextComponent.Serializer.componentToJson(this.signText[i]);
			compound.setString("Text" + (i + 1), s);
		}

		this.stats.writeStatsToNBT(compound);

		for (int i = 0; i < 4; ++i) {
			compound.setString("BackText" + (i + 1), ITextComponent.Serializer.componentToJson(this.backText[i]));
		}

		compound.setString("FrontColor", this.frontColor.getName());
		compound.setString("BackColor", this.backColor.getName());
		compound.setBoolean("FrontGlowing", this.frontGlowing);
		compound.setBoolean("BackGlowing", this.backGlowing);
		compound.setBoolean("IsWaxed", this.waxed);
		return compound;
	}

	protected void setWorldCreate(World worldIn) {
		this.setWorldObj(worldIn);
	}

	public void readFromNBT(NBTTagCompound compound) {
		this.isEditable = false;
		super.readFromNBT(compound);
		ICommandSender icommandsender = new ICommandSender() {
			public String getName() {
				return "Sign";
			}

			public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
				return true;
			}

			public BlockPos getPosition() {
				return TileEntitySign.this.pos;
			}

			public Vec3d getPositionVector() {
				return new Vec3d((double) TileEntitySign.this.pos.getX() + 0.5D,
						(double) TileEntitySign.this.pos.getY() + 0.5D, (double) TileEntitySign.this.pos.getZ() + 0.5D);
			}

			public World getEntityWorld() {
				return TileEntitySign.this.world;
			}

			public MinecraftServer getServer() {
				return TileEntitySign.this.world.getMinecraftServer();
			}
		};

		for (int i = 0; i < 4; ++i) {
			String s = compound.getString("Text" + (i + 1));
			ITextComponent itextcomponent = ITextComponent.Serializer.jsonToComponent(s);

			try {
				this.signText[i] = TextComponentUtils.processComponent(icommandsender, itextcomponent, (Entity) null);
			} catch (CommandException var7) {
				this.signText[i] = itextcomponent;
			}
		}

		this.stats.readStatsFromNBT(compound);

		for (int i = 0; i < 4; ++i) {
			String json = compound.getString("BackText" + (i + 1));
			ITextComponent line = null;

			if (!json.isEmpty()) {
				try {
					line = ITextComponent.Serializer.jsonToComponent(json);
				} catch (RuntimeException e) {
					line = new TextComponentString(json);
				}
			}

			this.backText[i] = line == null ? new TextComponentString("") : line;
		}

		this.editingBack = compound.getBoolean("AeroEditingBack");
		this.frontColor = colorNamed(compound.getString("FrontColor"));
		this.backColor = colorNamed(compound.getString("BackColor"));
		this.frontGlowing = compound.getBoolean("FrontGlowing");
		this.backGlowing = compound.getBoolean("BackGlowing");
		this.waxed = compound.getBoolean("IsWaxed");
	}

	@Nullable
	public SPacketUpdateTileEntity getUpdatePacket() {
		return new SPacketUpdateTileEntity(this.pos, 9, this.getUpdateTag());
	}

	public NBTTagCompound getUpdateTag() {
		NBTTagCompound tag = this.writeToNBT(new NBTTagCompound());

		if (this.editingBack) {
			tag.setBoolean("AeroEditingBack", true);
		}

		return tag;
	}

	public boolean onlyOpsCanSetNbt() {
		return true;
	}

	public boolean getIsEditable() {
		return this.isEditable;
	}

	/**
	 * Sets the sign's isEditable flag to the specified parameter.
	 */
	public void setEditable(boolean isEditableIn) {
		this.isEditable = isEditableIn;

		if (!isEditableIn) {
			this.player = null;
		}
	}

	public void setPlayer(EntityPlayer playerIn) {
		this.player = playerIn;
	}

	public EntityPlayer getPlayer() {
		return this.player;
	}

	public boolean executeCommand(final EntityPlayer playerIn) {
		ICommandSender icommandsender = new ICommandSender() {
			public String getName() {
				return playerIn.getName();
			}

			public ITextComponent getDisplayName() {
				return playerIn.getDisplayName();
			}

			public void addChatMessage(ITextComponent component) {
			}

			public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
				return permLevel <= 2;
			}

			public BlockPos getPosition() {
				return TileEntitySign.this.pos;
			}

			public Vec3d getPositionVector() {
				return new Vec3d((double) TileEntitySign.this.pos.getX() + 0.5D,
						(double) TileEntitySign.this.pos.getY() + 0.5D, (double) TileEntitySign.this.pos.getZ() + 0.5D);
			}

			public World getEntityWorld() {
				return playerIn.getEntityWorld();
			}

			public Entity getCommandSenderEntity() {
				return playerIn;
			}

			public boolean sendCommandFeedback() {
				return false;
			}

			public void setCommandStat(CommandResultStats.Type type, int amount) {
				if (TileEntitySign.this.world != null && !TileEntitySign.this.world.isRemote) {
					TileEntitySign.this.stats.setCommandStatForSender(TileEntitySign.this.world.getMinecraftServer(),
							this, type, amount);
				}
			}

			public MinecraftServer getServer() {
				return playerIn.getServer();
			}
		};

		for (ITextComponent itextcomponent : this.signText) {
			Style style = itextcomponent == null ? null : itextcomponent.getStyle();

			if (style != null && style.getClickEvent() != null) {
				ClickEvent clickevent = style.getClickEvent();

				if (clickevent.getAction() == ClickEvent.Action.RUN_COMMAND) {
					playerIn.getServer().getCommandManager().executeCommand(icommandsender, clickevent.getValue());
				}
			}
		}

		return true;
	}

	public CommandResultStats getStats() {
		return this.stats;
	}
}
