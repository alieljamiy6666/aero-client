package net.minecraft.command;

/**
 * Aero Client (Minecraft 1.20 batch 17): a command that did nothing and has already said why (or that 1.20
 * keeps quiet about): it counts as failed, without another message.
 */
public class AeroSilentFailure extends CommandException {
	public AeroSilentFailure() {
		super("", new Object[0]);
	}
}
