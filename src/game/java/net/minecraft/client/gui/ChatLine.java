package net.minecraft.client.gui;

import net.minecraft.util.text.ITextComponent;

public class ChatLine {
	/** GUI Update Counter value this Line was created at */
	private final int updateCounterCreated;
	private final ITextComponent lineString;

	/**
	 * int value to refer to existing Chat Lines, can be 0 which means unreferrable
	 */
	private final int chatLineID;

	/** Aero Client: true if Name Mention highlights this line. */
	public boolean aeroMention;
	/** Aero Client: the whole message this line is part of, without timestamp or (x3) counter (for Chat Copy). */
	public ITextComponent aeroSource;
	/** Aero Client: when this line appeared (System milliseconds), for Better Chat's slide-in. */
	public long aeroTime;
	/** Aero Client: Chat Heads; the player whose face is drawn on this line (the message's first line). */
	public String aeroHead;
	/** Aero Client: Chat Heads; how far right this line's text starts. */
	public int aeroIndent;

	public ChatLine(int p_i45000_1_, ITextComponent p_i45000_2_, int p_i45000_3_) {
		this.lineString = p_i45000_2_;
		this.updateCounterCreated = p_i45000_1_;
		this.chatLineID = p_i45000_3_;
	}

	public ITextComponent getChatComponent() {
		return this.lineString;
	}

	public int getUpdatedCounter() {
		return this.updateCounterCreated;
	}

	public int getChatLineID() {
		return this.chatLineID;
	}
}
