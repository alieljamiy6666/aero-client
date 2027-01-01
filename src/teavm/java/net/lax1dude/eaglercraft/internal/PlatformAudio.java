package net.lax1dude.eaglercraft.internal;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.dom.events.EventListener;
import org.teavm.jso.typedarrays.ArrayBuffer;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.webaudio.AudioBuffer;
import org.teavm.jso.webaudio.AudioBufferSourceNode;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioListener;
import org.teavm.jso.webaudio.DecodeErrorCallback;
import org.teavm.jso.webaudio.DecodeSuccessCallback;
import org.teavm.jso.webaudio.GainNode;
import org.teavm.jso.webaudio.MediaEvent;
import org.teavm.jso.webaudio.MediaStream;
import org.teavm.jso.webaudio.MediaStreamAudioDestinationNode;
import org.teavm.jso.webaudio.PannerNode;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.teavm.JOrbisAudioBufferDecoder;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMClientConfigAdapter;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils;
import net.minecraft.util.math.MathHelper;

/**
 * Copyright (c) 2022-2024 lax1dude. All Rights Reserved.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * 
 */
public class PlatformAudio {
	
	static final Logger logger = LogManager.getLogger("BrowserAudio");
	
	static AudioContext audioctx = null;
	static MediaStreamAudioDestinationNode recDestNode = null;
	static MediaStream recDestMediaStream = null;
	static AudioBuffer silence = null;
	static AudioBufferSourceNode recDestSilenceNode = null;
	static GainNode micRecGain = null;
	static GainNode gameRecGain = null;
	private static final Map<String, BrowserAudioResource> soundCache = new HashMap<>();
	private static final List<BrowserAudioHandle> activeSounds = new LinkedList<>();

	private static long cacheFreeTimer = 0l;
	private static long activeFreeTimer = 0l;
	private static boolean oggSupport = false;
	private static boolean loadViaAudioBufferSupport = false;
	private static boolean loadViaWAV32FSupport = false;
	private static boolean loadViaWAV16Support = false;
	
	protected static class BrowserAudioResource implements IAudioResource {
		
		protected AudioBuffer buffer;
		protected long cacheHit = 0l;
		
		protected BrowserAudioResource(AudioBuffer buffer) {
			this.buffer = buffer;
		}
		
	}
	
	protected static class BrowserAudioHandle implements IAudioHandle, EventListener<MediaEvent> {
		
		protected final BrowserAudioResource resource;
		protected AudioBufferSourceNode source;
		protected final PannerNode panner;
		protected final GainNode gain;
		protected float pitch;
		protected boolean repeat;
		protected boolean isPaused = false;
		protected boolean isEnded = false;
		protected boolean isDisposed = false;
		/** Aero Client: Sound Physics, this sound's muffling filter and its send to the room echo (or null). */
		protected JSObject aeroFx = null;
		
		public BrowserAudioHandle(BrowserAudioResource resource, AudioBufferSourceNode source, PannerNode panner,
				GainNode gain, float pitch, boolean repeat) {
			this.resource = resource;
			this.source = source;
			this.panner = panner;
			this.gain = gain;
			this.pitch = pitch;
			this.repeat = repeat;
			TeaVMUtils.addEventListener(source, "ended", this);
		}

		@Override
		public void pause(boolean setPaused) {
			if(setPaused) {
				if(!isPaused) {
					isPaused = true;
					source.getPlaybackRate().setValue(0.0f);
				}
			}else {
				if(isPaused) {
					isPaused = false;
					source.getPlaybackRate().setValue(pitch);
				}
			}
		}

		@Override
		public void repeat(boolean en) {
			repeat = en;
			if(!isEnded) {
				source.setLoop(en);
			}
		}

		@Override
		public void restart() {
			if(isEnded) {
				isEnded = false;
				isPaused = false;
				AudioBufferSourceNode src = audioctx.createBufferSource();
				resource.cacheHit = PlatformRuntime.steadyTimeMillis();
				src.setBuffer(resource.buffer);
				src.getPlaybackRate().setValue(pitch);
				src.setLoop(repeat);
				source.disconnect();
				src.connect(panner == null ? gain : panner);
				if(isDisposed) {
					isDisposed = false;
					activeSounds.add(this);
					gain.connect(audioctx.getDestination());
					if(gameRecGain != null) {
						gain.connect(gameRecGain);
					}
				}
				source = src;
				source.start();
			}else {
				isPaused = false;
				source.getPlaybackRate().setValue(pitch);
				source.start(0.0);
			}
		}

