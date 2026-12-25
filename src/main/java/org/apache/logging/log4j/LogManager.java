/*
 * Copyright (c) 2022-2024 lax1dude. All Rights Reserved.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * 
 */

package org.apache.logging.log4j;

import java.util.HashMap;
import java.util.Map;

public class LogManager {
	
	private static final Map<String,Logger> loggerInstances = new HashMap<>();
	
	public static final Object logLock = new Object();
	public static Level logLevel = Level.DEBUG;
	public static ILogRedirector logRedirector = null;

	// Aero Client: the last lines logged, for the bug report screen (net.aeroclient.gui.AeroBugReportScreen)
	private static final String[] recent = new String[200];
	private static int recentNext = 0;
	private static int recentCount = 0;

	static void remember(String line) {
		recent[recentNext] = line.length() > 400 ? line.substring(0, 400) + "..." : line;
		recentNext = (recentNext + 1) % recent.length;
		if(recentCount < recent.length) {
			++recentCount;
		}
	}

	/** Aero Client: the last lines logged (up to 200), oldest first. */
	public static java.util.List<String> recentLines() {
		synchronized(logLock) {
			java.util.List<String> out = new java.util.ArrayList<>(recentCount);
			for(int i = 0; i < recentCount; ++i) {
				out.add(recent[(recentNext - recentCount + i + recent.length) % recent.length]);
			}
			return out;
		}
	}
	
	public static Logger getLogger() {
		return getLogger("Minecraft");
	}
	
	public static Logger getLogger(String name) {
		Logger ret;
		synchronized(loggerInstances) {
			ret = loggerInstances.get(name);
			if(ret == null) {
				ret = new Logger(name);
			}
		}
		return ret;
	}
	
	public static void setLevel(Level lv) {
		logLevel = lv;
	}

}