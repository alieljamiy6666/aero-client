// Aero Client: voice calls and screen sharing with a friend, in the browser.
//
// The game runs this once (it's kept in the game's files) and then talks to
// window.AeroCalls. The two games swap their connection details through the
// Aero server (only between friends); the sound and picture go through the
// TURN relay the server hands out ("relay" policy), never straight between
// the two computers, so neither player sees the other's IP address.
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

	function supported() {
		return !!(window.RTCPeerConnection && navigator.mediaDevices && navigator.mediaDevices.getUserMedia);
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
		bar.appendChild(name);
		bar.appendChild(big);
		bar.appendChild(close);
		box.appendChild(bar);
		box.appendChild(video);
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
		return { box: box, video: video };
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
		// "all" (straight between the two players) for the built-in network, which has no relay: the player
		// agreed to that first. Otherwise only for tests on this computer.
		var policy = o.policy === "all" && (o.direct === true || /^(localhost|127\.0\.0\.1)$/.test(location.hostname)) ? "all" : "relay";
		if (policy === "relay" && (!o.iceServers || !o.iceServers.length)) {
			setState("error:No call relay");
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
		try {
			c.pc.close();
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
		}
	};
})();
