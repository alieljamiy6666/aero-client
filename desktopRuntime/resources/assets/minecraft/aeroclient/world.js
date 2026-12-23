// Aero Client: Host World's connections.
//
// When you host your world, each friend who joins gets a WebRTC data channel
// to your game, and the game's packets go back and forth on it. Like calls,
// it ONLY goes through a relay (TURN, "relay" policy), so nobody sees
// anyone's internet address (IP), and it's locked end to end (DTLS). The
// connection details are passed through the live connection ("world-rtc"),
// to friends only. The Java side (net.aeroclient.world) asks this file:
//
//   setIce(json)          { iceServers, policy } from /api/turn
//   join(host, id)        connect to a friend's world (we make the offer)
//   signal(from, id, json) connection details from the other side
//   accept(peer) / reject(peer)   the host lets a joining friend in (or not)
//   take()                next details to send: JSON { to, id, data } or null
//   event()               next happening: JSON { type: open | closed | request, peer } or null
//   send(peer, bytes)     one game packet (Int8Array); recv(peer) the next one, or null
//   close(peer), closeAll()
(function () {
	"use strict";
	if (window.AeroWorld) {
		return;
	}
	var peers = {}; // name -> { pc, dc, id, inbox, early, offer, waiting }
	var outbox = [];
	var happenings = [];
	var ice = { iceServers: [], policy: "relay" };
	var MAX_BUFFER = 8 * 1024 * 1024;

	function policy() {
		// always the relay; straight between two pages only for tests on this computer
		return ice.policy === "all" && /^(localhost|127\.0\.0\.1)$/.test(location.hostname) ? "all" : "relay";
	}

	function supported() {
		return typeof RTCPeerConnection !== "undefined";
	}

	function newPeer(name, id) {
		closePeer(name, false);
		var pc = new RTCPeerConnection({ iceServers: ice.iceServers || [], iceTransportPolicy: policy() });
		var p = { pc: pc, dc: null, id: id, inbox: [], early: [], queue: [], open: false, gone: false };
		pc.onicecandidate = function (e) {
			if (e.candidate && !p.gone) {
				outbox.push({ to: name, id: id, data: { candidate: e.candidate.toJSON() } });
			}
		};
		pc.onconnectionstatechange = function () {
			if (pc.connectionState === "failed" || pc.connectionState === "closed") {
				closePeer(name, true);
			}
		};
		peers[name] = p;
		return p;
	}

	function pump(p) {
		// send what's waiting, without filling the browser's buffer too much
		while (p.queue.length && p.dc && p.dc.readyState === "open" && p.dc.bufferedAmount < MAX_BUFFER) {
			p.dc.send(p.queue.shift());
		}
	}

	function wire(name, p, dc) {
		p.dc = dc;
		dc.binaryType = "arraybuffer";
		dc.bufferedAmountLowThreshold = 1024 * 1024;
		dc.onopen = function () {
			if (!p.gone && !p.open) {
				p.open = true;
				happenings.push({ type: "open", peer: name });
				pump(p);
			}
		};
		dc.onbufferedamountlow = function () {
			pump(p);
		};
		dc.onmessage = function (e) {
			if (e.data instanceof ArrayBuffer) {
				p.inbox.push(new Int8Array(e.data));
			}
		};
		dc.onclose = function () {
			closePeer(name, true);
		};
	}

	function flushEarly(p) {
		var list = p.early;
		p.early = [];
		for (var i = 0; i < list.length; i++) {
			p.pc.addIceCandidate(list[i]).catch(function () {});
		}
	}

	function closePeer(name, tell) {
		var p = peers[name];
		if (!p) {
			return;
		}
		delete peers[name];
		p.gone = true;
		try { if (p.dc) p.dc.close(); } catch (e) {}
		try { p.pc.close(); } catch (e) {}
		if (tell) {
			happenings.push({ type: "closed", peer: name });
		}
	}

	function answer(name, p) {
		p.pc.ondatachannel = function (e) {
			wire(name, p, e.channel);
		};
		p.pc.setRemoteDescription(p.offer).then(function () {
			flushEarly(p);
			return p.pc.createAnswer();
		}).then(function (a) {
			return p.pc.setLocalDescription(a);
		}).then(function () {
			outbox.push({ to: name, id: p.id, data: { sdp: { type: "answer", sdp: p.pc.localDescription.sdp } } });
		}).catch(function () {
			closePeer(name, true);
		});
	}

	window.AeroWorld = {
		supported: supported,
		setIce: function (json) {
			try {
				var o = typeof json === "string" ? JSON.parse(json) : json;
				ice = { iceServers: o.iceServers || [], policy: o.policy || "relay" };
			} catch (e) {}
		},
		/** Join a friend's world: open a channel and make the offer. */
		join: function (host, id) {
			if (!supported()) {
				return false;
			}
			var p = newPeer(host, id);
			wire(host, p, p.pc.createDataChannel("aeroworld", { ordered: true }));
			p.pc.createOffer().then(function (o) {
				return p.pc.setLocalDescription(o);
			}).then(function () {
				outbox.push({ to: host, id: id, data: { sdp: { type: "offer", sdp: p.pc.localDescription.sdp } } });
			}).catch(function () {
				closePeer(host, true);
			});
			return true;
		},
		/** Connection details from the other side. */
		signal: function (from, id, json) {
			var d;
			try {
				d = typeof json === "string" ? JSON.parse(json) : json;
			} catch (e) {
				return;
			}
			var p = peers[from];
			if (d.sdp && d.sdp.type === "offer") {
				// a friend wants to join our world: wait for the game to say yes
				if (!supported()) {
					return;
				}
				p = newPeer(from, id);
				p.offer = d.sdp;
				happenings.push({ type: "request", peer: from });
				return;
			}
			if (!p || p.id !== id) {
				return;
			}
			if (d.sdp && d.sdp.type === "answer") {
				p.pc.setRemoteDescription(d.sdp).then(function () {
					flushEarly(p);
				}).catch(function () {
					closePeer(from, true);
				});
			} else if (d.candidate) {
				if (p.pc.remoteDescription) {
					p.pc.addIceCandidate(d.candidate).catch(function () {});
				} else {
					p.early.push(d.candidate);
				}
			}
		},
		/** The host lets a friend in. */
		accept: function (peer) {
			var p = peers[peer];
			if (p && p.offer && !p.answered) {
				p.answered = true;
				answer(peer, p);
			}
		},
		reject: function (peer) {
			closePeer(peer, false);
		},
		take: function () {
			return outbox.length ? JSON.stringify(outbox.shift()) : null;
		},
		event: function () {
			return happenings.length ? JSON.stringify(happenings.shift()) : null;
		},
		isOpen: function (peer) {
			var p = peers[peer];
			return !!(p && p.open);
		},
		send: function (peer, bytes) {
			var p = peers[peer];
			if (!p || p.gone) {
				return false;
			}
			// a copy: the game reuses its arrays
			var copy = new Int8Array(bytes.length);
			copy.set(bytes);
			p.queue.push(copy.buffer);
			if (p.open) {
				pump(p);
			}
			return true;
		},
		recv: function (peer) {
			var p = peers[peer];
			return p && p.inbox.length ? p.inbox.shift() : null;
		},
		/** How many packets are waiting to be read, for every peer (to know whom to read). */
		waiting: function () {
			var out = [];
			for (var k in peers) {
				if (peers[k].inbox.length) {
					out.push(k);
				}
			}
			return JSON.stringify(out);
		},
		close: function (peer) {
			closePeer(peer, false);
		},
		closeAll: function () {
			for (var k in peers) {
				closePeer(k, false);
			}
			outbox = [];
		}
	};
})();
