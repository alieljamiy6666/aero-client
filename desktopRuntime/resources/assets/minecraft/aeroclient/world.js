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
	// a receipt are sent again. It goes at a pace the free relays can take (starts at 20 pieces a second, faster
	// while nothing gets lost, slower only when pieces really go missing, not when receipts are just late: a busy
	// computer runs its timers late), each piece to one relay in turn so they share the load. Receipts go back as
	// pieces arrive and new pieces go out as receipts arrive, so it doesn't wait for a timer.
	// A piece: [number][when it was sent], then the stream's bytes. A receipt: [next needed][which of the 32 after
	// that it has][the "when" of the newest piece it got], so the round trip is measured even for pieces sent
	// again, and a slow computer on the other end (late receipts) makes it wait longer, not send more. Each
	// piece sent again waits twice as long as the time before.
	var PIECE = 16000, WINDOW = 64, MAX_TRIES = 12, MIN_RATE = 6, MAX_RATE = 40, BATCH_MS = 80, HEAD = 8;
	var net = { rate: 20, tokens: 10, last: 0, timer: null, off: null, slowedAt: 0 };

	/** Pieces are really going missing (not just late): slow down, at most once per round trip. */
	function slowDown(p) {
		var now = Date.now();
		if (now - net.slowedAt > Math.max(300, p.srtt)) {
			net.slowedAt = now;
			net.rate = Math.max(MIN_RATE, net.rate * 0.8);
		}
	}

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
			var lag = window.AERO_WORLD_LAG > 0 && /^(localhost|127\.0\.0\.1)$/.test(location.hostname) ? window.AERO_WORLD_LAG : 0;
			if (lag) { // tests on this computer only: pretend this computer is so busy it reads everything late
				setTimeout(function () { handleNet(e); }, lag);
				return;
			}
			handleNet(e);
		});
		// (a chain of timeouts, not setInterval: in a hidden tab kept awake for Host World, timeouts run on the keep-awake
		// worker's timers, so receipts and resends keep flowing)
		(function pumpLoop() {
			try {
				netPump();
			} finally {
				net.timer = setTimeout(pumpLoop, 30);
			}
		})();
	}

	function handleNet(e) {
		var p = peers[e.from];
		if (!p || !p.net || p.gone || e.id !== p.id) {
			return;
		}
		p.heard = Date.now();
		if (e.kind === 1) {
			gotPiece(p, e.payload);
			if (p.ackDirty && Date.now() - p.lastAck > 80) {
				sendReceipt(e.from, p); // straight away, not on the next timer
			}
		} else if (e.kind === 2) {
			gotReceipt(p, e.payload);
			sendNew(e.from, p, Date.now()); // room for more: send it now
		} else if (e.kind === 3) {
			closePeer(e.from, true, "they said goodbye");
		}
	}

	function newNetPeer(name, id) {
		closePeer(name, false);
		var now = Date.now();
		var p = {
			net: true, id: id, open: false, gone: false, pending: false, inbox: [], created: now, heard: now,
			out: [], outLen: 0, nextSeq: 0, inflight: {}, inflightN: 0,
			recvNext: 0, recvBuf: {}, rbuf: new Uint8Array(0), ackDirty: false, lastAck: 0, srtt: 1200, resent: 0,
			echo: 0, queuedAt: 0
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
		var b = new Uint8Array(12), bits = 0;
		putU32(b, 0, p.recvNext);
		putU32(b, 8, p.echo >>> 0);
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
		if (b.length < 12) {
			return;
		}
		var cum = u32(b, 0), bits = u32(b, 4), now = Date.now();
		var echo = u32(b, 8), sample = ((now >>> 0) - echo) >>> 0;
		if (echo && sample < 120000) {
			p.srtt = p.srtt * 0.8 + sample * 0.2; // works for pieces sent again too
		}
		function done(sq) {
			var f = p.inflight[sq];
			if (!f) {
				return;
			}
			delete p.inflight[sq];
			p.inflightN--;
			net.rate = Math.min(MAX_RATE, net.rate + 0.25); // getting through: a little faster
		}
		for (var sq in p.inflight) {
			if (+sq < cum) {
				done(sq);
			}
		}
		var highest = -1;
		for (var i = 0; i < 32; i++) {
			if (bits & (1 << i)) {
				done(cum + 1 + i);
				highest = cum + 1 + i;
			}
		}
		// pieces after the missing one(s) arrived: those are really lost, send them again now
		if (highest > cum) {
			for (var m = cum; m < highest; m++) {
				var f = p.inflight[m];
				if (f && !f.lost && now - f.at > Math.max(200, p.srtt)) {
					f.lost = true; // the pump sends it first thing
				}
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
		if (b.length < HEAD) {
			return;
		}
		var sq = u32(b, 0);
		p.echo = u32(b, 4);
		p.ackDirty = true;
		if (sq < p.recvNext || p.recvBuf[sq] || sq > p.recvNext + 4096) {
			return; // had it already (a receipt goes back anyway)
		}
		p.recvBuf[sq] = b.subarray(HEAD);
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

	function refill(now) {
		net.tokens = Math.min(Math.max(net.rate, 8), net.tokens + net.rate * (now - (net.last || now)) / 1000);
		net.last = now;
	}

	/** Pieces with no receipt for a while (or reported missing): again. */
	function resend(name, p, now) {
		refill(now);
		var rto = Math.max(1500, Math.min(20000, p.srtt * 2 + 500));
		for (var sq in p.inflight) {
			if (net.tokens < 1 || p.gone) {
				break;
			}
			var f = p.inflight[sq];
			if (now - f.at > (f.lost ? 0 : Math.min(60000, rto * Math.pow(2, f.tries)))) {
				if (++f.tries > MAX_TRIES) {
					closePeer(name, true, "piece " + f.seq + " never got a receipt");
					break;
				}
				if (f.lost || f.tries > 1) {
					slowDown(p); // missing for real (not just a late receipt)
				}
				f.lost = false;
				f.at = now;
				p.resent++;
				net.tokens--;
				putU32(f.data, 4, now >>> 0);
				piece(name, p, 1, f.data, f.seq + f.tries);
			}
		}
	}

	/** New pieces, as far as the pace and the window allow. */
	function sendNew(name, p, now) {
		refill(now);
		while (!p.gone && p.open && net.tokens >= 1 && p.outLen > 0 && p.inflightN < WINDOW) {
			if (p.outLen < PIECE && now - p.queuedAt < BATCH_MS) {
				break; // a moment for more packets to go in this piece (fewer, fuller pieces)
			}
			var body = takeBytes(p, PIECE), data = new Uint8Array(HEAD + body.length);
			putU32(data, 0, p.nextSeq);
			putU32(data, 4, now >>> 0);
			data.set(body, HEAD);
			p.inflight[p.nextSeq] = { seq: p.nextSeq, data: data, at: now, sent: now, tries: 0 };
			p.inflightN++;
			net.tokens--;
			piece(name, p, 1, data, p.nextSeq);
			p.nextSeq++;
			p.queuedAt = now;
		}
	}

	function netStats(p) {
		return "sent " + p.nextSeq + " pieces (" + p.resent + " again), got " + p.recvNext + ", waiting for receipts " + p.inflightN
			+ ", to send " + p.outLen + " bytes, pace " + Math.round(net.rate) + "/s, round trip " + Math.round(p.srtt) + " ms";
	}

	function netPump() {
		var now = Date.now();
		if (now - (net.statsAt || 0) > 5000) { // how it's going, for tests and "why is it slow?"
			net.statsAt = now;
			for (var sn in peers) {
				if (peers[sn].net && peers[sn].open) {
					console.log("[world] " + sn + ": " + netStats(peers[sn]));
				}
			}
		}
		for (var name in peers) {
			var p = peers[name];
			if (!p.net || p.gone) {
				continue;
			}
			if (!p.open) {
				if (now - p.created > 45000) {
					closePeer(name, true, "never got going"); // never got going
				}
				continue;
			}
			// (a minute, not 30 s: a slow computer can stop for half a minute while it builds the world after joining)
			if (now - p.heard > 60000) {
				closePeer(name, true, "nothing from them for 60 s"); // nothing from them for a long time
				continue;
			}
			if ((p.ackDirty && now - p.lastAck > 120) || now - p.lastAck > 4000) {
				sendReceipt(name, p); // the 4 s one also says "still here"
			}
			resend(name, p, now);
			sendNew(name, p, now);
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

	function closePeer(name, tell, why) {
		var p = peers[name];
		if (!p) {
			return;
		}
		if (p.net) {
			console.log("[world] " + name + ": closed (" + (why || (tell ? "connection ended" : "closed by the game")) + ") " + netStats(p));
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
					closePeer(peer, true, "too much waiting to be sent"); // the relays can't keep up at all
					return false;
				}
				var rec = new Uint8Array(4 + bytes.length);
				putU32(rec, 0, bytes.length);
				rec.set(new Uint8Array(bytes.buffer, bytes.byteOffset, bytes.length), 4);
				var t = Date.now();
				if (!p.outLen) {
					p.queuedAt = t;
				}
				p.out.push(rec);
				p.outLen += rec.length;
				if (p.open && p.outLen >= PIECE) {
					sendNew(peer, p, t); // a full piece is ready: no need to wait
				}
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
			return JSON.stringify(p && p.net ? { inflight: p.inflightN, waiting: p.outLen, sent: p.nextSeq, resent: p.resent,
				got: p.recvNext, rate: Math.round(net.rate), rtt: Math.round(p.srtt) } : {});
		},
		closeAll: function () {
			for (var k in peers) {
				closePeer(k, false);
			}
			outbox = [];
		}
	};
})();
