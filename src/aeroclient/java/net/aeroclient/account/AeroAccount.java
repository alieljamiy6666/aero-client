package net.aeroclient.account;

import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;

/**
 * The Aero account you're logged in with, or guest mode. It's not a
 * Microsoft account: just a username and password made for Aero Client.
 *
 * Only the username and a login token are kept on this computer (never the
 * password). The token is saved apart from the client settings, so it's never
 * part of an exported profile.
 */
public final class AeroAccount {

	/** What a request did: ok, plus a message to show when it didn't work. */
	public interface Result {
		void done(boolean ok, String message, JSONObject json);
	}

	private static final String STORAGE_KEY = "aeroaccount";

	private static String username = "";
	private static String token = "";
	private static boolean guest = false;
	private static boolean loaded = false;

	private AeroAccount() {
	}

	// ---------------- what's saved on this computer ----------------

	private static boolean useNameNext = false;

	private static void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		try {
			byte[] data = EagRuntime.getStorage(STORAGE_KEY);
			if (data != null) {
				JSONObject json = new JSONObject(new String(data, StandardCharsets.UTF_8));
				username = json.optString("username", "");
				token = json.optString("token", "");
				guest = json.optBoolean("guest", false);
				useNameNext = json.optBoolean("useName", false); // set by the Aero Launcher's setup
			}
		} catch (Throwable t) {
			username = "";
			token = "";
			guest = false;
		}
	}

	private static void save() {
		try {
			JSONObject json = new JSONObject();
			json.put("username", username);
			json.put("token", token);
			json.put("guest", guest);
			EagRuntime.setStorage(STORAGE_KEY, json.toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't save the Aero account");
			AeroClient.LOGGER.error(t);
		}
	}

	/** True when logged in to an Aero account. */
	public static boolean isLoggedIn() {
		load();
		return !token.isEmpty() && !username.isEmpty();
	}

	/** True when the player picked "Play as a guest". */
	public static boolean isGuest() {
		load();
		return guest && !isLoggedIn();
	}

	/** The account's username ("" when not logged in). */
	public static String getUsername() {
		load();
		return isLoggedIn() ? username : "";
	}

	/** The login token for requests (only for this package and the social features). */
	public static String getToken() {
		load();
		return token;
	}

	/** Play without an account. Friends and chat need one; everything else works. */
	public static void playAsGuest() {
		load();
		guest = true;
		save();
	}

	private static void loggedIn(JSONObject json) {
		username = json.optString("username", "");
		token = json.optString("token", "");
		guest = false;
		save();
	}

	private static void forget() {
		username = "";
		token = "";
		save();
	}

	private static String message(JSONObject json, String fallback) {
		String m = json.optString("error", "");
		return m.isEmpty() ? fallback : m;
	}

	// ---------------- talking to the Aero server ----------------

	/** Makes a new account. On success the answer has a "recoveryCode" to show once. */
	public static void signUp(String name, String password, Result result) {
		JSONObject body = new JSONObject().put("username", name.trim()).put("password", password);
		AeroHttp.request("/api/signup", body, null, (status, json) -> {
			if (status == 200 && json.has("token")) {
				loggedIn(json);
				AeroClient.LOGGER.info("Aero account: signed up as " + username);
				result.done(true, "", json);
			} else {
				result.done(false, message(json, "Couldn't make the account. Try again."), json);
			}
		});
	}

	public static void logIn(String name, String password, Result result) {
		JSONObject body = new JSONObject().put("username", name.trim()).put("password", password);
		AeroHttp.request("/api/login", body, null, (status, json) -> {
			if (status == 200 && json.has("token")) {
				loggedIn(json);
				AeroClient.LOGGER.info("Aero account: logged in as " + username);
				result.done(true, "", json);
			} else {
				result.done(false, message(json, "Couldn't log in. Try again."), json);
			}
		});
	}

	/** Forgot the password: the recovery code sets a new one (and gives a new recovery code). */
	public static void recover(String name, String recoveryCode, String newPassword, Result result) {
		JSONObject body = new JSONObject().put("username", name.trim()).put("recoveryCode", recoveryCode)
				.put("newPassword", newPassword);
		AeroHttp.request("/api/recover", body, null, (status, json) -> {
			if (status == 200 && json.has("token")) {
				loggedIn(json);
				result.done(true, "", json);
			} else {
				result.done(false, message(json, "Couldn't reset the password. Try again."), json);
			}
		});
	}

	public static void changePassword(String oldPassword, String newPassword, Result result) {
		JSONObject body = new JSONObject().put("oldPassword", oldPassword).put("newPassword", newPassword);
		AeroHttp.request("/api/password", body, getToken(), (status, json) -> {
			if (status == 401 && !json.optString("error", "").contains("current password")) {
				forget();
			}
			result.done(status == 200, message(json, "Couldn't change the password."), json);
		});
	}

	/** Deletes the account for good (needs the password). */
	public static void deleteAccount(String password, Result result) {
		AeroHttp.request("/api/delete", new JSONObject().put("password", password), getToken(), (status, json) -> {
			if (status == 200) {
				forget();
			}
			result.done(status == 200, message(json, "Couldn't delete the account."), json);
		});
	}

	/** Logs out here (and ends this login on the server too, if it can be reached). */
	public static void logOut() {
		if (isLoggedIn()) {
			AeroHttp.request("/api/logout", new JSONObject(), getToken(), (status, json) -> {
			});
		}
		forget();
	}

	/** Called when Aero Client starts: checks the saved login still works. */
	public static void check() {
		load();
		if (useNameNext) {
			// the Aero Launcher's setup asked to play with the account's name
			useNameNext = false;
			if (isLoggedIn()) {
				try {
					net.lax1dude.eaglercraft.profile.EaglerProfile.setName(username);
					net.lax1dude.eaglercraft.profile.EaglerProfile.save();
					AeroClient.LOGGER.info("Aero account: playing as " + username + " (set up in the launcher)");
				} catch (Throwable t) {
				}
			}
			save();
		}
		if (!isLoggedIn() || !AeroServer.isSetUp()) {
			return;
		}
		AeroHttp.request("/api/me", null, getToken(), (status, json) -> {
			if (status == 200) {
				String name = json.optString("username", username);
				if (!name.equals(username)) {
					username = name;
					save();
				}
			} else if (status == 401) {
				forget();
				Toasts.info("Logged out of Aero", "Your login ended. Log in again in Aero Settings.");
			}
			// can't reach the server: stay logged in and try again next time
		});
	}
}
