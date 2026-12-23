// Aero Client: Host World's connections.
//
// When you host your world, each friend who joins gets a connection to your
// game, and the game's packets go back and forth on it. Nothing ever goes
// straight between the two computers, so nobody sees anyone's internet
// address (IP):
// - Normally ("net"): through the built-in network, the same free relays as
//   chat, locked with a key only you and that friend have (see "net" below).
// - With someone's own TURN relay: a WebRTC data channel through that relay.
// Joining is agreed on the live connection ("world-rtc"), friends only. The
// Java side (net.aeroclient.world) asks this file:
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
		return typeof RTCPeerConnection !== "undefined" || !!(window.AeroNet && window.AeroNet.world);
	}

	// ---------------- Host World through the built-in network ("net") ----------------
	//
	// Relays can drop or reorder things, and a game needs every packet, in order. So this is a small TCP: the
	// game's packets are written into a stream ([length][packet]...), cut into numbered pieces of about 16 KB, and
	// the other side sends receipts (the next piece it needs, and which of the 32 after that it has). Pieces without
	// a receipt are sent again. It goes at a pace the free relays can take (starts at 16 pieces a second, faster
	// while nothing gets lost, slower when pieces do), each piece to one relay in turn so they share the load.
	var PIECE = 16000, WINDOW = 64, MAX_TRIES = 14;
	var net = { rate: 16, tokens: 8, last: 0, timer: null, off: null };

	function netMode() {
		return policy() === "relay" && (!ice.iceServers || !ice.iceServers.length) && !!(window.AeroNet && window.AeroNet.world);
	}

	function u32(b, o) {
		return ((b[o] << 24) >>> 0) + (b[o + 1] << 16) + (b[o + 2] << 8) + b[o + 3];
	}

	function putU32(b, o, v) {
		b[o] = v >>> 24;
		b[o + 1] = (v >>> 16) & 255;
		b[o + 2] = (v >>> 8) & 255;
		b[o + 3] = v & 255;
	}

	function dropForTest() {
		// tests on this computer only: pretend the relays lose some pieces
		return window.AERO_WORLD_DROP > 0 && /^(localhost|127\.0\.0\.1)$/.test(location.hostname)
			&& Math.random() < window.AERO_WORLD_DROP;
	}

	function piece(name, p, kind, data, start) {
		if (kind === 1 && dropForTest()) {
			return;
		}
		window.AeroNet.world.send(name, p.id, kind, data, start);
	}

	function netListen() {
		if (net.off) {
			return;
		}
		net.off = window.AeroNet.voice.on(function (e) {
			if (e.scope !== "world") {
				return;
			}
			var p = peers[e.from];
			if (!p || !p.net || p.gone || e.id !== p.id) {
				return;
			}
			p.heard = Date.now();
			if (e.kind === 1) {
				gotPiece(p, e.payload);
			} else if (e.kind === 2) {
				gotReceipt(p, e.payload);
			} else if (e.kind === 3) {
				closePeer(e.from, true);
			}
		});
		net.timer = setInterval(netPump, 30);
	}

	function newNetPeer(name, id) {
		closePeer(name, false);
		var now = Date.now();
		var p = {
			net: true, id: id, open: false, gone: false, pending: false, inbox: [], created: now, heard: now,
			out: [], outLen: 0, nextSeq: 0, inflight: {}, inflightN: 0,
			recvNext: 0, recvBuf: {}, rbuf: new Uint8Array(0), ackDirty: false, lastAck: 0, srtt: 1200
		};
		peers[name] = p;
		window.AeroNet.world.start(name);
		netListen();
		return p;
	}

	function openNet(name, p) {
		if (!p.open && !p.gone) {
			p.open = true;
			p.heard = Date.now();
			happenings.push({ type: "open", peer: name });
		}
	}

	function takeBytes(p, max) {
		var n = Math.min(max, p.outLen), buf = new Uint8Array(n), o = 0;
		while (o < n) {
			var f = p.out[0], k = Math.min(f.length, n - o);
			buf.set(f.subarray(0, k), o);
			o += k;
			if (k === f.length) {
				p.out.shift();
			} else {
				p.out[0] = f.subarray(k);
			}
		}
		p.outLen -= n;
		return buf;
	}

	function sendReceipt(name, p) {
		var b = new Uint8Array(8), bits = 0;
		putU32(b, 0, p.recvNext);
		for (var i = 0; i < 32; i++) {
			if (p.recvBuf[p.recvNext + 1 + i]) {
				bits |= (1 << i);
			}
		}
		putU32(b, 4, bits >>> 0);
		p.ackDirty = false;
		p.lastAck = Date.now();
		piece(name, p, 2, b, p.recvNext + 7);
	}

	function gotReceipt(p, b) {
		if (b.length < 8) {
			return;
		}
		var cum = u32(b, 0), bits = u32(b, 4), now = Date.now();
		function done(sq) {
			var f = p.inflight[sq];
			if (!f) {
				return;
			}
			if (!f.tries) {
				p.srtt = p.srtt * 0.8 + (now - f.sent) * 0.2;
			}
			delete p.inflight[sq];
			p.inflightN--;
			net.rate = Math.min(40, net.rate + 0.25); // getting through: a little faster
		}
		for (var sq in p.inflight) {
			if (+sq < cum) {
				done(sq);
			}
		}
		for (var i = 0; i < 32; i++) {
			if (bits & (1 << i)) {
				done(cum + 1 + i);
			}
		}
	}

	function addStream(p, d) {
		var r = p.rbuf;
		if (r.length) {
			var m = new Uint8Array(r.length + d.length);
			m.set(r);
			m.set(d, r.length);
			r = m;
		} else {
			r = d;
		}
		var o = 0;
		while (r.length - o >= 4) {
			var len = u32(r, o);
			if (r.length - o - 4 < len) {
				break;
			}
			p.inbox.push(new Int8Array(r.slice(o + 4, o + 4 + len).buffer));
			o += 4 + len;
		}
		p.rbuf = o ? r.slice(o) : r;
	}

	function gotPiece(p, b) {
		if (b.length < 4) {
			return;
		}
		var sq = u32(b, 0);
		p.ackDirty = true;
		if (sq < p.recvNext || p.recvBuf[sq] || sq > p.recvNext + 4096) {
			return; // had it already (a receipt goes back anyway)
		}
		p.recvBuf[sq] = b.subarray(4);
		while (p.recvBuf[p.recvNext]) {
			var d = p.recvBuf[p.recvNext];
			delete p.recvBuf[p.recvNext];
			p.recvNext++;
			addStream(p, d);
		}
		if (sq >= p.recvNext) {
			p.lastAck = 0; // a gap: tell them soon what's missing
		}
	}

	function netPump() {
		var now = Date.now();
		net.tokens = Math.min(net.rate, net.tokens + net.rate * (now - (net.last || now)) / 1000);
		net.last = now;
		for (var name in peers) {
			var p = peers[name];
			if (!p.net || p.gone) {
				continue;
			}
			if (!p.open) {
				if (now - p.created > 45000) {
					closePeer(name, true); // never got going
				}
				continue;
			}
			if (now - p.heard > 30000) {
				closePeer(name, true); // nothing from them for a long time
				continue;
			}
			if ((p.ackDirty && now - p.lastAck > 120) || now - p.lastAck > 4000) {
				sendReceipt(name, p); // the 4 s one also says "still here"
			}
			var rto = Math.max(800, Math.min(6000, p.srtt * 2.5));
			for (var sq in p.inflight) {
				if (net.tokens < 1) {
					break;
				}
				var f = p.inflight[sq];
				if (now - f.at > rto) {
					if (++f.tries > MAX_TRIES) {
						closePeer(name, true);
						break;
					}
					f.at = now;
					net.tokens--;
					net.rate = Math.max(4, net.rate * 0.92); // pieces getting lost: slow down
					piece(name, p, 1, f.data, f.seq + f.tries);
				}
			}
			while (!p.gone && net.tokens >= 1 && p.outLen > 0 && p.inflightN < WINDOW) {
				var body = takeBytes(p, PIECE), data = new Uint8Array(4 + body.length);
				putU32(data, 0, p.nextSeq);
				data.set(body, 4);
				p.inflight[p.nextSeq] = { seq: p.nextSeq, data: data, at: now, sent: now, tries: 0 };
				p.inflightN++;
				net.tokens--;
				piece(name, p, 1, data, p.nextSeq);
				p.nextSeq++;
			}
		}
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
		if (p.net) {
			if (!tell && p.open) {
				try { window.AeroNet.world.send(name, p.id, 3, new Uint8Array(1), 0); } catch (e) {} // "goodbye"
			}
			try { window.AeroNet.world.stop(name); } catch (e) {}
		}
		try { if (p.dc) p.dc.close(); } catch (e) {}
		try { if (p.pc) p.pc.close(); } catch (e) {}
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
			if (netMode()) {
				newNetPeer(host, id);
				outbox.push({ to: host, id: id, data: { net: "hi" } });
				return true;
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
			if (d.net === "hi") {
				// a friend wants to join our world through the built-in network: wait for the game to say yes
				if (window.AeroNet && window.AeroNet.world) {
					newNetPeer(from, id).pending = true;
					happenings.push({ type: "request", peer: from });
				}
				return;
			}
			if (d.net === "ok" || d.net === "no") {
				if (p && p.net && p.id === id) {
					if (d.net === "ok") {
						openNet(from, p);
					} else {
						closePeer(from, true);
					}
				}
				return;
			}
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
			if (p && p.net && p.pending) {
				p.pending = false;
				outbox.push({ to: peer, id: p.id, data: { net: "ok" } });
				openNet(peer, p);
				return;
			}
			if (p && p.offer && !p.answered) {
				p.answered = true;
				answer(peer, p);
			}
		},
		reject: function (peer) {
			var p = peers[peer];
			if (p && p.net) {
				outbox.push({ to: peer, id: p.id, data: { net: "no" } });
			}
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
			if (p.net) {
				if (p.outLen > 64 * 1024 * 1024) {
					closePeer(peer, true); // the relays can't keep up at all
					return false;
				}
				var rec = new Uint8Array(4 + bytes.length);
				putU32(rec, 0, bytes.length);
				rec.set(new Uint8Array(bytes.buffer, bytes.byteOffset, bytes.length), 4);
				p.out.push(rec);
				p.outLen += rec.length;
				return true;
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
		/** "net" (built-in network) or "rtc", for a friend's connection; "" if none. */
		via: function (peer) {
			var p = peers[peer];
			return p ? (p.net ? "net" : "rtc") : "";
		},
		/** Counts for tests and "is it working?": pieces in flight, waiting bytes, the pace. */
		stats: function (peer) {
			var p = peers[peer];
			return JSON.stringify(p && p.net ? { inflight: p.inflightN, waiting: p.outLen, sent: p.nextSeq, got: p.recvNext,
				rate: Math.round(net.rate), rtt: Math.round(p.srtt) } : {});
		},
		closeAll: function () {
			for (var k in peers) {
				closePeer(k, false);
			}
			outbox = [];
		}
	};
})();
