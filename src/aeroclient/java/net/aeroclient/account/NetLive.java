package net.aeroclient.account;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.EnumEaglerConnectionState;
import net.lax1dude.eaglercraft.internal.IWebSocketClient;
import net.lax1dude.eaglercraft.internal.IWebSocketFrame;

/**
 * The "live" connection when there's no Aero server: the built-in network
 * (aeronet.js) gives new messages, friend requests, calls and party updates
 * the same way the server's live connection does, so Social doesn't need to
 * know which one it's talking to.
 */
public final class NetLive implements IWebSocketClient {

	private final int id;
	private final String uri;

	public NetLive(String token) {
		this.id = AeroExtras.netLiveOpen(token);
		this.uri = "aeronet:live";
	}

	@Override
	public EnumEaglerConnectionState getState() {
		switch (AeroExtras.netLiveState(this.id)) {
		case 0:
			return EnumEaglerConnectionState.CONNECTING;
		case 1:
			return EnumEaglerConnectionState.CONNECTED;
		default:
			return EnumEaglerConnectionState.CLOSED;
		}
	}

	@Override
	public boolean connectBlocking(int timeoutMS) {
		return isOpen();
	}

	@Override
	public boolean isOpen() {
		return getState() == EnumEaglerConnectionState.CONNECTED;
	}

	@Override
	public boolean isClosed() {
		return getState().isClosed();
	}

	@Override
	public void close() {
		AeroExtras.netLiveClose(this.id);
	}

	@Override
	public int availableFrames() {
		return 0;
	}

	@Override
	public IWebSocketFrame getNextFrame() {
		return getNextStringFrame();
	}

	@Override
	public List<IWebSocketFrame> getNextFrames() {
		return getNextStringFrames();
	}

	@Override
	public void clearFrames() {
	}

	@Override
	public int availableStringFrames() {
		return 0;
	}

	@Override
	public IWebSocketFrame getNextStringFrame() {
		String s = AeroExtras.netLiveNext(this.id);
		return s == null ? null : new Frame(s);
	}

	@Override
	public List<IWebSocketFrame> getNextStringFrames() {
		List<IWebSocketFrame> out = new ArrayList<>();
		IWebSocketFrame f;
		while ((f = getNextStringFrame()) != null) {
			out.add(f);
		}
		return out;
	}

	@Override
	public void clearStringFrames() {
	}

	@Override
	public int availableBinaryFrames() {
		return 0;
	}

	@Override
	public IWebSocketFrame getNextBinaryFrame() {
		return null;
	}

	@Override
	public List<IWebSocketFrame> getNextBinaryFrames() {
		return new ArrayList<>();
	}

	@Override
	public void clearBinaryFrames() {
	}

	@Override
	public void send(String str) {
		AeroExtras.netLiveSend(this.id, str);
	}

	@Override
	public void send(byte[] bytes) {
	}

	@Override
	public String getCurrentURI() {
		return this.uri;
	}

	@Override
	public void setEnableStringFrames(boolean enable) {
	}

	@Override
	public void setEnableBinaryFrames(boolean enable) {
	}

	private static final class Frame implements IWebSocketFrame {
		private final String text;
		private final long at = System.currentTimeMillis();

		Frame(String text) {
			this.text = text;
		}

		@Override
		public boolean isString() {
			return true;
		}

		@Override
		public String getString() {
			return this.text;
		}

		@Override
		public byte[] getByteArray() {
			return this.text.getBytes(StandardCharsets.UTF_8);
		}

		@Override
		public InputStream getInputStream() {
			return new ByteArrayInputStream(getByteArray());
		}

		@Override
		public int getLength() {
			return this.text.length();
		}

		@Override
		public long getTimestamp() {
			return this.at;
		}
	}
}
