// Aero Client: the Friends Party voice chat, in the browser.
//
// Normally ("net") everyone's voice goes through the built-in network, the
// same free relays as chat: one locked packet reaches the whole party, and
// only party members can open it (AeroNet.voice + AeroVoice in aeronet.js).
// With someone's own TURN relay instead, everyone connects to everyone else
// through it with WebRTC (up to 8 people). Either way nothing goes straight
// between two computers, so nobody sees anyone's IP address.
//
// The game runs this once and then talks to window.AeroParty. Plain ES5 on
// purpose (old browsers).
(function () {
	if (window.AeroParty) {
		return;
	}
	var voice = null; // { me, ice, policy, mic, muted, noMic, peers: { name: peer } }
	var outbox = [];
	var lastState = "off";
	var audioCtx = null;

	function netOk() {
		return !!(window.AeroNet && window.AeroNet.voice && window.AeroVoice && window.AeroVoice.supported());
	}

	function supported() {
		return netOk() || !!(window.RTCPeerConnection && navigator.mediaDevices && navigator.mediaDevices.getUserMedia);
	}

	// ---------------- party voice through the built-in network ----------------

	function joinNet(o) {
		var N = window.AeroNet && window.AeroNet.voice, V = window.AeroVoice;
		if (!netOk() || !N.ready()) {
			lastState = "error:Party voice needs your Aero account to be online";
			return;
		}
		voice = { net: true, me: String(o.me || ""), muted: !!o.muted, noMic: false, peers: {}, list: {}, caps: {}, mic: null,
			rec: null, helloAt: 0 };
		var v = voice;
		lastState = "on";
		N.party(true);
		v.off = N.on(function (e) {
			if (voice !== v || e.scope !== "party") {
				return;
			}
			var n = e.from;
			if (e.kind === 1) {
				if (!v.list[n]) {
					return; // not in the voice chat (as far as this game knows)
				}
				var p = v.peers[n] || (v.peers[n] = V.player());
				if (p) {
					p.push(e.payload);
				}
			} else if (e.kind === 3) {
				try {
					var m = JSON.parse(V.text(e.payload));
					if (typeof m.opus === "boolean") {
						v.caps[n] = m.opus;
						netOpus(v);
					}
				} catch (err) {}
				v.peers[n] || (v.list[n] && (v.peers[n] = V.player()));
				if (v.peers[n]) {
					v.peers[n].hello = Date.now();
				}
			}
		});
		v.timer = setInterval(function () {
			if (voice !== v) {
				return;
			}
			if (Date.now() - v.helloAt > 2500) {
				v.helloAt = Date.now();
				N.partySend(3, V.bytes(JSON.stringify({ hello: 1, opus: V.canOpus() })));
			}
		}, 500);
		navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } })
			.then(function (stream) {
				if (voice !== v) {
					stream.getTracks().forEach(function (t) { t.stop(); });
					return;
				}
				v.mic = stream;
				v.rec = V.recorder(stream, function (pkt) {
					if (voice === v) {
						N.partySend(1, pkt);
					}
				}, { opus: true });
				if (v.rec) {
					v.rec.setMuted(v.muted);
				}
				netOpus(v);
			}).catch(function () {
				if (voice === v) {
					v.noMic = true; // still hear everyone
				}
			});
	}

	/** Opus only if everyone in the voice chat can play it (otherwise plain sound everyone can). */
	function netOpus(v) {
		if (!v.rec) {
			return;
		}
		var all = true;
		for (var n in v.list) {
			if (v.caps[n] === false) {
				all = false;
			}
		}
		v.rec.useOpus(all);
	}

	function heardRecently(p) {
		return !!p && Date.now() - Math.max(p.heardAt ? p.heardAt() : 0, p.hello || 0) < 8000;
	}

	function send(to, data) {
		outbox.push(JSON.stringify({ to: to, data: data }));
	}

	function level(analyser, buf) {
		if (!analyser) {
			return 0;
		}
		analyser.getByteTimeDomainData(buf);
		var sum = 0;
		for (var i = 0; i < buf.length; i++) {
			var v = (buf[i] - 128) / 128;
			sum += v * v;
		}
		return Math.sqrt(sum / buf.length);
	}

	function analyse(stream) {
		try {
			if (!audioCtx) {
				var AC = window.AudioContext || window.webkitAudioContext;
				if (!AC) {
					return null;
				}
				audioCtx = new AC();
			}
			if (audioCtx.state === "suspended" && audioCtx.resume) {
				audioCtx.resume().catch(function () {});
			}
			var a = audioCtx.createAnalyser();
			a.fftSize = 512;
			audioCtx.createMediaStreamSource(stream).connect(a);
			return a;
		} catch (e) {
			return null;
		}
	}

	/** One connection to one other person in the voice chat. */
	function makePeer(name) {
		var v = voice;
		var pc;
		try {
			pc = new RTCPeerConnection({ iceServers: v.ice, iceTransportPolicy: v.policy });
		} catch (e) {
			return null;
		}
		var p = {
			name: name, pc: pc, polite: v.me.toLowerCase() < name.toLowerCase(), makingOffer: false, ignoreOffer: false,
			pending: [], audio: null, analyser: null, connected: false
		};
		pc.onicecandidate = function (e) {
			if (e.candidate && voice === v && v.peers[name] === p) {
				send(name, { candidate: e.candidate.toJSON ? e.candidate.toJSON() : e.candidate });
			}
		};
		pc.onnegotiationneeded = function () {
			if (voice !== v || v.peers[name] !== p) {
				return;
			}
			p.makingOffer = true;
			pc.setLocalDescription().then(function () {
				send(name, { description: pc.localDescription.toJSON ? pc.localDescription.toJSON() : pc.localDescription });
			}).catch(function () {}).then(function () {
				p.makingOffer = false;
			});
		};
		pc.onconnectionstatechange = function () {
			p.connected = pc.connectionState === "connected";
		};
		pc.ontrack = function (e) {
			if (e.track.kind !== "audio") {
				return;
			}
			var stream = e.streams && e.streams[0] ? e.streams[0] : new MediaStream([e.track]);
			if (!p.audio) {
				p.audio = document.createElement("audio");
				p.audio.autoplay = true;
				p.audio.style.display = "none";
				document.body.appendChild(p.audio);
			}
			p.audio.srcObject = stream;
			var pl = p.audio.play();
			if (pl && pl.catch) {
				pl.catch(function () {});
			}
			p.analyser = analyse(stream);
		};
		if (v.mic) {
			v.mic.getAudioTracks().forEach(function (t) { pc.addTrack(t, v.mic); });
		} else if (v.noMic) {
			pc.addTransceiver("audio", { direction: "recvonly" });
		}
		return p;
	}

	function dropPeer(name) {
		var p = voice && voice.peers[name];
		if (!p) {
			return;
		}
		delete voice.peers[name];
		try {
			p.pc.close();
		} catch (e) {}
		if (p.audio) {
			p.audio.srcObject = null;
			p.audio.remove();
		}
	}

	/** Joins the party's voice chat: json { me, iceServers, policy }. */
	function join(json) {
		var o = typeof json === "string" ? JSON.parse(json) : json;
		leave();
		outbox = [];
		// always through the relay, so the other player never sees your internet address (IP);
		// "all" (straight between two pages) only for tests on this computer
		var policy = o.policy === "all" && /^(localhost|127\.0\.0\.1)$/.test(location.hostname) ? "all" : "relay";
		if (policy === "relay" && (!o.iceServers || !o.iceServers.length)) {
			joinNet(o); // no TURN relay: through the built-in network
			return;
		}
		voice = { me: String(o.me || ""), ice: o.iceServers || [], policy: policy, mic: null, muted: !!o.muted,
			noMic: false, peers: {}, early: {}, micAnalyser: null, buf: new Uint8Array(512) };
		var v = voice;
		lastState = "on";
		navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } })
			.then(function (stream) {
				if (voice !== v) {
					stream.getTracks().forEach(function (t) { t.stop(); });
					return;
				}
				v.mic = stream;
				v.micAnalyser = analyse(stream);
				stream.getAudioTracks().forEach(function (t) { t.enabled = !v.muted; });
				for (var n in v.peers) {
					var pc = v.peers[n].pc;
					stream.getAudioTracks().forEach(function (t) { pc.addTrack(t, stream); });
				}
			}).catch(function () {
				if (voice !== v) {
					return;
				}
				v.noMic = true; // still hear everyone
				for (var n in v.peers) {
					v.peers[n].pc.addTransceiver("audio", { direction: "recvonly" });
				}
			});
	}

	/** Who else is in the voice chat now (a JSON list of names): connects to new ones, drops ones who left. */
	function peers(json) {
		if (!voice) {
			return;
		}
		var list = typeof json === "string" ? JSON.parse(json) : json;
		var want = {};
		for (var i = 0; i < list.length; i++) {
			var n = String(list[i]);
			if (n && n.toLowerCase() !== voice.me.toLowerCase()) {
				want[n] = true;
			}
		}
		if (voice.net) {
			voice.list = want;
			for (var had in voice.peers) {
				if (!want[had]) {
					voice.peers[had].close();
					delete voice.peers[had];
				}
			}
			netOpus(voice);
			return;
		}
		for (var have in voice.peers) {
			if (!want[have]) {
				dropPeer(have);
			}
		}
		for (var w in want) {
			if (!voice.peers[w]) {
				var p = makePeer(w);
				if (p) {
					voice.peers[w] = p;
					var early = voice.early[w] || [];
					delete voice.early[w];
					for (var k = 0; k < early.length; k++) {
						if (Date.now() - early[k].at < 15000) {
							signal(w, early[k].m);
						}
					}
				}
			}
		}
	}

	/** Connection details from someone in the party (perfect negotiation, like calls.js). */
	function signal(from, json) {
		if (!voice || voice.net) {
			return;
		}
		var p = voice.peers[from];
		if (!p) {
			// they joined a moment ago and this game hasn't heard yet: keep it for when it does
			var q = voice.early[from] || (voice.early[from] = []);
			if (q.length < 60) {
				q.push({ at: Date.now(), m: json });
			}
			return;
		}
		var m = typeof json === "string" ? JSON.parse(json) : json;
		var pc = p.pc;
		if (m.description) {
			var d = m.description;
			var collision = d.type === "offer" && (p.makingOffer || pc.signalingState !== "stable");
			p.ignoreOffer = !p.polite && collision;
			if (p.ignoreOffer) {
				return;
			}
			pc.setRemoteDescription(d).then(function () {
				var waiting = p.pending;
				p.pending = [];
				waiting.forEach(function (c) { pc.addIceCandidate(c).catch(function () {}); });
				if (d.type === "offer") {
					return pc.setLocalDescription().then(function () {
						send(from, { description: pc.localDescription.toJSON ? pc.localDescription.toJSON() : pc.localDescription });
					});
				}
			}).catch(function () {});
		} else if (m.candidate) {
			if (!pc.remoteDescription) {
				p.pending.push(m.candidate);
			} else {
				pc.addIceCandidate(m.candidate).catch(function () {}); // fails for an offer we skipped: fine
			}
		}
	}

	function mute(on) {
		if (!voice) {
			return;
		}
		voice.muted = !!on;
		if (voice.rec) {
			voice.rec.setMuted(voice.muted);
		}
		if (voice.mic) {
			voice.mic.getAudioTracks().forEach(function (t) { t.enabled = !voice.muted; });
		}
	}

	function leave() {
		var v = voice;
		voice = null;
		if (!v) {
			return;
		}
		if (v.net) {
			clearInterval(v.timer);
			if (v.off) {
				v.off();
			}
			if (v.rec) {
				v.rec.close();
			}
			for (var pn in v.peers) {
				v.peers[pn].close();
			}
			v.peers = {};
			try {
				window.AeroNet.voice.party(false);
			} catch (e) {}
		}
		for (var n in v.peers) {
			var p = v.peers[n];
			try {
				p.pc.close();
			} catch (e) {}
			if (p.audio) {
				p.audio.srcObject = null;
				p.audio.remove();
			}
		}
		if (v.mic) {
			v.mic.getTracks().forEach(function (t) { t.stop(); });
		}
		lastState = "off";
	}

	window.AeroParty = {
		supported: supported,
		join: join,
		peers: peers,
		signal: signal,
		mute: mute,
		leave: leave,
		/** The next detail to send: a JSON string { to, data }, or null. */
		take: function () {
			return outbox.length ? outbox.shift() : null;
		},
		/** "off", "on" or "error:..." */
		state: function () {
			return voice ? "on" : lastState;
		},
		noMic: function () {
			return !!(voice && voice.noMic);
		},
		/** Proximity voice: how loud one person is (0 to 1) and from where (-1 left to 1 right). */
		volume: function (name, vol, side) {
			if (!voice) {
				return;
			}
			var p = voice.peers[name];
			if (!p) {
				var low = String(name).toLowerCase();
				for (var k in voice.peers) {
					if (k.toLowerCase() === low) {
						p = voice.peers[k];
					}
				}
			}
			if (!p) {
				return;
			}
			if (voice.net) {
				if (p.setVolume) {
					p.setVolume(vol, side);
				}
			} else if (p.audio) {
				try { p.audio.volume = Math.max(0, Math.min(1, Number(vol) || 0)); } catch (e) {} // (no left/right here)
			}
		},
		/** Names (JSON list) of the people connected to, so the game can show who it can hear. */
		connected: function () {
			var out = [];
			if (voice) {
				for (var n in voice.peers) {
					if (voice.net ? heardRecently(voice.peers[n]) : voice.peers[n].connected) {
						out.push(n);
					}
				}
			}
			return JSON.stringify(out);
		},
		/** Is any sound from this person playing right now? (even quiet: for "can I hear them at all?") */
		hears: function (name) {
			var p = voice && voice.peers[name];
			if (!p) {
				return false;
			}
			return voice.net ? p.level() > 0.01 : !!(p.connected && p.analyser && level(p.analyser, voice.buf) > 0.01);
		},
		/** Names (JSON list) of who's talking right now; your own name too, when your mic hears you. */
		talking: function () {
			var out = [];
			if (!voice) {
				return "[]";
			}
			if (voice.net) {
				if (voice.rec && voice.rec.level() > 0.04) {
					out.push(voice.me);
				}
				for (var vn in voice.peers) {
					if (voice.peers[vn].level() > 0.04) {
						out.push(vn);
					}
				}
				return JSON.stringify(out);
			}
			if (!voice.muted && level(voice.micAnalyser, voice.buf) > 0.04) {
				out.push(voice.me);
			}
			for (var n in voice.peers) {
				var p = voice.peers[n];
				if (p.connected && level(p.analyser, voice.buf) > 0.04) {
					out.push(n);
				}
			}
			return JSON.stringify(out);
		}
	};
})();
