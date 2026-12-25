package net.aeroclient.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes private things out of text that leaves the game (bug reports, crash reports): IP addresses, server and relay
 * addresses, e-mail addresses, keys and tokens, the parts of links after "?", and your own names. What's left is
 * enough to find a bug, and safe to send to anyone or show on a shared screen.
 */
public final class Privacy {

	/** Real IPs only (0-255, no leading zeros, not stuck to a word), so versions like ubuntu0.24.04.1 stay. */
	private static final String OCTET = "(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)";
	private static final Pattern IPV4 = Pattern.compile("(?<![\\w.])(?:" + OCTET + "\\.){3}" + OCTET + "(?![\\w.])");
	/** At least 3 colons, with "::" or a letter a-f in it, so clock times like 10:42:11 stay. */
	private static final Pattern IPV6 = Pattern.compile("(?i)(?<![\\w:])(?:[0-9a-f]{0,4}:){3,7}[0-9a-f]{0,4}(?![\\w:])");
	private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");
	private static final Pattern SOCKET = Pattern.compile("(?i)\\bwss?://[^\\s\"'<>,)\\]]+");
	private static final Pattern QUERY = Pattern.compile("(?i)(\\bhttps?://[^\\s\"'<>?#]+)[?#][^\\s\"'<>]*");
	/** Keys in the built-in network's format (a secret one starts with nsec1). */
	private static final Pattern BECH32 = Pattern.compile("(?i)\\b(?:nsec|npub|nprofile|nevent|note)1[02-9ac-hj-np-z]{20,}");
	private static final Pattern HEX = Pattern.compile("(?i)\\b[0-9a-f]{32,}\\b");
	private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_\\-+/=]{40,}");

	private Privacy() {
	}

	/**
	 * The same text with private things replaced by [IP hidden], [server hidden] and so on. Names: your game name and
	 * your Aero account name become [you] (pass any others you want hidden too).
	 */
	public static String scrub(String text, String... names) {
		if (text == null || text.isEmpty()) {
			return text;
		}
		String s = text;
		s = BECH32.matcher(s).replaceAll("[key hidden]");
		s = SOCKET.matcher(s).replaceAll("[server hidden]");
		s = QUERY.matcher(s).replaceAll("$1?[hidden]");
		s = EMAIL.matcher(s).replaceAll("[e-mail hidden]");
		s = IPV4.matcher(s).replaceAll("[IP hidden]");
		s = replaceIpv6(s);
		s = HEX.matcher(s).replaceAll("[hidden]");
		s = TOKEN.matcher(s).replaceAll("[hidden]");
		for (String n : yourNames(names)) {
			if (n != null && n.length() >= 3) {
				s = s.replaceAll("(?i)(?<![\\w])" + Pattern.quote(n) + "(?![\\w])", "[you]");
			}
		}
		return s;
	}

	private static String replaceIpv6(String s) {
		Matcher m = IPV6.matcher(s);
		StringBuffer out = new StringBuffer();
		while (m.find()) {
			String g = m.group();
			boolean looksLikeIp = g.contains("::") || g.matches("(?i).*[a-f].*");
			m.appendReplacement(out, looksLikeIp ? "[IP hidden]" : Matcher.quoteReplacement(g));
		}
		m.appendTail(out);
		return out.toString();
	}

	private static String[] yourNames(String[] extra) {
		String game = null, account = null;
		try {
			game = net.lax1dude.eaglercraft.profile.EaglerProfile.getName();
		} catch (Throwable t) {
		}
		try {
			if (net.aeroclient.account.AeroAccount.isLoggedIn()) {
				account = net.aeroclient.account.AeroAccount.getUsername();
			}
		} catch (Throwable t) {
		}
		String[] all = new String[2 + (extra == null ? 0 : extra.length)];
		all[0] = game;
		all[1] = account;
		for (int i = 2; i < all.length; i++) {
			all[i] = extra[i - 2];
		}
		return all;
	}
}
