// A pretend VR headset (WebXR) for the browser tests: like a Meta Quest with two controllers. The page thinks it
// can show VR; after Enter VR it gets headset frames (both eyes, head and controller poses, buttons and sticks).
// The test moves the head and hands and presses buttons through window.__fakeXR, and can read back the two eye
// pictures the game gave the headset (window.__fakeXR.capture()).
(() => {
  const EYE_W = 640, EYE_H = 704;
  const S = window.__fakeXR = {
    head: { p: [0, 1.6, 0], q: [0, 0, 0, 1] },
    hands: [
      { p: [-0.22, 1.2, -0.35], q: [0, 0, 0, 1], buttons: [0, 0, 0, 0, 0, 0], axes: [0, 0, 0, 0] },
      { p: [0.22, 1.2, -0.35], q: [0, 0, 0, 1], buttons: [0, 0, 0, 0, 0, 0], axes: [0, 0, 0, 0] },
    ],
    frames: 0, pulses: 0, session: null, layer: null, wanted: null, requested: 0,
  };

  function perspective(fovy, aspect, near, far) {
    const t = 1 / Math.tan(fovy / 2);
    return new Float32Array([t / aspect, 0, 0, 0, 0, t, 0, 0, 0, 0, (far + near) / (near - far), -1, 0, 0, (2 * far * near) / (near - far), 0]);
  }
  function rotate(q, v) {
    const [x, y, z, w] = q;
    const tx = 2 * (y * v[2] - z * v[1]), ty = 2 * (z * v[0] - x * v[2]), tz = 2 * (x * v[1] - y * v[0]);
    return [v[0] + w * tx + (y * tz - z * ty), v[1] + w * ty + (z * tx - x * tz), v[2] + w * tz + (x * ty - y * tx)];
  }
  function transform(p, q) {
    return { position: { x: p[0], y: p[1], z: p[2], w: 1 }, orientation: { x: q[0], y: q[1], z: q[2], w: q[3] } };
  }

  class FakeLayer {
    constructor(session, gl) {
      this.gl = gl;
      this.session = session;
      this.framebufferWidth = EYE_W * 2;
      this.framebufferHeight = EYE_H;
      const prevTex = gl.getParameter(gl.TEXTURE_BINDING_2D), prevFb = gl.getParameter(gl.FRAMEBUFFER_BINDING);
      const tex = gl.createTexture();
      gl.bindTexture(gl.TEXTURE_2D, tex);
      gl.texStorage2D(gl.TEXTURE_2D, 1, gl.RGBA8, EYE_W * 2, EYE_H);
      this.framebuffer = gl.createFramebuffer();
      gl.bindFramebuffer(gl.FRAMEBUFFER, this.framebuffer);
      gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, tex, 0);
      gl.bindTexture(gl.TEXTURE_2D, prevTex);
      gl.bindFramebuffer(gl.FRAMEBUFFER, prevFb);
      S.layer = this;
    }
    getViewport(view) {
      return { x: view.eye === 'left' ? 0 : EYE_W, y: 0, width: EYE_W, height: EYE_H };
    }
  }

  class FakeSession extends EventTarget {
    constructor() {
      super();
      this.callbacks = new Map();
      this.nextId = 0;
      this.ended = false;
      this.renderState = {};
      this.inputSources = [0, 1].map((i) => ({
        handedness: i ? 'right' : 'left', targetRayMode: 'tracked-pointer',
        gripSpace: { hand: i, kind: 'grip' }, targetRaySpace: { hand: i, kind: 'aim' },
        gamepad: {
          buttons: [0, 1, 2, 3, 4, 5].map(() => ({ value: 0, pressed: false, touched: false })), axes: [0, 0, 0, 0],
          hapticActuators: [{ pulse: () => { S.pulses++; return Promise.resolve(true); } }],
        },
      }));
      this.timer = setInterval(() => this.tick(), 14);
    }
    requestAnimationFrame(cb) { const id = ++this.nextId; this.callbacks.set(id, cb); return id; }
    cancelAnimationFrame(id) { this.callbacks.delete(id); }
    updateRenderState(state) { Object.assign(this.renderState, state); }
    requestReferenceSpace(type) { return Promise.resolve({ type }); }
    end() {
      if (!this.ended) {
        this.ended = true;
        clearInterval(this.timer);
        S.session = null;
        this.dispatchEvent(new Event('end'));
      }
      return Promise.resolve();
    }
    viewerPose() {
      const h = S.head, right = rotate(h.q, [1, 0, 0]);
      const eye = (side) => ({
        eye: side < 0 ? 'left' : 'right',
        projectionMatrix: perspective(1.75, EYE_W / EYE_H, 0.05, 1000),
        transform: transform([h.p[0] + right[0] * 0.032 * side, h.p[1] + right[1] * 0.032 * side, h.p[2] + right[2] * 0.032 * side], h.q),
      });
      return { transform: transform(h.p, h.q), views: [eye(-1), eye(1)] };
    }
    tick() {
      const selects = [];
      for (let i = 0; i < 2; i++) {
        const g = this.inputSources[i].gamepad, hand = S.hands[i];
        const was = g.buttons[0].pressed;
        for (let b = 0; b < 6; b++) {
          g.buttons[b].value = hand.buttons[b];
          g.buttons[b].pressed = hand.buttons[b] > 0.5;
        }
        for (let a = 0; a < 4; a++) g.axes[a] = hand.axes[a];
        if (g.buttons[0].pressed && !was) selects.push(this.inputSources[i]);
      }
      const frame = {
        session: this,
        getViewerPose: () => this.viewerPose(),
        getPose: (space) => ({ transform: transform(S.hands[space.hand].p, S.hands[space.hand].q) }),
      };
      const list = [...this.callbacks.values()];
      this.callbacks.clear();
      S.frames++;
      for (const cb of list) {
        try { cb(performance.now(), frame); } catch (e) { console.error('fake headset frame: ' + e); }
      }
      for (const src of selects) { // (a trigger pull is a "select", like on a real headset)
        const e = new Event('select');
        e.inputSource = src;
        e.frame = frame;
        this.dispatchEvent(e);
      }
      if (S.wanted && S.layer && S.frames >= S.requested + 3) this.capture();
    }
    capture() {
      const layer = this.renderState.baseLayer || S.layer;
      const gl = layer.gl, w = EYE_W * 2, h = EYE_H;
      const prevFb = gl.getParameter(gl.FRAMEBUFFER_BINDING);
      gl.bindFramebuffer(gl.FRAMEBUFFER, layer.framebuffer);
      const px = new Uint8Array(w * h * 4);
      gl.readPixels(0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, px);
      gl.bindFramebuffer(gl.FRAMEBUFFER, prevFb);
      let sumL = 0, sumR = 0, diff = 0, colors = new Set();
      for (let y = 0; y < h; y += 4) {
        for (let x = 0; x < EYE_W; x += 4) {
          const a = (y * w + x) * 4, b = (y * w + x + EYE_W) * 4;
          const l = px[a] + px[a + 1] + px[a + 2], r = px[b] + px[b + 1] + px[b + 2];
          sumL += l; sumR += r; diff += Math.abs(l - r);
          colors.add((px[a] >> 4) << 8 | (px[a + 1] >> 4) << 4 | (px[a + 2] >> 4));
        }
      }
      const n = (h / 4) * (EYE_W / 4);
      const canvas = document.createElement('canvas');
      canvas.width = w / 2;
      canvas.height = h / 2;
      const full = document.createElement('canvas');
      full.width = w;
      full.height = h;
      const img = new ImageData(new Uint8ClampedArray(px.buffer), w, h);
      full.getContext('2d').putImageData(img, 0, 0);
      const c2 = canvas.getContext('2d');
      c2.translate(0, canvas.height);
      c2.scale(1, -1); // (GL pictures are upside down)
      c2.drawImage(full, 0, 0, canvas.width, canvas.height);
      const done = S.wanted;
      S.wanted = null;
      done({ left: sumL / n / 3, right: sumR / n / 3, difference: diff / n / 3, colors: colors.size, png: canvas.toDataURL('image/png') });
    }
  }

  S.capture = () => new Promise((resolve) => { S.requested = S.frames; S.wanted = resolve; });
  const xr = {
    isSessionSupported: (mode) => Promise.resolve(mode === 'immersive-vr'),
    requestSession: () => { const s = new FakeSession(); S.session = s; return Promise.resolve(s); },
  };
  Object.defineProperty(Navigator.prototype, 'xr', { get: () => xr, configurable: true });
  window.XRWebGLLayer = FakeLayer;
  if (window.WebGL2RenderingContext) WebGL2RenderingContext.prototype.makeXRCompatible = function () { return Promise.resolve(); };
  if (window.WebGLRenderingContext) WebGLRenderingContext.prototype.makeXRCompatible = function () { return Promise.resolve(); };
})();
