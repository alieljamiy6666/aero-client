package net.lax1dude.eaglercraft.sp.ipc;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * Aero Client: a server command from the host's own game to its own world server (Host World game modes: timers,
 * titles, teleports, game modes). It runs as the server itself, so friends in the world never get commands, and it
 * only comes from the host's game (this channel isn't reachable from the network).
 */
public class IPCPacket1DAeroCommand implements IPCPacketBase {

	public static final int ID = 0x1D;

	public String command;

	public IPCPacket1DAeroCommand() {
	}

	public IPCPacket1DAeroCommand(String command) {
		this.command = command;
	}

	@Override
	public void deserialize(DataInput bin) throws IOException {
		command = bin.readUTF();
	}

	@Override
	public void serialize(DataOutput bin) throws IOException {
		bin.writeUTF(command);
	}

	@Override
	public int id() {
		return ID;
	}

	@Override
	public int size() {
		return IPCPacketBase.strLen(command);
	}

}
