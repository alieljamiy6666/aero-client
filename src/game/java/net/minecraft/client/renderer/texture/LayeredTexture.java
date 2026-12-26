package net.minecraft.client.renderer.texture;

import com.google.common.collect.Lists;
import java.io.InputStream;
import java.io.IOException;
import java.util.List;

import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class LayeredTexture extends AbstractTexture {
	private static final Logger LOGGER = LogManager.getLogger();
	public final List<String> layeredTextureNames;

	public LayeredTexture(String... textureNames) {
		this.layeredTextureNames = Lists.newArrayList(textureNames);
	}

	public void loadTexture(IResourceManager resourceManager) throws IOException {
		this.deleteGlTexture();
		ImageData bufferedimage = null;

		for (int i = 0, l = this.layeredTextureNames.size(); i < l; ++i) {
			String s = this.layeredTextureNames.get(i);

			try {
				if (s != null) {
					// Aero Client (Minecraft 1.20): "texture#rrggbb" is that texture tinted (leather horse armor)
					int tint = -1;
					int hashAt = s.indexOf('#');

					if (hashAt >= 0) {
						tint = Integer.parseInt(s.substring(hashAt + 1), 16);
						s = s.substring(0, hashAt);
					}

					InputStream inputstream = resourceManager.getResource(new ResourceLocation(s)).getInputStream();
					ImageData bufferedimage1 = TextureUtil.readBufferedImage(inputstream);

					if (tint >= 0) {
						int tr = tint >> 16 & 255, tg = tint >> 8 & 255, tb = tint & 255;
						int[] px = bufferedimage1.pixels;

						// (the loaded pixels are ABGR: blue in the high byte, red in the low one)
						for (int p = 0; p < px.length; ++p) {
							int c = px[p];
							px[p] = (c & 0xFF000000) | ((c >> 16 & 255) * tb / 255) << 16 | ((c >> 8 & 255) * tg / 255) << 8
									| (c & 255) * tr / 255;
						}
					}

					if (bufferedimage == null) {
						bufferedimage = new ImageData(bufferedimage1.width, bufferedimage1.height, true);
					}

					bufferedimage.drawLayer(bufferedimage1, 0, 0, bufferedimage1.width, bufferedimage1.height, 0, 0,
							bufferedimage1.width, bufferedimage1.height);
				}
			} catch (IOException ioexception) {
				LOGGER.error("Couldn't load layered image", (Throwable) ioexception);
				return;
			}
		}

		regenerateIfNotAllocated();
		TextureUtil.uploadTextureImage(this.getGlTextureId(), bufferedimage);
	}
}