		@Override
		public void move(float x, float y, float z) {
			if(panner != null) {
				panner.setPosition(x, y, z);
			}
		}

		@Override
		public void pitch(float f) {
			pitch = f;
			if(!isPaused) {
				source.getPlaybackRate().setValue(pitch);
			}
		}

		@Override
		public void gain(float f) {
			if(panner != null) {
				float v1 = f * 16.0f;
				if(v1 < 16.0f) v1 = 16.0f;
				panner.setMaxDistance(v1);
			}
			float v2 = f;
			if(v2 > 1.0f) v2 = 1.0f;
			gain.getGain().setValue(v2);
		}

		@Override
		public void end() {
			if(!isEnded) {
				isEnded = true;
				source.stop();
			}
		}

		@Override
		public boolean shouldFree() {
			return isEnded;
		}

		@Override
		public void handleEvent(MediaEvent evt) {
			isEnded = true;
		}
		
		private void dispose() {
			if(!isDisposed) {
				isDisposed = true;
				gain.disconnect();
				if(aeroFx != null) {
					aeroFxRelease(aeroFx);
				}
			}
		}
	}
	
	static void initialize() {
		oggSupport = false;
		loadViaAudioBufferSupport = false;
		loadViaWAV32FSupport = false;
		loadViaWAV16Support = false;
		
		try {
			audioctx = AudioContext.create();
		}catch(Throwable t) {
			audioctx = null;
			logger.error("Could not initialize audio context!");
			logger.error(t);
			return;
		}
		
		detectOGGSupport();
		
		if(!oggSupport) {
			loadViaAudioBufferSupport = detectLoadViaAudioBufferSupport(audioctx);
			if(!loadViaAudioBufferSupport) {
				logger.warn("Missing AudioContext buffer from Float32Array support, attempting to use WAV files as a container to load raw PCM data");
				detectWAVFallbackSupport();
				if(!loadViaWAV32FSupport && !loadViaWAV16Support) {
					try {
						audioctx.close();
					}catch(Throwable t) {
					}
					audioctx = null;
					logger.error("Audio context is missing some required features!");
				}
			}
		}
		
		PlatformInput.clearEvenBuffers();
		
	}

	@JSBody(params = { "ctx" }, script = "var tmpBuf = ctx.createBuffer(2, 16, 16000); return (typeof tmpBuf.copyToChannel === \"function\");")
	private static native boolean detectLoadViaAudioBufferSupport(AudioContext ctx);

	private static void detectOGGSupport() {
		if(((TeaVMClientConfigAdapter)PlatformRuntime.getClientConfigAdapter()).isUseJOrbisAudioDecoderTeaVM()) {
			logger.info("Note: Using embedded JOrbis OGG decoder");
			oggSupport = false;
		}else {
			byte[] fileData = EagRuntime.getRequiredResourceBytes("/assets/eagler/audioctx_test_ogg.dat");
			try {
				Int8Array arr = Int8Array.create(fileData.length);
				arr.set(TeaVMUtils.unwrapByteArray(fileData), 0);
				AudioBuffer buffer = decodeAudioBrowserAsync(arr.getBuffer(), null);
				if(buffer == null || buffer.getLength() == 0) {
					throw new RuntimeException();
				}
				oggSupport = true;
			}catch(Throwable t) {
				oggSupport = false;
				logger.error("OGG file support detected as false! Using embedded JOrbis OGG decoder");
			}
		}
	}

