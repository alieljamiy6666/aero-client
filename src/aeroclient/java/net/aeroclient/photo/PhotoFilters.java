package net.aeroclient.photo;

/**
 * Looks for Photo Mode pictures, worked on the picture itself (RGB bytes, top row first), so they're the same in
 * the saved file as in the preview. Frames add a border around the picture.
 */
public final class PhotoFilters {

	public static final String[] FILTERS = { "None", "Warm", "Cool", "Black & White", "Old Photo", "Vivid", "Dreamy" };
	public static final String[] FRAMES = { "None", "White Border", "Instant Photo", "Movie" };

	private PhotoFilters() {
	}

	/** A copy of the picture with the filter and the vignette (darker corners) on. */
	public static byte[] apply(byte[] src, int w, int h, int filter, boolean vignette) {
		byte[] out = new byte[src.length];
		float cx = w / 2.0F, cy = h / 2.0F, maxD = cx * cx + cy * cy;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int i = (y * w + x) * 3;
				float r = src[i] & 0xFF, g = src[i + 1] & 0xFF, b = src[i + 2] & 0xFF;
				float lum = 0.299F * r + 0.587F * g + 0.114F * b;
				switch (filter) {
				case 1: // warm
					r = r * 1.08F + 12;
					g = g * 1.02F + 4;
					b = b * 0.88F;
					break;
				case 2: // cool
					r = r * 0.9F;
					g = g * 1.0F + 2;
					b = b * 1.1F + 14;
					break;
				case 3: // black and white, with a little more contrast
					r = g = b = (lum - 128) * 1.1F + 128;
					break;
				case 4: // old photo (sepia)
					r = lum * 1.07F + 20;
					g = lum * 0.87F + 10;
					b = lum * 0.62F;
					break;
				case 5: // vivid: more color and contrast
					r = lum + (r - lum) * 1.45F;
					g = lum + (g - lum) * 1.45F;
					b = lum + (b - lum) * 1.45F;
					r = (r - 128) * 1.1F + 128;
					g = (g - 128) * 1.1F + 128;
					b = (b - 128) * 1.1F + 128;
					break;
				case 6: // dreamy: soft and bright, a little pink
					r = r * 0.8F + 60;
					g = g * 0.78F + 50;
					b = b * 0.8F + 62;
					break;
				default:
					break;
				}
				if (vignette) {
					float dx = x - cx, dy = y - cy, k = 1.0F - 0.45F * (dx * dx + dy * dy) / maxD;
					r *= k;
					g *= k;
					b *= k;
				}
				out[i] = clamp(r);
				out[i + 1] = clamp(g);
				out[i + 2] = clamp(b);
			}
		}
		return out;
	}

	private static byte clamp(float v) {
		return (byte) (v < 0 ? 0 : v > 255 ? 255 : (int) v);
	}

	/** The size of the picture with a frame: {width, height, left, top} (where the picture goes inside). */
	public static int[] framed(int w, int h, int frame) {
		int m = Math.max(8, Math.min(w, h) / 30);
		switch (frame) {
		case 1:
			return new int[] { w + 2 * m, h + 2 * m, m, m };
		case 2: // the bottom is thicker, like an instant camera's photo
			return new int[] { w + 2 * m, h + 5 * m, m, m };
		case 3: // black bars above and below, like a wide movie
			return new int[] { w, h, 0, 0 };
		default:
			return new int[] { w, h, 0, 0 };
		}
	}

	/** Puts the frame around the picture (or the movie bars on it). */
	public static byte[] frame(byte[] src, int w, int h, int frame) {
		if (frame == 0) {
			return src;
		}
		int[] f = framed(w, h, frame);
		if (frame == 3) {
			byte[] out = src.clone();
			int bar = h / 8;
			java.util.Arrays.fill(out, 0, bar * w * 3, (byte) 0);
			java.util.Arrays.fill(out, (h - bar) * w * 3, h * w * 3, (byte) 0);
			return out;
		}
		byte[] out = new byte[f[0] * f[1] * 3];
		java.util.Arrays.fill(out, (byte) 0xF6); // warm white paper
		for (int y = 0; y < h; y++) {
			System.arraycopy(src, y * w * 3, out, ((y + f[3]) * f[0] + f[2]) * 3, w * 3);
		}
		return out;
	}
}
