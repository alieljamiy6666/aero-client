// Aero Client VR: the browser side (WebXR). Works on Meta Quest 2, 3 and 3S in the Quest Browser (and other
// WebXR headsets). It starts the headset view from a real tap (browsers only allow that), reads where your head,
// eyes and controllers are every frame, and puts the two pictures the game draws (one per eye) on the headset.
// Our own code. The game (Java) talks to it through window.aeroVR.
(function () {
	"use strict";
	if (window.aeroVR) {
		return;
	}
	var xr = navigator.xr || null;
	// the numbers the game reads each frame (see VR.java for what each place means)
	var DATA_SIZE = 256;
	var data = new Float32Array(DATA_SIZE);
	var st = {
		supported: false, session: null, space: null, layer: null, gl: null, waiter: null, inFrame: false,
		views: [], copies: [null, null], copyW: [0, 0], copyH: [0, 0], fresh: [false, false], hasCopy: [false, false],
		scale: -1, nativeEye: 0, frames: 0, starting: false, lastError: "", sources: [null, null], button: null, prompt: null, ended: 0,
		onTime: 0, late: 0
	};

	// ---------------- which headset (a Quest 3S says "Quest 3" like a Quest 3: VR tells them apart) ----------------

	function model() {
		var ua = navigator.userAgent || "", remembered = "";
		try { remembered = localStorage.getItem("aero.vrModel") || ""; } catch (e) { }
		if (/Quest Pro/.test(ua)) return "Meta Quest Pro";
		if (/Quest 3/.test(ua)) return /^Meta Quest 3S?$/.test(remembered) ? remembered : "Meta Quest 3 or 3S";
		if (/Quest 2/.test(ua)) return "Meta Quest 2";
		if (/Quest/.test(ua)) return "Meta Quest";
		return /Pico/i.test(ua) ? "Pico" : "";
	}

	/** Sharpness for this headset when it's on Auto: a little lower on a Quest 2 so it stays smooth. */
	function autoScale() {
		var m = model();
		return m === "Meta Quest 2" ? 0.6 : m === "Meta Quest 3" ? 0.8 : m === "Meta Quest Pro" ? 0.75 : 0.7;
	}

	function detectModel(session, layer, scale) {
		try {
			var nat = window.XRWebGLLayer && XRWebGLLayer.getNativeFramebufferScaleFactor ? XRWebGLLayer.getNativeFramebufferScaleFactor(session) : 0;
			if (nat > 0) {
				st.nativeEye = Math.round(layer.framebufferWidth / 2 / scale * nat); // 2064 across on a Quest 3, 1832 on a 3S or 2
				if (/Quest 3/.test(navigator.userAgent || "")) {
					localStorage.setItem("aero.vrModel", st.nativeEye >= 1950 ? "Meta Quest 3" : "Meta Quest 3S");
				}
			}
		} catch (e) { }
	}

	function check() {
		if (!xr || !xr.isSessionSupported) {
			return;
		}
		xr.isSessionSupported("immersive-vr").then(function (ok) {
			st.supported = !!ok;
			if (st.supported && /OculusBrowser|Quest|Pico/i.test(navigator.userAgent)) {
				showButton(true); // on a headset, the Enter VR button is there from the start
			}
		}).catch(function () { st.supported = false; });
	}

	// ---------------- the Enter VR button (a real tap) ----------------

	function makeButton() {
		if (st.button) {
			return st.button;
		}
		var b = document.createElement("button");
		b.type = "button";
		b.textContent = "Enter VR";
		b.setAttribute("aria-label", "Enter VR");
		b.style.cssText = "position:fixed;right:18px;bottom:44px;z-index:2147483600;padding:12px 20px;border:0;border-radius:14px;"
			+ "background:#38bdf8;color:#0b1220;font:700 16px system-ui,sans-serif;box-shadow:0 6px 24px rgba(0,0,0,.45);cursor:pointer;display:none";
		b.addEventListener("click", function (e) {
			e.preventDefault();
			e.stopPropagation();
			start();
		});
		document.body.appendChild(b);
		st.button = b;
		return b;
	}

	function showButton(show) {
		if (!document.body) {
			return;
		}
		var b = makeButton();
		b.style.display = show && st.supported && !st.session ? "block" : "none";
	}

	/** A big "Put on your headset" box with the Enter VR button in the middle (from the game's Enter VR). */
	function showPrompt(show) {
		if (!show) {
			if (st.prompt) {
				st.prompt.style.display = "none";
			}
			return;
		}
		if (!st.prompt) {
			var box = document.createElement("div");
			box.style.cssText = "position:fixed;inset:0;z-index:2147483601;display:flex;align-items:center;justify-content:center;"
				+ "background:rgba(6,10,18,.82);font-family:system-ui,sans-serif;color:#e5eefb";
			var card = document.createElement("div");
			card.style.cssText = "background:#121a27;border:1px solid #243247;border-radius:20px;padding:26px 30px;max-width:420px;text-align:center";
			var h = document.createElement("div");
			h.textContent = "Play in VR";
			h.style.cssText = "font-size:22px;font-weight:800;margin-bottom:8px";
			var p = document.createElement("div");
			p.textContent = st.supported ? "Tap Enter VR to see the game in your headset." : "This browser can't show VR. Open Aero Client in your headset's browser (like the Quest Browser).";
			p.style.cssText = "font-size:15px;line-height:1.45;color:#b8c6da;margin-bottom:18px";
			var go = document.createElement("button");
			go.type = "button";
			go.textContent = "Enter VR";
			go.style.cssText = "padding:12px 26px;border:0;border-radius:14px;background:#38bdf8;color:#0b1220;font:700 17px system-ui,sans-serif;cursor:pointer;margin:4px";
			go.addEventListener("click", function (e) { e.preventDefault(); showPrompt(false); start(); });
			var no = document.createElement("button");
			no.type = "button";
			no.textContent = "Not now";
			no.style.cssText = "padding:12px 22px;border:1px solid #2b3a52;border-radius:14px;background:transparent;color:#e5eefb;font:600 16px system-ui,sans-serif;cursor:pointer;margin:4px";
			no.addEventListener("click", function (e) { e.preventDefault(); showPrompt(false); });
			card.appendChild(h);
			card.appendChild(p);
			card.appendChild(go);
			card.appendChild(no);
			box.appendChild(card);
			document.body.appendChild(box);
			st.prompt = box;
			st.promptGo = go;
		}
		st.promptGo.style.display = st.supported ? "inline-block" : "none";
		st.prompt.style.display = "flex";
	}

	// ---------------- starting and ending ----------------

	function start() {
		if (!xr || st.session || st.starting || !st.gl) {
			if (!st.gl) {
				st.lastError = "the game isn't ready yet";
			}
			return;
		}
		st.starting = true;
		showButton(false);
		var opts = { requiredFeatures: ["local-floor"], optionalFeatures: ["bounded-floor"] };
		xr.requestSession("immersive-vr", opts).catch(function () {
			return xr.requestSession("immersive-vr", { optionalFeatures: ["local-floor"] });
		}).then(function (session) {
			var gl = st.gl;
			var ready = gl.makeXRCompatible ? gl.makeXRCompatible() : Promise.resolve();
			return ready.then(function () {
				var scale = st.scale > 0 ? st.scale : autoScale();
				var layer = new XRWebGLLayer(session, gl, { framebufferScaleFactor: scale, antialias: false, depth: false, stencil: false, alpha: false });
				session.updateRenderState({ baseLayer: layer, depthNear: 0.05, depthFar: 1000.0 });
				st.layer = layer;
				detectModel(session, layer, scale);
				return session.requestReferenceSpace("local-floor").catch(function () {
					return session.requestReferenceSpace("local");
				}).then(function (space) {
					st.space = space;
					st.session = session;
					st.starting = false;
					st.frames = 0;
					session.addEventListener("end", ended);
					session.addEventListener("inputsourceschange", function () { st.sources = [null, null]; });
					session.requestAnimationFrame(onFrame);
				});
			});
		}).catch(function (e) {
			st.starting = false;
			st.lastError = String(e && e.message || e);
			showButton(true);
		});
	}

	/** The launcher was already in VR: take its headset over (no second Enter VR). */
	function adopt(session) {
		if (st.session || st.starting || !st.gl) {
			return;
		}
		st.starting = true;
		var gl = st.gl, handle = window.__aeroLauncherXR;
		(gl.makeXRCompatible ? gl.makeXRCompatible() : Promise.resolve()).then(function () {
			var scale = st.scale > 0 ? st.scale : autoScale();
			var layer = new XRWebGLLayer(session, gl, { framebufferScaleFactor: scale, antialias: false, depth: false, stencil: false, alpha: false });
			if (handle && handle.stop) {
				handle.stop();
			}
			session.updateRenderState({ baseLayer: layer, depthNear: 0.05, depthFar: 1000.0 });
			st.layer = layer;
			detectModel(session, layer, scale);
			return session.requestReferenceSpace("local-floor").catch(function () {
				return session.requestReferenceSpace("local");
			});
		}).then(function (space) {
			st.space = space;
			st.session = session;
			st.starting = false;
			st.frames = 0;
			st.adopted = true;
			session.addEventListener("end", ended);
			session.addEventListener("inputsourceschange", function () { st.sources = [null, null]; });
			session.requestAnimationFrame(onFrame);
			showButton(false);
		}).catch(function (e) {
			st.starting = false;
			st.lastError = String(e && e.message || e);
		});
	}

	function ended() {
		st.session = null;
		st.layer = null;
		st.space = null;
		st.ended++;
		data[0] = 0;
		var w = st.waiter;
		st.waiter = null;
		if (w) {
			try { w(); } catch (e) { }
		}
		if (window.AERO_QUEST_APP) { // the Quest app has no window to go back to: VR ending closes it
			setTimeout(function () { try { window.close(); } catch (e) { } }, 400);
			return;
		}
		showButton(true);
	}

	function end() {
		if (st.session) {
			try { st.session.end(); } catch (e) { ended(); }
		}
	}

	// ---------------- every headset frame ----------------

	function putPose(at, pos, rot) {
		data[at] = pos.x; data[at + 1] = pos.y; data[at + 2] = pos.z;
		data[at + 3] = rot.x; data[at + 4] = rot.y; data[at + 5] = rot.z; data[at + 6] = rot.w;
	}

	function onFrame(time, frame) {
		var session = frame.session;
		session.requestAnimationFrame(onFrame);
		var pose = frame.getViewerPose(st.space);
		if (!pose) {
			return;
		}
		st.frames++;
		var layer = st.layer;
		data[0] = 1;
		data[1] = pose.views.length;
		putPose(2, pose.transform.position, pose.transform.orientation);
		st.views = [];
		for (var i = 0; i < 2 && i < pose.views.length; i++) {
			var view = pose.views[i];
			var vp = layer.getViewport(view);
			st.views.push({ x: vp.x, y: vp.y, w: vp.width, h: vp.height });
			var b = 10 + i * 30;
			data[b] = vp.x; data[b + 1] = vp.y; data[b + 2] = vp.width; data[b + 3] = vp.height;
			var m = view.projectionMatrix;
			for (var k = 0; k < 16; k++) {
				data[b + 4 + k] = m[k];
			}
			putPose(b + 20, view.transform.position, view.transform.orientation);
		}
		// controllers: 0 = left hand, 1 = right hand
		var hands = [null, null];
		var srcs = session.inputSources;
		for (var s = 0; s < srcs.length; s++) {
			var src = srcs[s];
			if (src.handedness === "left") hands[0] = src;
			else if (src.handedness === "right") hands[1] = src;
		}
		st.sources = hands;
		for (var h = 0; h < 2; h++) {
			var c = 80 + h * 40, src2 = hands[h];
			data[c] = 0;
			if (!src2) {
				continue;
			}
			var grip = src2.gripSpace ? frame.getPose(src2.gripSpace, st.space) : null;
			var aim = frame.getPose(src2.targetRaySpace, st.space);
			if (!aim) {
				continue;
			}
			data[c] = 1;
			putPose(c + 1, (grip || aim).transform.position, (grip || aim).transform.orientation);
			putPose(c + 8, aim.transform.position, aim.transform.orientation);
			var gp = src2.gamepad;
			for (var z = 15; z < 30; z++) data[c + z] = 0;
			if (gp) {
				var bt = gp.buttons;
				data[c + 15] = bt[0] ? bt[0].value : 0;      // trigger
				data[c + 16] = bt[1] ? bt[1].value : 0;      // grip
				data[c + 17] = bt[3] && bt[3].pressed ? 1 : 0; // stick click
				data[c + 18] = bt[4] && bt[4].pressed ? 1 : 0; // A or X
				data[c + 19] = bt[5] && bt[5].pressed ? 1 : 0; // B or Y
				var ax = gp.axes;
				data[c + 20] = ax.length > 2 ? ax[2] : (ax[0] || 0); // stick left / right
				data[c + 21] = ax.length > 3 ? ax[3] : (ax[1] || 0); // stick up / down
			}
		}
		data[200] = layer.framebufferWidth;
		data[201] = layer.framebufferHeight;
		data[202] = st.frames;
		data[203] = time;
		// the game draws both eyes now (if it can while the headset waits), then the pictures go on the headset
		st.inFrame = true;
		st.fresh[0] = st.fresh[1] = false;
		var w = st.waiter;
		st.waiter = null;
		if (w) {
			try { w(); } catch (e) { st.lastError = String(e && e.message || e); }
		}
		// (a picture drawn between frames goes on now, once; with nothing new, the headset keeps showing the last one)
		var restoreFb = null;
		for (var e2 = 0; e2 < 2 && e2 < st.views.length; e2++) {
			if (!st.fresh[e2] && st.hasCopy[e2]) {
				if (restoreFb === null) {
					restoreFb = st.gl.getParameter(st.gl.FRAMEBUFFER_BINDING);
				}
				blit(st.copies[e2], st.copyW[e2], st.copyH[e2], layer.framebuffer, st.views[e2], restoreFb);
				st.hasCopy[e2] = false;
			}
		}
		st.inFrame = false;
	}

	function blit(src, sw, sh, dst, vp, restore) {
		var gl = st.gl;
		var scissor = gl.isEnabled(gl.SCISSOR_TEST);
		if (scissor) gl.disable(gl.SCISSOR_TEST);
		gl.bindFramebuffer(gl.READ_FRAMEBUFFER, src);
		gl.bindFramebuffer(gl.DRAW_FRAMEBUFFER, dst);
		gl.blitFramebuffer(0, 0, sw, sh, vp.x, vp.y, vp.x + vp.w, vp.y + vp.h, gl.COLOR_BUFFER_BIT, gl.LINEAR);
		gl.bindFramebuffer(gl.FRAMEBUFFER, restore);
		if (scissor) gl.enable(gl.SCISSOR_TEST);
	}

	/** The game finished drawing one eye into its framebuffer: onto the headset now, or kept for the next frame. */
	function eyeDone(eye, fb, w, h) {
		if (!st.session || !st.layer || eye < 0 || eye > 1) {
			return;
		}
		if (st.inFrame && st.views[eye]) {
			blit(fb, w, h, st.layer.framebuffer, st.views[eye], fb);
			st.fresh[eye] = true;
			st.onTime++;
			return;
		}
		// (drawn between headset frames: keep a copy, the next frame shows it)
		var gl = st.gl;
		if (!st.copies[eye] || st.copyW[eye] !== w || st.copyH[eye] !== h) {
			// (the game remembers which texture is bound: put it back afterwards)
			var prevTex = gl.getParameter(gl.TEXTURE_BINDING_2D);
			if (st.copies[eye]) {
				gl.deleteFramebuffer(st.copies[eye].fb0);
				gl.deleteTexture(st.copies[eye].tex);
			}
			var tex = gl.createTexture();
			gl.bindTexture(gl.TEXTURE_2D, tex);
			gl.texStorage2D(gl.TEXTURE_2D, 1, gl.RGBA8, w, h);
			var f = gl.createFramebuffer();
			gl.bindFramebuffer(gl.FRAMEBUFFER, f);
			gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, tex, 0);
			gl.bindTexture(gl.TEXTURE_2D, prevTex);
			gl.bindFramebuffer(gl.FRAMEBUFFER, fb);
			f.fb0 = f;
			f.tex = tex;
			st.copies[eye] = f;
			st.copyW[eye] = w;
			st.copyH[eye] = h;
		}
		blit(fb, w, h, st.copies[eye], { x: 0, y: 0, w: w, h: h }, fb);
		st.hasCopy[eye] = true;
		st.late++;
	}

	function haptic(hand, strength, ms) {
		var src = st.sources[hand];
		var gp = src && src.gamepad;
		var act = gp && gp.hapticActuators && gp.hapticActuators[0];
		if (act && act.pulse) {
			try { act.pulse(Math.max(0, Math.min(1, strength)), ms); } catch (e) { }
		}
	}

	window.aeroVR = {
		setGL: function (gl) {
			st.gl = gl;
			var launcher = window.__aeroLauncherXR;
			if (launcher && launcher.session) {
				adopt(launcher.session);
			}
		},
		model: model,
		supported: function () { return st.supported; },
		active: function () { return !!st.session; },
		starting: function () { return st.starting; },
		showButton: showButton,
		showPrompt: showPrompt,
		setScale: function (s) { st.scale = s > 0 ? Math.max(0.3, Math.min(1.2, s)) : -1; },
		waitFrame: function (cb) {
			if (!st.session) { cb(); return; }
			st.waiter = cb;
			// (if the headset stops sending frames, like while it's off your head, the game keeps running anyway)
			setTimeout(function () {
				if (st.waiter === cb) {
					st.waiter = null;
					cb();
				}
			}, 250);
		},
		data: data,
		eyeDone: eyeDone,
		haptic: haptic,
		end: end,
		start: start,
		info: function () {
			return JSON.stringify({ supported: st.supported, active: !!st.session, frames: st.frames, error: st.lastError, ended: st.ended,
				onTime: st.onTime, late: st.late, model: model(), nativeEye: st.nativeEye, adopted: !!st.adopted });
		}
	};
	check();
})();