	private static void detectWAVFallbackSupport() {
		byte[] fileData = EagRuntime.getRequiredResourceBytes("/assets/eagler/audioctx_test_wav32f.dat");
		
		try {
			Int8Array arr = Int8Array.create(fileData.length);
			arr.set(TeaVMUtils.unwrapByteArray(fileData), 0);
			AudioBuffer buffer = decodeAudioBrowserAsync(arr.getBuffer(), null);
			if(buffer == null || buffer.getLength() == 0) {
				throw new RuntimeException();
			}
			loadViaWAV32FSupport = true;
			return;
		}catch(Throwable t) {
			loadViaWAV32FSupport = false;
			logger.error("Could not load a 32-bit floating point WAV file, trying to use 16-bit integers");
		}
		
		fileData = EagRuntime.getRequiredResourceBytes("/assets/eagler/audioctx_test_wav16.dat");
		
		try {
			Int8Array arr = Int8Array.create(fileData.length);
			arr.set(TeaVMUtils.unwrapByteArray(fileData), 0);
			AudioBuffer buffer = decodeAudioBrowserAsync(arr.getBuffer(), null);
			if(buffer == null || buffer.getLength() == 0) {
				throw new RuntimeException();
			}
			loadViaWAV16Support = true;
			return;
		}catch(Throwable t) {
			loadViaWAV16Support = false;
			logger.error("Could not load a 16-bit integer WAV file, this browser is not supported");
		}
	}

	static MediaStream initRecordingStream(float gameVol, float micVol) {
		if(recDestMediaStream != null) {
			return recDestMediaStream;
		}
		try {
			if(silence == null) {
				silence = audioctx.createBuffer(1, 1, 48000);
				silence.copyToChannel(new float[] { 0 }, 0);
			}
			recDestNode = audioctx.createMediaStreamDestination();
			recDestSilenceNode = audioctx.createBufferSource();
			recDestSilenceNode.setBuffer(silence);
			recDestSilenceNode.setLoop(true);
			recDestSilenceNode.start();
			recDestSilenceNode.connect(recDestNode);
			gameRecGain = audioctx.createGain();
			gameRecGain.getGain().setValue(gameVol);
			for(BrowserAudioHandle handle : activeSounds) {
				try {
					handle.gain.connect(gameRecGain);
				}catch(Throwable t) {
				}
			}
			gameRecGain.connect(recDestNode);
			recDestMediaStream = recDestNode.getStream();
			return recDestMediaStream;
		}catch(Throwable t) {
			destroyRecordingStream();
			throw t;
		}
	}

	static void destroyRecordingStream() {
		if(recDestSilenceNode != null) {
			try {
				recDestSilenceNode.disconnect();
			}catch(Throwable t) {
			}
			recDestSilenceNode = null;
		}
		if(micRecGain != null) {
			try {
				micRecGain.disconnect();
			}catch(Throwable t) {
			}
			micRecGain = null;
		}
		if(gameRecGain != null) {
			try {
				gameRecGain.disconnect();
			}catch(Throwable t) {
			}
			for(BrowserAudioHandle handle : activeSounds) {
				try {
					handle.gain.disconnect(gameRecGain);
				}catch(Throwable t) {
				}
			}
			gameRecGain = null;
		}
		recDestNode = null;
		recDestMediaStream = null;
	}

	public static IAudioResource loadAudioData(String filename, boolean holdInCache) {
		BrowserAudioResource buffer = soundCache.get(filename);
		if(buffer == null) {
			byte[] file = PlatformAssets.getResourceBytes(filename);
			if(file == null) return null;
			buffer = new BrowserAudioResource(decodeAudioData(file, filename));
			if(holdInCache) {
				soundCache.put(filename, buffer);
			}
		}
		if(buffer.buffer != null) {
			buffer.cacheHit = PlatformRuntime.steadyTimeMillis();
			return buffer;
		}else {
			return null;
		}
	}

	public static IAudioResource loadAudioDataNew(String filename, boolean holdInCache, IAudioCacheLoader loader) {
		BrowserAudioResource buffer = soundCache.get(filename);
		if(buffer == null) {
			byte[] file = loader.loadFile(filename);
			if(file == null) return null;
			buffer = new BrowserAudioResource(decodeAudioData(file, filename));
			if(holdInCache) {
				soundCache.put(filename, buffer);
			}
		}
		if(buffer.buffer != null) {
			buffer.cacheHit = PlatformRuntime.steadyTimeMillis();
			return buffer;
		}else {
			return null;
		}
	}
	
