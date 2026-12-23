// Aero Client: voice calls and screen sharing with a friend, in the browser.
//
// The game runs this once (it's kept in the game's files) and then talks to
// window.AeroCalls. Nothing ever goes straight between the two computers, so
// neither player sees the other's IP address:
// - Normally ("net"): the sound goes through the built-in network, the same
//   free relays as chat (AeroNet.voice + AeroVoice in aeronet.js), locked so
//   only your friend can hear it. Screen sharing sends a picture of your
//   screen every couple of seconds the same way.
// - With someone's own TURN relay: WebRTC through that relay ("relay" policy).
//
// One call at a time, with one friend. Plain ES5 on purpose (old browsers).
(function () {
	if (window.AeroCalls) {
		return;
	}
	var call = null; // the call going on now, or null
	var outbox = []; // connection details waiting to be sent to the friend
	var lastState = "idle";
	var pendingScreen = null; // a screen picked before the call started (picking needs a click, so it's asked for then)

	function netOk() {
		return !!(window.AeroNet && window.AeroNet.voice && window.AeroVoice && window.AeroVoice.supported());
	}

	function supported() {
		return netOk() || !!(window.RTCPeerConnection && navigator.mediaDevices && navigator.mediaDevices.getUserMedia);
	}

	function canShare() {
		return !!(navigator.mediaDevices && navigator.mediaDevices.getDisplayMedia);
	}

	function send(obj) {
		outbox.push(JSON.stringify(obj));
	}

	function setState(s) {
		if (call) {
			call.state = s;
		}
		lastState = s;
	}

	// ---------------- the window showing a friend's screen ----------------

	function makeViewer(title) {
		var box = document.createElement("div");
		box.style.cssText = "position:fixed;right:16px;top:16px;width:480px;z-index:2147483000;background:#0e1218;"
			+ "border:1px solid #38bdf8;border-radius:10px;box-shadow:0 8px 30px rgba(0,0,0,.6);overflow:hidden;"
			+ "font:13px sans-serif;color:#e5e7eb;user-select:none";
		var bar = document.createElement("div");
		bar.style.cssText = "display:flex;align-items:center;gap:8px;padding:6px 10px;background:#161b22;cursor:move";
		var name = document.createElement("span");
		name.textContent = title;
		name.style.cssText = "flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis";
		var big = document.createElement("button");
		big.textContent = "\u2922";
		big.title = "Bigger / smaller";
		var close = document.createElement("button");
		close.textContent = "\u2715";
		close.title = "Hide (the call keeps going)";
		[big, close].forEach(function (b) {
			b.style.cssText = "background:#2b3646;color:#fff;border:0;border-radius:6px;width:26px;height:22px;cursor:pointer";
		});
		var video = document.createElement("video");
		video.autoplay = true;
		video.playsInline = true;
		video.muted = true; // the sound comes through the call's audio
		video.style.cssText = "display:block;width:100%;background:#000";
		var img = document.createElement("img"); // net calls: the newest picture of their screen
		img.style.cssText = "display:none;width:100%;background:#000";
		img.alt = "";
		bar.appendChild(name);
		bar.appendChild(big);
		bar.appendChild(close);
		box.appendChild(bar);
		box.appendChild(video);
		box.appendChild(img);
		document.body.appendChild(box);
		var large = false;
		big.onclick = function () {
			large = !large;
			box.style.width = large ? "min(90vw, 1100px)" : "480px";
		};
		close.onclick = function () {
			box.style.display = "none";
		};
		// drag it by its title bar
		var dx = 0, dy = 0, dragging = false;
		bar.onmousedown = function (e) {
			if (e.target !== bar && e.target !== name) {
				return;
			}
			dragging = true;
			var r = box.getBoundingClientRect();
			dx = e.clientX - r.left;
			dy = e.clientY - r.top;
			e.preventDefault();
		};
		window.addEventListener("mousemove", function (e) {
			if (dragging) {
				box.style.left = Math.max(0, e.clientX - dx) + "px";
				box.style.top = Math.max(0, e.clientY - dy) + "px";
				box.style.right = "auto";
			}
		});
		window.addEventListener("mouseup", function () {
			dragging = false;
		});
		return { box: box, video: video, img: img, url: null };
	}

	// ---------------- starting and ending ----------------

	/**
	 * opts: { id, peer, caller (true if you called), kind ("voice" or "screen"),
	 * iceServers, policy ("relay"; "all" only for tests on this computer) }
	 */
	function start(json) {
		var o = typeof json === "string" ? JSON.parse(json) : json;
		var picked = pendingScreen; // keep the screen picked for this call
		pendingScreen = null;
		hangup();
		outbox = [];
		// always through the relay, so the other player never sees your internet address (IP);
		// "all" (straight between two pages) only for tests on this computer
		var policy = o.policy === "all" && /^(localhost|127\.0\.0\.1)$/.test(location.hostname) ? "all" : "relay";
		if (policy === "relay" && (!o.iceServers || !o.iceServers.length)) {
			startNet(o, picked); // no TURN relay: through the built-in network
			return;
		}
		var pc;
		try {
			pc = new RTCPeerConnection({ iceServers: o.iceServers || [], iceTransportPolicy: policy });
		} catch (e) {
			setState("error:" + e.message);
			return;
		}
		call = {
			id: o.id, peer: o.peer || "", caller: !!o.caller, pc: pc, state: "connecting", muted: false,
			mic: null, screen: null, screenSender: null, viewer: null, audio: null, makingOffer: false,
			ignoreOffer: false, remoteScreen: false, started: Date.now()
		};
		var c = call;
		setState("connecting");
		pc.onicecandidate = function (e) {
			if (e.candidate && call === c) {
				send({ candidate: e.candidate.toJSON ? e.candidate.toJSON() : e.candidate });
			}
		};
		pc.onnegotiationneeded = function () {
			if (call !== c) {
				return;
			}
			c.makingOffer = true;
			pc.setLocalDescription().then(function () {
				send({ description: pc.localDescription.toJSON ? pc.localDescription.toJSON() : pc.localDescription });
			}).catch(function (e) {
				setState("error:" + e.message);
			}).then(function () {
				c.makingOffer = false;
			});
		};
		pc.onconnectionstatechange = function () {
			if (call !== c) {
				return;
			}
			var s = pc.connectionState;
			if (s === "connected") {
				setState("connected");
			} else if (s === "failed") {
				setState("failed");
			} else if (s === "disconnected") {
				setState("connecting"); // it often comes back by itself
			}
		};
		pc.ontrack = function (e) {
			if (call !== c) {
				return;
			}
			if (e.track.kind === "audio") {
				if (!c.audio) {
					c.audio = document.createElement("audio");
					c.audio.autoplay = true;
					c.audio.style.display = "none";
					document.body.appendChild(c.audio);
				}
				c.audio.srcObject = e.streams && e.streams[0] ? e.streams[0] : new MediaStream([e.track]);
				var p = c.audio.play();
				if (p && p.catch) {
					p.catch(function () {});
				}
			} else if (e.track.kind === "video") {
				if (!c.viewer) {
					c.viewer = makeViewer((c.peer ? c.peer + "'s" : "Your friend's") + " screen");
				}
				c.viewer.box.style.display = "";
				c.viewer.video.srcObject = new MediaStream([e.track]);
				c.remoteScreen = true;
				e.track.onended = e.track.onmute = function () {
					c.remoteScreen = false;
					if (c.viewer) {
						c.viewer.box.style.display = "none";
					}
				};
				e.track.onunmute = function () {
					c.remoteScreen = true;
					if (c.viewer) {
						c.viewer.box.style.display = "";
					}
				};
			}
		};
		// the microphone (a call still works without one: you just listen)
		navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } })
			.then(function (stream) {
				if (call !== c) {
					stream.getTracks().forEach(function (t) { t.stop(); });
					return;
				}
				c.mic = stream;
				stream.getAudioTracks().forEach(function (t) {
					t.enabled = !c.muted;
					pc.addTrack(t, stream);
				});
			}).catch(function () {
				if (call === c) {
					c.noMic = true;
					// still connect, so you can hear them: ask for audio from the other side
					pc.addTransceiver("audio", { direction: "recvonly" });
				}
			});
		if (o.kind === "screen" && o.caller && picked) {
			addScreen(picked);
		}
	}

	// ---------------- calls through the built-in network ----------------

	function note(c, obj) {
		window.AeroNet.voice.send(c.peer, c.id, 3, window.AeroVoice.bytes(JSON.stringify(obj)));
	}

	function startNet(o, picked) {
		var N = window.AeroNet && window.AeroNet.voice, V = window.AeroVoice;
		if (!netOk() || !N.ready()) {
			setState("error:calls need your Aero account to be online");
			return;
		}
		if (!N.start(o.peer || "")) {
			setState("error:you can only call your friends");
			return;
		}
		call = {
			id: String(o.id), peer: o.peer || "", caller: !!o.caller, net: true, state: "connecting", muted: false,
			mic: null, rec: null, player: V.player(), screen: null, viewer: null, remoteScreen: false, started: Date.now(),
			heard: 0, helloAt: 0, peerOpus: true, pics: {}, picSeq: 0, lastPic: 0, shareTimer: null, sendingPic: false
		};
		var c = call;
		setState("connecting");
		c.off = N.on(function (e) {
			if (call !== c || e.scope !== "call" || e.id !== c.id || e.from.toLowerCase() !== c.peer.toLowerCase()) {
				return;
			}
			c.heard = Date.now();
			if (c.state !== "connected") {
				setState("connected");
			}
			if (e.kind === 1) {
				if (c.player) {
					c.player.push(e.payload);
				}
			} else if (e.kind === 2) {
				gotPicture(c, e.payload);
			} else if (e.kind === 3) {
				var m = {};
				try {
					m = JSON.parse(V.text(e.payload));
				} catch (err) {}
				if (m.opus === false && c.peerOpus) {
					c.peerOpus = false; // their browser can't play Opus: send plain sound
					if (c.rec) {
						c.rec.useOpus(false);
					}
				}
				if (m.screen === false) {
					hidePictures(c);
				}
			}
		});
		// "hello" until they hear us (and every few seconds after, so both know the call is still there)
		c.timer = setInterval(function () {
			if (call !== c) {
				return;
			}
			var now = Date.now();
			if (now - c.helloAt > (c.heard ? 3000 : 1000)) {
				c.helloAt = now;
				note(c, { hello: 1, opus: V.canOpus() });
			}
			if (c.state === "connected" && now - c.heard > 15000) {
				setState("connecting"); // nothing from them for a while
			}
			if (c.remoteScreen && now - c.lastPic > 12000) {
				hidePictures(c); // they stopped sharing (or it's stuck)
			}
		}, 250);
		navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } })
			.then(function (stream) {
				if (call !== c) {
					stream.getTracks().forEach(function (t) { t.stop(); });
					return;
				}
				c.mic = stream;
				c.rec = V.recorder(stream, function (pkt) {
					if (call === c) {
						N.send(c.peer, c.id, 1, pkt);
					}
				}, { opus: c.peerOpus });
				if (c.rec) {
					c.rec.setMuted(c.muted);
				}
			}).catch(function () {
				if (call === c) {
					c.noMic = true; // you can still listen
				}
			});
		if (o.kind === "screen" && o.caller && picked) {
			addScreen(picked);
		}
	}

	/** Sends a picture of your shared screen every couple of seconds (small JPEGs, in pieces). */
	function startPictures(c, stream) {
		var N = window.AeroNet.voice;
		var video = document.createElement("video");
		video.muted = true;
		video.playsInline = true;
		video.srcObject = stream;
		var pv = video.play();
		if (pv && pv.catch) {
			pv.catch(function () {});
		}
		var canvas = document.createElement("canvas");
		c.shareTimer = setInterval(function () {
			if (call !== c || !c.screen || c.sendingPic || !video.videoWidth) {
				return;
			}
			var sc = Math.min(1, 640 / video.videoWidth);
			canvas.width = Math.round(video.videoWidth * sc);
			canvas.height = Math.round(video.videoHeight * sc);
			canvas.getContext("2d").drawImage(video, 0, 0, canvas.width, canvas.height);
			c.sendingPic = true;
			canvas.toBlob(function (blob) {
				if (!blob || call !== c) {
					c.sendingPic = false;
					return;
				}
				blob.arrayBuffer().then(function (ab) {
					var bytes = new Uint8Array(ab), PART = 15000, parts = Math.ceil(bytes.length / PART);
					c.picSeq = (c.picSeq + 1) & 0xffff;
					if (parts <= 12) {
						for (var i = 0; i < parts; i++) {
							var piece = new Uint8Array(4 + Math.min(PART, bytes.length - i * PART));
							piece[0] = c.picSeq >> 8;
							piece[1] = c.picSeq & 255;
							piece[2] = i;
							piece[3] = parts;
							piece.set(bytes.subarray(i * PART, (i + 1) * PART), 4);
							N.send(c.peer, c.id, 2, piece, 2);
						}
					}
					c.sendingPic = false;
				}, function () { c.sendingPic = false; });
			}, "image/jpeg", 0.5);
		}, 2000);
		c.shareVideo = video;
	}

	function gotPicture(c, p) {
		if (p.length < 5) {
			return;
		}
		var id = (p[0] << 8) | p[1], part = p[2], parts = p[3];
		var pic = c.pics[id] || (c.pics[id] = { got: 0, pieces: [], at: Date.now() });
		if (!pic.pieces[part]) {
			pic.pieces[part] = p.subarray(4);
			pic.got++;
		}
		for (var k in c.pics) {
			if (Date.now() - c.pics[k].at > 10000) {
				delete c.pics[k]; // pieces that never finished
			}
		}
		if (pic.got < parts) {
			return;
		}
		delete c.pics[id];
		if (!c.viewer) {
			c.viewer = makeViewer((c.peer ? c.peer + "'s" : "Your friend's") + " screen (a new picture every few seconds)");
		}
		var v = c.viewer;
		v.video.style.display = "none";
		v.img.style.display = "block";
		var url = URL.createObjectURL(new Blob(pic.pieces, { type: "image/jpeg" }));
		v.img.onload = function () {
			if (v.url && v.url !== url) {
				URL.revokeObjectURL(v.url);
			}
			v.url = url;
		};
		v.img.src = url;
		if (!c.remoteScreen) {
			v.box.style.display = "";
		}
		c.remoteScreen = true;
		c.lastPic = Date.now();
	}

	function hidePictures(c) {
		c.remoteScreen = false;
		if (c.viewer) {
			c.viewer.box.style.display = "none";
		}
	}

	function pickScreen() {
		return navigator.mediaDevices.getDisplayMedia({ video: { frameRate: { ideal: 15, max: 20 }, height: { max: 720 } },
			audio: false });
	}

	/** Asks which screen to share right away (while the click still counts), for a call that starts later. */
	function prepareShare() {
		dropPending();
		if (canShare()) {
			pendingScreen = pickScreen();
			pendingScreen.catch(function () {});
		}
	}

	function dropPending() {
		if (pendingScreen) {
			pendingScreen.then(function (s) { s.getTracks().forEach(function (t) { t.stop(); }); }, function () {});
			pendingScreen = null;
		}
	}

	/** The friend's connection details, as they arrive (perfect negotiation: the one who answered is "polite"). */
	function signal(json) {
		var c = call;
		if (!c) {
			return;
		}
		if (c.net) {
			return; // net calls swap nothing: the sound goes on the built-in network
		}
		var m = typeof json === "string" ? JSON.parse(json) : json;
		var pc = c.pc;
		var polite = !c.caller;
		if (m.description) {
			var offerCollision = m.description.type === "offer" && (c.makingOffer || pc.signalingState !== "stable");
			c.ignoreOffer = !polite && offerCollision;
			if (c.ignoreOffer) {
				return;
			}
			pc.setRemoteDescription(m.description).then(function () {
				if (m.description.type === "offer") {
					return pc.setLocalDescription().then(function () {
						send({ description: pc.localDescription.toJSON ? pc.localDescription.toJSON() : pc.localDescription });
					});
				}
			}).catch(function (e) {
				setState("error:" + e.message);
			});
		} else if (m.screen === false) {
			c.remoteScreen = false;
			if (c.viewer) {
				c.viewer.box.style.display = "none";
			}
		} else if (m.candidate) {
			pc.addIceCandidate(m.candidate).catch(function (e) {
				if (!c.ignoreOffer) {
					// a late candidate after a hang-up is fine to drop
				}
			});
		}
	}

	/** Start or stop sharing your screen in this call. */
	function share(on) {
		var c = call;
		if (!c) {
			return;
		}
		if (!on) {
			if (c.screen) {
				c.screen.getTracks().forEach(function (t) { t.stop(); });
				c.screen = null;
			}
			if (c.net) {
				clearInterval(c.shareTimer);
				c.shareTimer = null;
				note(c, { screen: false });
				return;
			}
			if (c.screenSender) {
				try {
					c.pc.removeTrack(c.screenSender);
				} catch (e) {}
				c.screenSender = null;
				// tell the friend straight away: their browser only notices a removed track after a new
				// offer and answer, which can take a while (or wait behind the microphone's)
				send({ screen: false });
			}
			return;
		}
		if (!canShare() || c.screen) {
			return;
		}
		addScreen(pickScreen());
	}

	function addScreen(promise) {
		var c = call;
		promise.then(function (stream) {
				if (call !== c) {
					stream.getTracks().forEach(function (t) { t.stop(); });
					return;
				}
				c.screen = stream;
				var track = stream.getVideoTracks()[0];
				track.contentHint = "detail";
				track.onended = function () { // the browser's own "Stop sharing" button
					if (call === c) {
						share(false);
					}
				};
				if (c.net) {
					startPictures(c, stream);
					return;
				}
				c.screenSender = c.pc.addTrack(track, stream);
			}).catch(function () {
				if (c) {
					c.shareDenied = true;
				}
			});
	}

	function mute(on) {
		if (!call) {
			return;
		}
		call.muted = !!on;
		if (call.rec) {
			call.rec.setMuted(call.muted);
		}
		if (call.mic) {
			call.mic.getAudioTracks().forEach(function (t) { t.enabled = !call.muted; });
		}
	}

	function hangup() {
		dropPending();
		var c = call;
		call = null;
		if (!c) {
			return;
		}
		[c.mic, c.screen].forEach(function (s) {
			if (s) {
				s.getTracks().forEach(function (t) { t.stop(); });
			}
		});
		if (c.net) {
			clearInterval(c.timer);
			clearInterval(c.shareTimer);
			if (c.off) {
				c.off();
			}
			if (c.rec) {
				c.rec.close();
			}
			if (c.player) {
				c.player.close();
			}
			if (c.viewer && c.viewer.url) {
				URL.revokeObjectURL(c.viewer.url);
			}
			try {
				window.AeroNet.voice.stop(c.peer);
			} catch (e) {}
		}
		try {
			if (c.pc) {
				c.pc.close();
			}
		} catch (e) {}
		if (c.audio) {
			c.audio.srcObject = null;
			c.audio.remove();
		}
		if (c.viewer) {
			c.viewer.box.remove();
		}
		lastState = "ended";
	}

	window.AeroCalls = {
		supported: supported,
		canShare: canShare,
		start: start,
		signal: signal,
		share: share,
		prepareShare: prepareShare,
		mute: mute,
		hangup: hangup,
		/** The next connection detail to send to the friend (a JSON string), or null. */
		take: function () {
			return outbox.length ? outbox.shift() : null;
		},
		/** "idle", "connecting", "connected", "failed", "ended" or "error:..." */
		state: function () {
			return call ? call.state : lastState;
		},
		sharing: function () {
			return !!(call && call.screen);
		},
		watching: function () {
			return !!(call && call.remoteScreen);
		},
		showViewer: function () {
			if (call && call.viewer) {
				call.viewer.box.style.display = "";
			}
		},
		noMic: function () {
			return !!(call && call.noMic);
		},
		/** Is your friend's voice playing right now? (calls through the built-in network) */
		hearing: function () {
			return !!(call && call.player && call.player.level() > 0.01);
		},
		/** "net" (the built-in network) or "rtc" (someone's own TURN relay, or the test-only direct mode). */
		via: function () {
			return call ? (call.net ? "net" : "rtc") : "";
		}
	};
})();
