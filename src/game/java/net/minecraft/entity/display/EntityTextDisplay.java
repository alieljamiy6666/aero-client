package net.minecraft.entity.display;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.19.4's text display (text, a JSON
 * text component; line_width, text_opacity, background, default_background,
 * shadow, see_through, alignment: center, left, right).
 */
public class EntityTextDisplay extends EntityDisplay {
	public static final String[] ALIGN = { "center", "left", "right" };
	public String text = "\"\"";
	public int lineWidth = 200, background = 0x40000000, alignment;
	public byte textOpacity = -1;
	public boolean defaultBackground, shadow, seeThrough;
	/** Client: the text, parsed. */
	public ITextComponent component = new TextComponentString("");

	public EntityTextDisplay(World worldIn) {
		super(worldIn);
	}

	protected void readDisplay(NBTTagCompound tag) {
		if (tag.hasKey("text", 8)) {
			this.text = tag.getString("text");
		}

		if (tag.hasKey("line_width", 99)) {
			this.lineWidth = tag.getInteger("line_width");
		}

		if (tag.hasKey("text_opacity", 99)) {
			this.textOpacity = tag.getByte("text_opacity");
		}

		if (tag.hasKey("background", 99)) {
			this.background = tag.getInteger("background");
		}

		if (tag.hasKey("default_background", 99)) {
			this.defaultBackground = tag.getBoolean("default_background");
		}

		if (tag.hasKey("shadow", 99)) {
			this.shadow = tag.getBoolean("shadow");
		}

		if (tag.hasKey("see_through", 99)) {
			this.seeThrough = tag.getBoolean("see_through");
		}

		if (tag.hasKey("alignment", 8)) {
			String a = tag.getString("alignment");

			for (int i = 0; i < ALIGN.length; ++i) {
				if (ALIGN[i].equals(a)) {
					this.alignment = i;
				}
			}
		}
	}

	protected void writeDisplay(NBTTagCompound tag) {
		tag.setString("text", this.text);
		tag.setInteger("line_width", this.lineWidth);
		tag.setByte("text_opacity", this.textOpacity);
		tag.setInteger("background", this.background);
		tag.setBoolean("default_background", this.defaultBackground);
		tag.setBoolean("shadow", this.shadow);
		tag.setBoolean("see_through", this.seeThrough);
		tag.setString("alignment", ALIGN[this.alignment]);
	}

	protected void writeClientState(NBTTagCompound s) {
		s.setString("text", this.text);
		s.setInteger("lw", this.lineWidth);
		s.setByte("op", this.textOpacity);
		s.setInteger("bg", this.background);
		s.setBoolean("dbg", this.defaultBackground);
		s.setBoolean("sh", this.shadow);
		s.setBoolean("see", this.seeThrough);
		s.setByte("al", (byte) this.alignment);
	}

	protected void readClientState(NBTTagCompound s) {
		this.text = s.getString("text");
		this.lineWidth = s.getInteger("lw");
		this.textOpacity = s.getByte("op");
		this.background = s.getInteger("bg");
		this.defaultBackground = s.getBoolean("dbg");
		this.shadow = s.getBoolean("sh");
		this.seeThrough = s.getBoolean("see");
		this.alignment = s.getByte("al");
		this.component = parse(this.text);
	}

	/** 1.20: the text is a JSON component; anything else shows nothing (or, a plain word, itself). */
	public static ITextComponent parse(String json) {
		try {
			ITextComponent c = ITextComponent.Serializer.jsonToComponent(json);
			return c == null ? new TextComponentString("") : c;
		} catch (Exception e) {
			return new TextComponentString("");
		}
	}
}