	private static AudioBuffer decodeAudioData(byte[] data, String errorFileName) {
		if(data == null) {
			return null;
		}
		if(oggSupport) {
			// browsers complain if we don't copy the array
			Int8Array arr = Int8Array.create(data.length);
			arr.set(TeaVMUtils.unwrapByteArray(data), 0);
			return decodeAudioBrowserAsync(arr.getBuffer(), errorFileName);
		}else {
			if(data.length > 4 && data[0] == (byte)0x4F && data[1] == (byte)0x67 && data[2] == (byte)0x67 && data[3] == (byte)0x53) {
				return JOrbisAudioBufferDecoder.decodeAudioJOrbis(audioctx, data, errorFileName,
						loadViaAudioBufferSupport ? JOrbisAudioBufferDecoder.LOAD_VIA_AUDIOBUFFER
								: (loadViaWAV32FSupport ? JOrbisAudioBufferDecoder.LOAD_VIA_WAV32F
										: JOrbisAudioBufferDecoder.LOAD_VIA_WAV16));
			} else {
				Int8Array arr = Int8Array.create(data.length);
				arr.set(TeaVMUtils.unwrapByteArray(data), 0);
				return decodeAudioBrowserAsync(arr.getBuffer(), errorFileName);
			}
		}
	}
	
	@Async
	public static native AudioBuffer decodeAudioBrowserAsync(ArrayBuffer buffer, String errorFileName);
	
	private static void decodeAudioBrowserAsync(ArrayBuffer buffer, final String errorFileName, final AsyncCallback<AudioBuffer> cb) {
		audioctx.decodeAudioData(buffer, new DecodeSuccessCallback() {
			@Override
			public void onSuccess(AudioBuffer decodedData) {
				cb.complete(decodedData);
			}
		}, new DecodeErrorCallback() {
			@Override
			public void onError(JSObject error) {
				if(errorFileName != null) {
					logger.error("Could not load audio: {}", errorFileName);
				}
				cb.complete(null);
			}
		});
	}

	public static void clearAudioCache() {
		long millis = PlatformRuntime.steadyTimeMillis();
		if(millis - cacheFreeTimer > 30000l) {
			cacheFreeTimer = millis;
			Iterator<BrowserAudioResource> itr = soundCache.values().iterator();
			while(itr.hasNext()) {
				if(millis - itr.next().cacheHit > 600000l) { // 10 minutes
					itr.remove();
				}
			}
		}
		if(millis - activeFreeTimer > 700l) {
			activeFreeTimer = millis;
			Iterator<BrowserAudioHandle> itr = activeSounds.iterator();
			while(itr.hasNext()) {
				BrowserAudioHandle h = itr.next();
				if(h.shouldFree()) {
					itr.remove();
					h.dispose();
				}
			}
		}
	}

	public static void flushAudioCache() {
		soundCache.clear();
		Iterator<BrowserAudioHandle> itr = activeSounds.iterator();
		while(itr.hasNext()) {
			itr.next().dispose();
		}
		activeSounds.clear();
	}
	
	public static boolean available() {
		return audioctx != null;
	}
	
	public static IAudioHandle beginPlayback(IAudioResource track, float x, float y, float z,
			float volume, float pitch, boolean repeat) {
		BrowserAudioResource internalTrack = (BrowserAudioResource) track;
		internalTrack.cacheHit = PlatformRuntime.steadyTimeMillis();
		
		AudioBufferSourceNode src = audioctx.createBufferSource();
		src.setBuffer(internalTrack.buffer);
		src.getPlaybackRate().setValue(pitch);
		src.setLoop(repeat);
		
		PannerNode panner = audioctx.createPanner();
		panner.setPosition(x, y, z);
		float v1 = volume * 16.0f;
		if(v1 < 16.0f) v1 = 16.0f;
		panner.setMaxDistance(v1);
		panner.setRolloffFactor(1.0f);
		panner.setDistanceModel("linear");
		panner.setPanningModel("HRTF");
		panner.setConeInnerAngle(360.0f);
		panner.setConeOuterAngle(0.0f);
		panner.setConeOuterGain(0.0f);
		panner.setOrientation(0.0f, 1.0f, 0.0f);
		
		GainNode gain = audioctx.createGain();
		float v2 = volume;
		if(v2 > 1.0f) v2 = 1.0f;
		gain.getGain().setValue(v2);
		
		src.connect(panner);
		panner.connect(gain);
		gain.connect(audioctx.getDestination());
		if(gameRecGain != null) {
			gain.connect(gameRecGain);
		}
		JSObject aeroFx = null;
		if(aeroPhysics) { // Aero Client: Sound Physics (muffled behind walls, echo in caves)
			try {
				aeroFx = aeroFxInsert(audioctx, panner, gain, aeroEchoBus());
			}catch(Throwable t) {
				aeroFx = null;
			}
		}

		src.start();
		
		BrowserAudioHandle ret = new BrowserAudioHandle(internalTrack, src, panner, gain, pitch, repeat);
		ret.aeroFx = aeroFx;
		activeSounds.add(ret);
		return ret;
	}

