// Aero Client: lets Aero Client open like an app and play with no internet.
// Each release gets its own box of saved files ("cache"); old boxes are thrown
// away when a new release arrives. tools/site_build.py fills in the name.
"use strict";
var CACHE = "aero-__AERO_CACHE__";
var KEY = "__AERO_KEY__";
// the launcher and the small files it needs
var CORE = ["./", "manifest.webmanifest", "logo.png", "emblem.png", "favicon.png", "icon-192.png", "icon-512.png",
	"aero-pixel.ttf", "aero-pixel-bold.ttf", "versions.json", "build.json", "lang/en_us.lang"];
// the game itself (about 30 MB): saved too, best effort
var GAME = ["classes.js?v=" + KEY, "assets.epk?v=" + KEY];

self.addEventListener("install", function (event) {
	event.waitUntil(caches.open(CACHE).then(function (box) {
		return box.addAll(CORE).then(function () {
			return Promise.all(GAME.map(function (url) {
				return box.add(url).catch(function () { }); // (saved later, when the launcher downloads it)
			}));
		});
	}).then(function () {
		return self.skipWaiting();
	}));
});

self.addEventListener("activate", function (event) {
	event.waitUntil(caches.keys().then(function (names) {
		return Promise.all(names.map(function (name) {
			if (name.indexOf("aero-") === 0 && name !== CACHE) return caches.delete(name);
			return null;
		}));
	}).then(function () {
		return self.clients.claim();
	}));
});

function fromNetworkFirst(request) {
	// the launcher page and its lists: the newest when online, the saved copy when not
	return caches.open(CACHE).then(function (box) {
		var network = fetch(request).then(function (response) {
			if (response && response.ok && response.type === "basic") box.put(request, response.clone());
			return response;
		});
		var limit = new Promise(function (resolve) { setTimeout(resolve, 6000); });
		return Promise.race([network, limit.then(function () { return null; })]).then(function (response) {
			if (response) return response;
			return box.match(request, { ignoreSearch: true }).then(function (saved) { return saved || network; });
		}).catch(function () {
			return box.match(request, { ignoreSearch: true }).then(function (saved) {
				if (saved) return saved;
				if (request.mode === "navigate") return box.match("./");
				return Response.error();
			});
		});
	});
}

function fromSavedFirst(request) {
	// the game files (named by release) and pictures: saved copy first
	return caches.open(CACHE).then(function (box) {
		return box.match(request).then(function (saved) {
			if (saved) return saved;
			return fetch(request).then(function (response) {
				if (response && response.ok && response.type === "basic" && response.status === 200) box.put(request, response.clone());
				return response;
			});
		});
	});
}

self.addEventListener("fetch", function (event) {
	var request = event.request;
	if (request.method !== "GET" || request.headers.has("range")) return;
	var url = new URL(request.url);
	if (url.origin !== self.location.origin) return; // (the friends network, servers and the like go straight out)
	var path = url.pathname;
	if (request.mode === "navigate" || /\/$/.test(path) || /\.(html|json|webmanifest)$/.test(path)) {
		event.respondWith(fromNetworkFirst(request));
	} else {
		event.respondWith(fromSavedFirst(request));
	}
});
