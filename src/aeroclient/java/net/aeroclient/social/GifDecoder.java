package net.aeroclient.social;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads an animated GIF into its frames (for GIFs in chats). Works the same
 * in the browser and the desktop test build. Big GIFs are cut short: at most
 * {@link #MAX_FRAMES} frames, and frames come out already scaled down so the
 * longer side is at most {@code maxSide} pixels.
 */
final class GifDecoder {

	static final int MAX_FRAMES = 80;

	/** The frames (ARGB pixels, all the same size) and how long each shows (ms). */
	static final class Gif {
		final int width, height;
		final List<int[]> frames = new ArrayList<>();
		final List<Integer> delays = new ArrayList<>();

		Gif(int width, int height) {
			this.width = width;
			this.height = height;
		}
	}

	private final byte[] d;
	private int p;

	private GifDecoder(byte[] data) {
		this.d = data;
	}

	/** Reads a GIF, or returns null if it isn't one (or is broken before its first frame). */
	static Gif decode(byte[] data, int maxSide) {
		try {
			return new GifDecoder(data).read(maxSide);
		} catch (RuntimeException e) {
			return null;
		}
	}

	private int u8() {
		if (this.p >= this.d.length) {
			throw new IndexOutOfBoundsException("end of GIF");
		}
		return this.d[this.p++] & 0xFF;
	}

	private int u16() {
		int lo = u8();
		return lo | (u8() << 8);
	}

	private int[] colorTable(int size) {
		int[] t = new int[size];
		for (int i = 0; i < size; i++) {
			t[i] = 0xFF000000 | (u8() << 16) | (u8() << 8) | u8();
		}
		return t;
	}

	private void skipBlocks() {
		int n;
		while ((n = u8()) != 0) {
			this.p += n;
		}
	}

	private Gif read(int maxSide) {
		if (this.d.length < 13 || this.d[0] != 'G' || this.d[1] != 'I' || this.d[2] != 'F') {
			return null;
		}
		this.p = 6;
		int w = u16(), h = u16();
		int flags = u8();
		int bg = u8();
		u8(); // aspect
		if (w <= 0 || h <= 0 || w > 4096 || h > 4096) {
			return null;
		}
		int[] global = (flags & 0x80) != 0 ? colorTable(2 << (flags & 7)) : null;
		float scale = Math.min(1.0F, maxSide / (float) Math.max(w, h));
		int ow = Math.max(1, Math.round(w * scale)), oh = Math.max(1, Math.round(h * scale));
		Gif gif = new Gif(ow, oh);
		int[] canvas = new int[w * h];
		int[] previous = null;
		int delay = 100, transparent = -1, disposal = 0;
		while (this.p < this.d.length && gif.frames.size() < MAX_FRAMES) {
			int block = u8();
			if (block == 0x3B) { // the end
				break;
			} else if (block == 0x21) { // an extension
				int label = u8();
				if (label == 0xF9) { // graphic control: timing and transparency
					int size = u8();
					int start = this.p;
					int f = u8();
					delay = u16() * 10;
					int ti = u8();
					transparent = (f & 1) != 0 ? ti : -1;
					disposal = (f >> 2) & 7;
					this.p = start + size;
					skipBlocks();
				} else {
					skipBlocks();
				}
			} else if (block == 0x2C) { // a frame
				int fx = u16(), fy = u16(), fw = u16(), fh = u16();
				int ff = u8();
				int[] table = (ff & 0x80) != 0 ? colorTable(2 << (ff & 7)) : global;
				boolean interlaced = (ff & 0x40) != 0;
				if (table == null) {
					return gif.frames.isEmpty() ? null : gif;
				}
				if (disposal == 3) {
					previous = canvas.clone();
				}
				byte[] indices = lzw(fw * fh);
				// draw the frame onto the canvas
				for (int row = 0; row < fh; row++) {
					int srcRow = interlaced ? interlacedRow(row, fh) : row;
					int y = fy + srcRow;
					if (y < 0 || y >= h) {
						continue;
					}
					for (int col = 0; col < fw; col++) {
						int x = fx + col;
						if (x < 0 || x >= w) {
							continue;
						}
						int idx = indices[row * fw + col] & 0xFF;
						if (idx != transparent && idx < table.length) {
							canvas[y * w + x] = table[idx];
						}
					}
				}
				gif.frames.add(scaled(canvas, w, h, ow, oh));
				gif.delays.add(delay < 20 ? 100 : delay); // like browsers: tiny delays mean "normal speed"
				// get ready for the next frame
				if (disposal == 2) {
					for (int y = Math.max(0, fy); y < Math.min(h, fy + fh); y++) {
						for (int x = Math.max(0, fx); x < Math.min(w, fx + fw); x++) {
							canvas[y * w + x] = 0;
						}
					}
				} else if (disposal == 3 && previous != null) {
					canvas = previous;
				}
				transparent = -1;
				disposal = 0;
				delay = 100;
			} else {
				break; // something we don't understand: keep what we have
			}
		}
		if (bg < 0) {
			bg = 0;
		}
		return gif.frames.isEmpty() ? null : gif;
	}

	/** Which source row the n-th row of an interlaced frame is. */
	private static int interlacedRow(int n, int h) {
		int[] starts = { 0, 4, 2, 1 }, steps = { 8, 8, 4, 2 };
		int row = n;
		for (int pass = 0; pass < 4; pass++) {
			int count = (h - starts[pass] + steps[pass] - 1) / steps[pass];
			if (count <= 0) {
				continue;
			}
			if (row < count) {
				return starts[pass] + row * steps[pass];
			}
			row -= count;
		}
		return n;
	}

	private static int[] scaled(int[] src, int w, int h, int ow, int oh) {
		if (ow == w && oh == h) {
			return src.clone();
		}
		int[] out = new int[ow * oh];
		for (int y = 0; y < oh; y++) {
			int sy = y * h / oh;
			for (int x = 0; x < ow; x++) {
				out[y * ow + x] = src[sy * w + x * w / ow];
			}
		}
		return out;
	}

	/** Decodes the LZW-packed color indices of one frame. */
	private byte[] lzw(int count) {
		int minCode = u8();
		byte[] out = new byte[count];
		// gather the data sub-blocks
		java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
		int n;
		while ((n = u8()) != 0) {
			data.write(this.d, this.p, Math.min(n, this.d.length - this.p));
			this.p += n;
		}
		byte[] in = data.toByteArray();
		int clear = 1 << minCode, end = clear + 1;
		int codeSize = minCode + 1, next = end + 1;
		short[] prefix = new short[4096];
		byte[] suffix = new byte[4096];
		byte[] stack = new byte[4097];
		for (int i = 0; i < clear; i++) {
			suffix[i] = (byte) i;
		}
		int bits = 0, buf = 0, pos = 0, o = 0, old = -1, first = 0;
		while (o < count) {
			while (bits < codeSize) {
				if (pos >= in.length) {
					return out; // short data: the rest stays empty
				}
				buf |= (in[pos++] & 0xFF) << bits;
				bits += 8;
			}
			int code = buf & ((1 << codeSize) - 1);
			buf >>>= codeSize;
			bits -= codeSize;
			if (code == clear) {
				codeSize = minCode + 1;
				next = end + 1;
				old = -1;
				continue;
			}
			if (code == end) {
				break;
			}
			if (old == -1) {
				if (code >= clear) {
					break;
				}
				out[o++] = suffix[code];
				old = code;
				first = code;
				continue;
			}
			int in2 = code, sp = 0;
			if (code >= next) { // the "KwKwK" case
				stack[sp++] = (byte) first;
				code = old;
			}
			while (code >= clear) {
				if (code >= 4096 || sp >= 4096) {
					return out;
				}
				stack[sp++] = suffix[code];
				code = prefix[code];
			}
			first = suffix[code] & 0xFF;
			stack[sp++] = (byte) first;
			while (sp > 0 && o < count) {
				out[o++] = stack[--sp];
			}
			if (next < 4096) {
				prefix[next] = (short) old;
				suffix[next] = (byte) first;
				next++;
				if (next == (1 << codeSize) && codeSize < 12) {
					codeSize++;
				}
			}
			old = in2;
		}
		return out;
	}
}