	public static IAudioHandle beginPlaybackStatic(IAudioResource track, float volume, float pitch, boolean repeat) {
		BrowserAudioResource internalTrack = (BrowserAudioResource) track;
		internalTrack.cacheHit = PlatformRuntime.steadyTimeMillis();
		
		AudioBufferSourceNode src = audioctx.createBufferSource();
		src.setBuffer(internalTrack.buffer);
		src.getPlaybackRate().setValue(pitch);
		src.setLoop(repeat);
		
		GainNode gain = audioctx.createGain();
		float v2 = volume;
		if(v2 > 1.0f) v2 = 1.0f;
		gain.getGain().setValue(v2);
		
		src.connect(gain);
		gain.connect(audioctx.getDestination());
		if(gameRecGain != null) {
			gain.connect(gameRecGain);
		}
		
		src.start();
		
		BrowserAudioHandle ret = new BrowserAudioHandle(internalTrack, src, null, gain, pitch, repeat);
		activeSounds.add(ret);
		return ret;
	}

	// ---------------- Aero Client: Sound Physics (our own code) ----------------

	private static boolean aeroPhysics = false;
	private static JSObject aeroEcho = null;

	/** Turns Sound Physics on or off (for sounds that start from now on). */
	public static void aeroSetSoundPhysics(boolean on) {
		aeroPhysics = on && audioctx != null;
		if(!on) {
			aeroSetRoom(0.0f);
		}
	}

	/** How much this sound is muffled (0 clear .. 1 behind lots of blocks). */
	public static void aeroSetOcclusion(IAudioHandle handle, float amount) {
		if(audioctx != null && handle instanceof BrowserAudioHandle) {
			JSObject fx = ((BrowserAudioHandle) handle).aeroFx;
			if(fx != null) {
				double clear = 1.0 - Math.max(0.0, Math.min(1.0, amount));
				aeroFxMuffle(audioctx, fx, (float) (300.0 + 21700.0 * clear * clear * clear));
			}
		}
	}

	/** How much room echo there is (0 outside .. about 0.6 in a big cave). */
	public static void aeroSetRoom(float wet) {
		if(audioctx != null && aeroEcho != null) {
			aeroEchoLevel(audioctx, aeroEcho, Math.max(0.0f, Math.min(1.0f, wet)));
		}
	}

	private static JSObject aeroEchoBus() {
		if(aeroEcho == null) {
			aeroEcho = aeroEchoMake(audioctx, gameRecGain);
		}
		return aeroEcho;
	}

	@JSBody(params = { "fxContext", "fxRecord" }, script = "var fxRate = fxContext.sampleRate; var fxLen = Math.floor(fxRate * 2.4); "
			+ "var fxBuf = fxContext.createBuffer(2, fxLen, fxRate); "
			+ "for (var fxCh = 0; fxCh < 2; fxCh++) { var fxData = fxBuf.getChannelData(fxCh); "
			+ "for (var fxI = 0; fxI < fxLen; fxI++) { fxData[fxI] = (Math.random() * 2 - 1) * Math.pow(1 - fxI / fxLen, 3.5); } } "
			+ "var fxConv = fxContext.createConvolver(); fxConv.buffer = fxBuf; "
			+ "var fxWet = fxContext.createGain(); fxWet.gain.value = 0; fxConv.connect(fxWet); fxWet.connect(fxContext.destination); "
			+ "if (fxRecord) { fxWet.connect(fxRecord); } "
			+ "return { input: fxConv, wet: fxWet };")
	private static native JSObject aeroEchoMake(AudioContext fxContext, JSObject fxRecord);

	@JSBody(params = { "fxContext", "fxEcho", "fxLevel" }, script = "fxEcho.wet.gain.setTargetAtTime(fxLevel, fxContext.currentTime, 0.35);")
	private static native void aeroEchoLevel(AudioContext fxContext, JSObject fxEcho, float fxLevel);

