package net.minecraft.client.renderer.texture;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import net.lax1dude.eaglercraft.HString;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.crash.ICrashReportDetail;
import net.minecraft.util.ReportedException;
import net.minecraft.util.ResourceLocation;
import net.optifine.Config;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TextureManager implements ITickable, IResourceManagerReloadListener {
	private static final Logger LOGGER = LogManager.getLogger();
	public static final ResourceLocation field_194008_a = new ResourceLocation("");

	private final Map<ResourceLocation, ITextureObject> mapTextureObjects = Maps.newHashMap();
	private final List<ITickable> listTickables = Lists.newArrayList();
	private final Map<String, Integer> mapTextureCounters = Maps.newHashMap();
	private final IResourceManager theResourceManager;
	// Aero Client: pictures that failed to load (often a moment with too little memory on a Chromebook) are tried
	// again a few seconds later instead of staying broken: location -> { when it failed, how many times }
	private final Map<ResourceLocation, long[]> failedTextures = Maps.newHashMap();
	private int retryTicks = 0;

	public TextureManager(IResourceManager resourceManager) {
		this.theResourceManager = resourceManager;
	}

	public void bindTexture(ResourceLocation resource) {
		int glTex;
		if (resource.cachedPointerType == ResourceLocation.CACHED_POINTER_TEXTURE) {
			TextureUtil.bindTexture(glTex = ((ITextureObject) resource.cachedPointer).getGlTextureId());
		} else {
			Object object = (ITextureObject) this.mapTextureObjects.get(resource);
			if (object == null) {
				object = new SimpleTexture(resource);
				this.loadTexture(resource, (ITextureObject) object);
			}

			resource.cachedPointer = object;
			resource.cachedPointerType = ResourceLocation.CACHED_POINTER_TEXTURE;
			TextureUtil.bindTexture(glTex = ((ITextureObject) object).getGlTextureId());
		}
//		ITextureObject itextureobject = this.mapTextureObjects.get(resource);
//
//		if (itextureobject == null) {
//			itextureobject = new SimpleTexture(resource);
//			this.loadTexture(resource, itextureobject);
//		}
//
//		TextureUtil.bindTexture(itextureobject.getGlTextureId());
	}

	public boolean loadTickableTexture(ResourceLocation textureLocation, ITickableTextureObject textureObj) {
		if (this.loadTexture(textureLocation, textureObj)) {
			this.listTickables.add(textureObj);
			return true;
		} else {
			return false;
		}
	}

	public boolean loadTexture(ResourceLocation textureLocation, ITextureObject textureObj) {
		boolean flag = true;

		try {
			textureObj.loadTexture(this.theResourceManager);
		} catch (IOException ioexception) {
			if (textureLocation != field_194008_a) {
				LOGGER.warn("Failed to load texture: {}", textureLocation, ioexception);
			}

			textureObj = TextureUtil.MISSING_TEXTURE;
			this.mapTextureObjects.put(textureLocation, textureObj);
			flag = false;
			long[] failed = this.failedTextures.get(textureLocation); // Aero Client
			this.failedTextures.put(textureLocation, new long[] { net.lax1dude.eaglercraft.EagRuntime.steadyTimeMillis(),
					failed == null ? 1 : failed[1] + 1 });
		} catch (Throwable throwable) {
			final ITextureObject textureObjf = textureObj;
			CrashReport crashreport = CrashReport.makeCrashReport(throwable, "Registering texture");
			CrashReportCategory crashreportcategory = crashreport.makeCategory("Resource location being registered");
			crashreportcategory.addCrashSection("Resource location", textureLocation);
			crashreportcategory.setDetail("Texture object class", new ICrashReportDetail<String>() {
				public String call() throws Exception {
					return textureObjf.getClass().getName();
				}
			});
			throw new ReportedException(crashreport);
		}

		textureLocation.cachedPointer = textureObj;
		this.mapTextureObjects.put(textureLocation, textureObj);
		if (flag && !this.failedTextures.isEmpty()) {
			this.failedTextures.remove(textureLocation); // Aero Client: it worked this time
		}
		return flag;
	}

	public ITextureObject getTexture(ResourceLocation textureLocation) {
		if (textureLocation.cachedPointerType == ResourceLocation.CACHED_POINTER_TEXTURE) {
			return (ITextureObject) textureLocation.cachedPointer;
		} else {
			textureLocation.cachedPointerType = ResourceLocation.CACHED_POINTER_TEXTURE;
			return (ITextureObject) (textureLocation.cachedPointer = this.mapTextureObjects.get(textureLocation));
		}
	}

	public ResourceLocation getDynamicTextureLocation(String name, ITextureObject texture) {
		Integer integer = this.mapTextureCounters.get(name);

		if (integer == null) {
			integer = Integer.valueOf(1);
		} else {
			integer = integer.intValue() + 1;
		}

		this.mapTextureCounters.put(name, integer);
		ResourceLocation resourcelocation = new ResourceLocation(
				HString.format("dynamic/%s_%d", new Object[] { name, integer }));
		this.loadTexture(resourcelocation, texture);
		return resourcelocation;
	}

	public void tick() {
		for (int i = 0; i < this.listTickables.size(); i++) {
			this.listTickables.get(i).tick();
		}
		// Aero Client: every few seconds, let pictures that failed load again (up to 6 tries each)
		if (!this.failedTextures.isEmpty() && ++this.retryTicks % 80 == 0) {
			long now = net.lax1dude.eaglercraft.EagRuntime.steadyTimeMillis();
			Iterator<Entry<ResourceLocation, long[]>> it = this.failedTextures.entrySet().iterator();
			while (it.hasNext()) {
				Entry<ResourceLocation, long[]> e = it.next();
				if (e.getValue()[1] > 6) {
					it.remove();
				} else if (now - e.getValue()[0] > 3000L && this.mapTextureObjects.get(e.getKey()) == TextureUtil.MISSING_TEXTURE) {
					this.mapTextureObjects.remove(e.getKey());
					e.getKey().cachedPointer = null;
					e.getKey().cachedPointerType = 0;
				}
			}
		}
	}

	public void deleteTexture(ResourceLocation textureLocation) {
		ITextureObject itextureobject = this.getTexture(textureLocation);

		if (itextureobject != null) {
			TextureUtil.deleteTexture(itextureobject.getGlTextureId());
		}
	}

	public void onResourceManagerReload(IResourceManager resourceManager) {
		Config.dbg("*** Reloading textures ***");
        Config.log("Resource packs: " + Config.getResourcePackNames());
		
        Iterator iterator = this.mapTextureObjects.keySet().iterator();

        while (iterator.hasNext()) {
            ResourceLocation resourcelocation = (ResourceLocation)iterator.next();
            String s = resourcelocation.getResourcePath();

            if (s.startsWith("mcpatcher/") || s.startsWith("optifine/")) {
                ITextureObject itextureobject = this.mapTextureObjects.get(resourcelocation);

                if (itextureobject instanceof AbstractTexture) {
                    AbstractTexture abstracttexture = (AbstractTexture)itextureobject;
                    abstracttexture.deleteGlTexture();
                }

                iterator.remove();
            }
        }

        Iterator<Entry<ResourceLocation, ITextureObject>> iterator1 = this.mapTextureObjects.entrySet().iterator();

        while (iterator1.hasNext()) {
            Entry<ResourceLocation, ITextureObject> entry = (Entry)iterator1.next();
            ITextureObject itextureobject1 = entry.getValue();

            if (itextureobject1 == TextureUtil.MISSING_TEXTURE) {
                iterator1.remove();
            } else {
                this.loadTexture(entry.getKey(), itextureobject1);
            }
        }
	}
}