	@JSBody(params = { "fxContext", "fxPanner", "fxGain", "fxEcho" }, script = "var fxFilter = fxContext.createBiquadFilter(); "
			+ "fxFilter.type = 'lowpass'; fxFilter.frequency.value = 22000; fxFilter.Q.value = 0.7; "
			+ "fxPanner.disconnect(); fxPanner.connect(fxFilter); fxFilter.connect(fxGain); "
			+ "var fxSend = fxContext.createGain(); fxSend.gain.value = 1.0; fxGain.connect(fxSend); "
			+ "if (fxEcho) { fxSend.connect(fxEcho.input); } "
			+ "return { filter: fxFilter, send: fxSend };")
	private static native JSObject aeroFxInsert(AudioContext fxContext, PannerNode fxPanner, GainNode fxGain, JSObject fxEcho);

	@JSBody(params = { "fxContext", "fxAll", "fxHz" }, script = "fxAll.filter.frequency.setTargetAtTime(fxHz, fxContext.currentTime, 0.04);")
	private static native void aeroFxMuffle(AudioContext fxContext, JSObject fxAll, float fxHz);

	@JSBody(params = { "fxAll" }, script = "try { fxAll.send.disconnect(); } catch (fxError) { }")
	private static native void aeroFxRelease(JSObject fxAll);

	/** Aero Client: Ambience, a cricket chirp made on the spot (there's no cricket sound in the game). */
	public static void aeroCricket(float volume, float pan) {
		if(audioctx != null && volume > 0.0f) {
			aeroCricketImpl(audioctx, volume, pan, aeroEcho);
		}
	}

	@JSBody(params = { "ckContext", "ckVolume", "ckPan", "ckEcho" }, script = "var ckNow = ckContext.currentTime + 0.02; "
			+ "var ckOut = ckContext.createGain(); ckOut.gain.value = 1; "
			+ "var ckPanner = ckContext.createStereoPanner ? ckContext.createStereoPanner() : null; "
			+ "if (ckPanner) { ckPanner.pan.value = ckPan; ckOut.connect(ckPanner); ckPanner.connect(ckContext.destination); } "
			+ "else { ckOut.connect(ckContext.destination); } "
			+ "if (ckEcho) { var ckSend = ckContext.createGain(); ckSend.gain.value = 0.4; ckOut.connect(ckSend); ckSend.connect(ckEcho.input); } "
			+ "var ckPitch = 4100 + Math.random() * 600; var ckCount = 2 + Math.floor(Math.random() * 3); "
			+ "for (var ckI = 0; ckI < ckCount; ckI++) { var ckStart = ckNow + ckI * 0.085; "
			+ "var ckOsc = ckContext.createOscillator(); ckOsc.type = 'sine'; ckOsc.frequency.value = ckPitch; "
			+ "var ckEnv = ckContext.createGain(); ckEnv.gain.setValueAtTime(0, ckStart); "
			+ "ckEnv.gain.linearRampToValueAtTime(ckVolume * 0.08, ckStart + 0.006); "
			+ "ckEnv.gain.exponentialRampToValueAtTime(0.0001, ckStart + 0.05); "
			+ "ckOsc.connect(ckEnv); ckEnv.connect(ckOut); ckOsc.start(ckStart); ckOsc.stop(ckStart + 0.06); }")
	private static native void aeroCricketImpl(AudioContext ckContext, float ckVolume, float ckPan, JSObject ckEcho);

	public static void setListener(float x, float y, float z, float pitchDegrees, float yawDegrees) {
		float var2 = MathHelper.cos(-yawDegrees * 0.017453292F);
		float var3 = MathHelper.sin(-yawDegrees * 0.017453292F);
		float var4 = -MathHelper.cos(pitchDegrees * 0.017453292F);
		float var5 = MathHelper.sin(pitchDegrees * 0.017453292F);
		AudioListener l = audioctx.getListener();
		l.setPosition(x, y, z);
		l.setOrientation(-var3 * var4, -var5, -var2 * var4, 0.0f, 1.0f, 0.0f);
	}

	static void destroy() {
		flushAudioCache();
		if(audioctx != null) {
			audioctx.close();
			audioctx = null;
			recDestNode = null;
			recDestMediaStream = null;
			silence = null;
			recDestSilenceNode = null;
			micRecGain = null;
			gameRecGain = null;
		}
	}
	
}