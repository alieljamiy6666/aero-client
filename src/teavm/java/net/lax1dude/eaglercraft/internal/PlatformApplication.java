package net.lax1dude.eaglercraft.internal;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.browser.Storage;
import org.teavm.jso.browser.TimerHandler;
import org.teavm.jso.browser.Window;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.css.CSSStyleDeclaration;
import org.teavm.jso.dom.events.Event;
import org.teavm.jso.dom.events.EventListener;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLElement;
import org.teavm.jso.dom.html.HTMLInputElement;
import org.teavm.jso.typedarrays.ArrayBuffer;

import net.lax1dude.eaglercraft.Base64;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.internal.buffer.EaglerArrayBufferAllocator;
import net.lax1dude.eaglercraft.internal.teavm.DebugConsoleWindow;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMBlobURLHandle;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMBlobURLManager;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils;

/**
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
public class PlatformApplication {

	public static void openLink(String url) {
		if(url.indexOf(':') == -1) {
			url = "http://" + url;
		}
		URI parsedURL;
		try {
			parsedURL = new URI(url);
		}catch(URISyntaxException ex) {
			PlatformRuntime.logger.error("Refusing to open invalid URL: {}", url);
			return;
		}
		try {
			Window.current().open(parsedURL.toString(), "_blank", "noopener,noreferrer");
		}catch(Throwable t) {
			PlatformRuntime.logger.error("Exception opening link!");
		}
	}

	// Aero Client: copy and paste work without the white "Please enter the text to paste" /
	// "Here is the text you're trying to copy" pop-ups.
	public static void setClipboard(String text) {
		try {
			setClipboard0(text);
		}catch(Throwable t) {
			PlatformRuntime.logger.error("Exception setting clipboard data");
		}
	}

	public static String getClipboard() {
		// the browser already handed over the text with Ctrl+V (see PlatformInput)
		String ret = PlatformInput.takePastedText();
		if(ret != null) {
			return ret;
		}
		try {
			ret = getClipboard0();
		}catch(Throwable t) {
			PlatformRuntime.logger.error("Exception getting clipboard data");
		}
		return ret != null ? ret : "";
	}

	@JSFunctor
	private static interface StupidFunctionResolveString extends JSObject {
		void resolveStr(String s);
	}
	
	@Async
	private static native String getClipboard0();
	
	private static void getClipboard0(final AsyncCallback<String> cb) {
		final long start = PlatformRuntime.steadyTimeMillis();
		getClipboard1(new StupidFunctionResolveString() {
			@Override
			public void resolveStr(String s) {
				if(PlatformRuntime.steadyTimeMillis() - start > 500l) {
					PlatformInput.unpressCTRL = true;
				}
				cb.complete(s);
			}
		});
	}
	
	@JSBody(params = { "cb" }, script = "if(!navigator.clipboard) { cb(null); } else if (!navigator.clipboard.readText) cb(null); else navigator.clipboard.readText().then(function(s) { cb((typeof s === \"string\") ? s : null); }, function(err) { cb(null); });")
	private static native void getClipboard1(StupidFunctionResolveString cb);
	
	// Aero Client: writes with the Clipboard API, and if that isn't there or is refused (pages
	// that aren't https, some school Chromebooks), copies through a hidden text box instead
	@JSBody(params = { "str" }, script = "function old(s) { try { var a = document.createElement(\"textarea\"); a.value = s;"
			+ " a.setAttribute(\"readonly\", \"\"); a.style.position = \"fixed\"; a.style.left = \"-9999px\"; a.style.top = \"0\"; a.style.opacity = \"0\";"
			+ " var f = document.activeElement; document.body.appendChild(a); a.select(); var ok = document.execCommand(\"copy\");"
			+ " document.body.removeChild(a); if (f && f.focus) f.focus(); return ok; } catch (e) { return false; } }"
			+ " if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(str).then(function() {}, function() { old(str); }); return true; }"
			+ " return old(str);")
	private static native boolean setClipboard0(String str);
	
	public static void setLocalStorage(String name, byte[] data) {
		setLocalStorage(name, data, true);
	}
	
	public static void setLocalStorage(String name, byte[] data, boolean hooks) {
		IClientConfigAdapter adapter = PlatformRuntime.getClientConfigAdapter();
		String eagName = adapter.getLocalStorageNamespace() + "." + name;
		String b64 = data != null ? Base64.encodeBase64String(data) : null;
		try {
			Storage s = Window.current().getLocalStorage();
			if(s != null) {
				if(b64 != null) {
					s.setItem(eagName, b64);
				}else {
					s.removeItem(eagName);
				}
			}
		}catch(Throwable t) {
		}
		if(hooks) {
			adapter.getHooks().callLocalStorageSavedHook(name, b64);
		}
	}
	
	public static byte[] getLocalStorage(String name) {
		return getLocalStorage(name, true);
	}
	
	public static byte[] getLocalStorage(String name, boolean hooks) {
		IClientConfigAdapter adapter = PlatformRuntime.getClientConfigAdapter();
		String eagName = adapter.getLocalStorageNamespace() + "." + name;
		byte[] hooked = null;
		if(hooks) {
			String hookedStr = adapter.getHooks().callLocalStorageLoadHook(eagName);
			if(hookedStr != null) {
				try {
					hooked = Base64.decodeBase64(hookedStr);
				}catch(Throwable t) {
					PlatformRuntime.logger.error("Invalid Base64 recieved from local storage hook!");
					hooked = null;
				}
			}
		}
		if(hooked == null) {
			try {
				Storage s = Window.current().getLocalStorage();
				if(s != null) {
					String str = s.getItem(eagName);
					if(str != null) {
						return Base64.decodeBase64(str);
					}else {
						return null;
					}
				}else {
					return null;
				}
			}catch(Throwable t) {
				return null;
			}
		}else {
			return hooked;
		}
	}
	
	private static final DateFormat dateFormatSS = new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss");
	
	public static String saveScreenshot() {
		PlatformOpenGL._wglBindFramebuffer(0x8D40, null);
		int w = PlatformInput.getWindowWidth();
		int h = PlatformInput.getWindowHeight();
		ByteBuffer buf = PlatformRuntime.allocateByteBuffer(w * h * 4);
		PlatformOpenGL._wglReadPixels(0, 0, w, h, 6408, 5121, buf);
		for(int i = 3, l = buf.remaining(); i < l; i += 4) {
			buf.put(i, (byte)0xFF);
		}
		String name = "screenshot_" + dateFormatSS.format(new Date()).toString() + ".png";
		HTMLCanvasElement copyCanvas = (HTMLCanvasElement) Window.current().getDocument().createElement("canvas");
		copyCanvas.setWidth(w);
		copyCanvas.setHeight(h);
		CanvasRenderingContext2D ctx = (CanvasRenderingContext2D) copyCanvas.getContext("2d", PlatformAssets.youEagler());
		putImageData(ctx, EaglerArrayBufferAllocator.getDataView8(buf).getBuffer(), w, h);
		PlatformRuntime.freeByteBuffer(buf);
		downloadScreenshot(copyCanvas, name, PlatformRuntime.parent);
		return name;
	}

	@JSBody(params = { "ctx", "buffer", "w", "h" }, script = "var imgData = ctx.createImageData(w, h); var ww = w * 4; for(var i = 0; i < h; ++i) { imgData.data.set(new Uint8ClampedArray(buffer, (h - i - 1) * ww, ww), i * ww); } ctx.putImageData(imgData, 0, 0);")
	private static native void putImageData(CanvasRenderingContext2D ctx, ArrayBuffer buffer, int w, int h);

	@JSBody(params = { "cvs", "name", "parentElement" }, script =
			"var vigg = function(el, url){" +
			"el.style.position = \"absolute\";" +
			"el.style.left = \"0px\";" +
			"el.style.top = \"0px\";" +
			"el.style.zIndex = \"-100\";" +
			"el.style.color = \"transparent\";" +
			"el.innerText = \"Download Screenshot\";" +
			"el.href = url;" +
			"el.target = \"_blank\";" +
			"el.download = name;" +
			"parentElement.appendChild(el);" +
			"setTimeout(function() { el.click();" +
			"setTimeout(function() { parentElement.removeChild(el); }, 50);" +
			"}, 50);" +
			"}; setTimeout(function() { vigg(document.createElement(\"a\"), cvs.toDataURL(\"image/png\")); }, 50);")
	private static native void downloadScreenshot(HTMLCanvasElement cvs, String name, HTMLElement parentElement);

	public static void showPopup(final String msg) {
		Window.setTimeout(new TimerHandler() {
			@Override
			public void onTimer() {
				Window.alert(msg);
			}
		}, 1);
	}

	@JSFunctor
	private static interface FileChooserCallback extends JSObject {
		void accept(String name, ArrayBuffer buffer);
	}

	private static class FileChooserCallbackImpl implements FileChooserCallback {

		private static final FileChooserCallbackImpl instance = new FileChooserCallbackImpl();

		@Override
		public void accept(String name, ArrayBuffer buffer) {
			fileChooserHasResult = true;
			if(name == null) {
				fileChooserResultObject = null;
			}else {
				fileChooserResultObject = new FileChooserResult(name, TeaVMUtils.wrapByteArrayBuffer(buffer));
			}
		}

	}

	private static final int FILE_CHOOSER_IMPL_CORE = 0;
	private static final int FILE_CHOOSER_IMPL_LEGACY = 1;
	private static int fileChooserImpl = -1;
	private static boolean fileChooserHasResult = false;
	private static FileChooserResult fileChooserResultObject = null;
	private static HTMLInputElement fileChooserElement = null;
	private static HTMLElement fileChooserMobileElement = null;

	@JSBody(params = { "inputElement", "callback" }, script = 
			"if(inputElement.files.length > 0) {"
			+ "var eag = function(value){"
			+ "value.arrayBuffer().then(function(arr){ callback(value.name, arr); })"
			+ ".catch(function(){ callback(null, null); });"
			+ "}; eag(inputElement.files[0]); } else callback(null, null);")
	private static native void getFileChooserResultNew(HTMLInputElement inputElement, FileChooserCallback callback);

	@JSBody(params = { "inputElement", "callback" }, script = 
			"if(inputElement.files.length > 0) {"
			+ "var eag = function(value, reader){"
			+ "reader.addEventListener(\"loadend\",function(evt){ callback(value.name, reader.result); });"
			+ "reader.addEventListener(\"error\",function(evt){ callback(null, null); });"
			+ "reader.readAsArrayBuffer(value);"
			+ "}; eag(inputElement.files[0], new FileReader()); } else callback(null, null);")
	private static native void getFileChooserResultLegacy(HTMLInputElement inputElement, FileChooserCallback callback);

	private static void getFileChooserResult(HTMLInputElement inputElement, FileChooserCallback callback) {
		if(fileChooserImpl == -1) {
			fileChooserImpl = getFileChooserImpl();
			if(fileChooserImpl == FILE_CHOOSER_IMPL_LEGACY) {
				PlatformRuntime.logger.info("Note: using legacy FileReader implementation because File.prototype.arrayBuffer() is not supported");
			}
		}
		switch(fileChooserImpl) {
		case FILE_CHOOSER_IMPL_CORE:
			getFileChooserResultNew(inputElement, callback);
			break;
		case FILE_CHOOSER_IMPL_LEGACY:
			getFileChooserResultLegacy(inputElement, callback);
			break;
		default:
			throw new UnsupportedOperationException();
		}
	}

	@JSBody(params = { }, script = "return (typeof File.prototype.arrayBuffer === \"function\") ? 0 : 1;")
	private static native int getFileChooserImpl();

	@JSBody(params = { "inputElement", "value" }, script = "inputElement.accept = value;")
	private static native void setAcceptSelection(HTMLInputElement inputElement, String value);

	@JSBody(params = { "inputElement", "enable" }, script = "inputElement.multiple = enable;")
	private static native void setMultipleSelection(HTMLInputElement inputElement, boolean enable);

	public static void displayFileChooser(String mime, String ext) {
		clearFileChooserResult();
		final HTMLDocument doc = PlatformRuntime.doc != null ? PlatformRuntime.doc : Window.current().getDocument();
		if(PlatformInput.isLikelyMobileBrowser) {
			final HTMLElement element = fileChooserMobileElement = doc.createElement("div");
			element.getClassList().add("_eaglercraftX_mobile_file_chooser_popup");
			CSSStyleDeclaration decl = element.getStyle();
			// Aero Client: dark like the rest of Aero, readable, and it fits any phone (was white with invisible text)
			decl.setProperty("position", "fixed");
			decl.setProperty("background-color", "#0e1520");
			decl.setProperty("color", "#eaf2fc");
			decl.setProperty("font-family", "system-ui,-apple-system,'Segoe UI',Roboto,Arial,sans-serif");
			decl.setProperty("left", "50%");
			decl.setProperty("top", "50%");
			decl.setProperty("transform", "translate(-50%,-50%)");
			decl.setProperty("width", "min(460px,calc(100vw - 24px))");
			decl.setProperty("max-height", "calc(100vh - 24px)");
			decl.setProperty("overflow", "auto");
			decl.setProperty("box-sizing", "border-box");
			decl.setProperty("border", "1px solid rgba(148,180,220,0.3)");
			decl.setProperty("border-radius", "16px");
			decl.setProperty("box-shadow", "0 20px 60px rgba(0,0,0,0.6)");
			decl.setProperty("padding", "16px 18px");
			decl.setProperty("text-align", "left");
			decl.setProperty("font-size", "16px");
			decl.setProperty("user-select", "none");
			decl.setProperty("z-index", "2147483000");
			final HTMLElement fileChooserTitle = doc.createElement("h3");
			fileChooserTitle.getStyle().setProperty("margin", "0 0 10px");
			fileChooserTitle.appendChild(doc.createTextNode("Pick a file"));
			element.appendChild(fileChooserTitle);
			final HTMLElement inputElementContainer = doc.createElement("p");
			final HTMLInputElement inputElement = fileChooserElement = (HTMLInputElement) doc.createElement("input");
			inputElement.setType("file");
			if(mime == null) {
				setAcceptSelection(inputElement, "." + ext);
			}else {
				setAcceptSelection(inputElement, mime);
			}
			setMultipleSelection(inputElement, false);
			inputElementContainer.appendChild(inputElement);
			element.appendChild(inputElementContainer);
			final HTMLElement fileChooserButtons = doc.createElement("p");
			final HTMLElement fileChooserButtonCancel = doc.createElement("button");
			fileChooserButtonCancel.getClassList().add("_eaglercraftX_mobile_file_chooser_btn_cancel");
			fileChooserButtonCancel.setAttribute("style", "padding:10px 18px;border-radius:12px;border:1px solid rgba(148,180,220,0.3);font:700 16px system-ui,sans-serif;margin-right:8px;background:#1b2433;color:#eaf2fc;"); // Aero Client: big enough to tap
			fileChooserButtonCancel.addEventListener("click", new EventListener<Event>() {
				@Override
				public void handleEvent(Event evt) {
					if(fileChooserMobileElement == element) {
						PlatformRuntime.parent.removeChild(element);
						fileChooserMobileElement = null;
						fileChooserElement = null;
					}
				}
			});
			fileChooserButtonCancel.appendChild(doc.createTextNode("Cancel"));
			fileChooserButtons.appendChild(fileChooserButtonCancel);
			fileChooserButtons.appendChild(doc.createTextNode(" "));
			final HTMLElement fileChooserButtonDone = doc.createElement("button");
			fileChooserButtonDone.getClassList().add("_eaglercraftX_mobile_file_chooser_btn_done");
			fileChooserButtonDone.setAttribute("style", "padding:10px 18px;border-radius:12px;border:1px solid rgba(148,180,220,0.3);font:700 16px system-ui,sans-serif;margin-right:8px;background:#38bdf8;color:#04121e;"); // Aero Client: big enough to tap
			fileChooserButtonDone.addEventListener("click", new EventListener<Event>() {
				@Override
				public void handleEvent(Event evt) {
					if(fileChooserMobileElement == element) {
						getFileChooserResult(inputElement, FileChooserCallbackImpl.instance);
						PlatformRuntime.parent.removeChild(element);
						fileChooserMobileElement = null;
						fileChooserElement = null;
					}
				}
			});
			fileChooserButtonDone.appendChild(doc.createTextNode("Done"));
			fileChooserButtons.appendChild(fileChooserButtonDone);
			element.appendChild(fileChooserButtons);
			PlatformRuntime.parent.appendChild(element);
		}else {
			final HTMLInputElement inputElement = fileChooserElement = (HTMLInputElement) doc.createElement("input");
			inputElement.setType("file");
			CSSStyleDeclaration decl = inputElement.getStyle();
			decl.setProperty("position", "absolute");
			decl.setProperty("left", "0px");
			decl.setProperty("top", "0px");
			decl.setProperty("z-index", "-100");
			if(mime == null) {
				setAcceptSelection(inputElement, "." + ext);
			}else {
				setAcceptSelection(inputElement, mime);
			}
			setMultipleSelection(inputElement, false);
			inputElement.addEventListener("change", new EventListener<Event>() {
				@Override
				public void handleEvent(Event evt) {
					if(fileChooserElement == inputElement) {
						getFileChooserResult(inputElement, FileChooserCallbackImpl.instance);
						PlatformRuntime.parent.removeChild(inputElement);
						fileChooserElement = null;
					}
				}
			});
			PlatformRuntime.parent.appendChild(inputElement);
			Window.setTimeout(new TimerHandler() {
				@Override
				public void onTimer() {
					inputElement.click();
				}
			}, 50);
		}
	}

	public static boolean fileChooserHasResult() {
		return fileChooserHasResult;
	}

	public static FileChooserResult getFileChooserResult() {
		fileChooserHasResult = false;
		FileChooserResult res = fileChooserResultObject;
		fileChooserResultObject = null;
		return res;
	}

	private static final String faviconURLString = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAIAAAD8GO2jAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAAFiUAABYlAUlSJPAAAAR/SURBVEhLtZXZK3ZRFMYPcqXc+gv413DHxVuGIpIhkciQWaRccCNjSCkligwXSOZ5nmfv9zvn2e8+58V753sudmuvvdZ61l5r7XOc8H+GS/D19aUNkPz5+aktQH5/f//4+LBKZKuRkpUtQjCUYG5gD2T38vLy/PwsDfL9/f3Dw8PT05M0b29vnKLhCKCBT4L4gvBLBIei4//4+Hh1dUVEQutUuLu7E83FxQUGnKLBWKfQaA3S+AREVxaEOD8/Pzk50XpzcyMDcH19zdZG3N3d3dzc3Nvb01aX5pQUpQGGQJxcQpfNysoKhUIdHR1o1tbWbInYAgxIPDMzMy8vLzc3FxqOdMoRqwJK8G8ALUYIhHMiSEhIwI6CyIb0qQzC4eGhsXCc1tZWnZIEKzdQJQSXgKxfX18RCM3Z5eWlcfVAxKOjo+Pj49PTU88lTOk2NjbMsePc3t6SAfcgFdszOyMuAdeBg0CQi2lhYUHOeOLDCisN8FzcPFZXV3t7ezHY3t5GQ+6it+2xMASsKhEEWKsmRLRBBUpPvpJ/TpFKFBwKYAiITmicsbYhdHfJAltqhUCVsCQhwslmeXmZxiBQT9c0Ar9E2O3v72sYSE0N1yQArkKy0kBMXLqlZqIZHR3t6empqqqSDcBdhXEJSJ/bUc3q6uq+vj629GB9fR1WsLW1NTs7u7S0RN2locMjIyOEm5ubQ7+4uJienk4/+vv77Y1hwhLBEKhwWHitdVFfX9/Y2Gg2HuLi4owUAysrK8yCG97rh0+ApP5Q2ZycHFlPTExUVFRIBvn5+WhKSkp2dnaMKhptbW2426GgQ/rwuAQCZ1hwFayLiork9hMFBQV1dXVmE0BLS4vqw3QFB8kn4IAxoGPkYpxi4FeDmpqas7Mz4pClAgqGwD48rjY2NmacYqC0tJQ1KSlJWyE5OZkpUKkBAxZVIntAoZh04+Q48fHxPNGBgYHExMT29naj9cBodnZ2mo3jlJWVMeW2OGQck4B1amqqoaGhqamJjx2lGxwcpL0mUgR8fJhsWqJtSkoKU2SbHHUDpkhPBujd8xuQG6PJRM/Pz09PT7O1NNnZ2Tw3fgZkXVhYKCUlUhBATP+hCVyKZGky17RV0g04laayslJ6hlVeFHB4eFhKaogGd0LxtmTgE+hbhKDnPjMzgw8E3qGL2tpaBWpubjYqj2BoaEj6rq4uNATRZ0ZwCbiL6gXEzINk5vCBQJ9rMD4+rkA8QNK036uDg4Py8vLu7m680KjIBNR3zBDoWQM1g98snyB+VSoRW8C/UwR81/SvhgNj9JOTkwwVERUdRBEI0BAdLRVERkhLS8vIyEDQlrsTPTU1lVFhKxARvZgUlFLbegCf4BvIsbi4mIg4E5EogIHhiKCMtU0WUFiVy06j5fAJIDdSBDQw+PegDfBRcbOPwH4F9LuFWIIQdQNKwWqzIE0aoFUaBsw+SQuFw0uNtC9A+F4i3QNrbg3IDn+SAsHh+wYiEpeyBEMLv/cAO6KzAijxxB+Y4wisBhssJUhjEbPJf4Nw+B+JXqLW3bw+wQAAAABJRU5ErkJggg==";

	public static String faviconURLTeaVM() {
		return faviconURLString.substring(0);
	}

	@JSBody(params = { "doc", "str" }, script = "doc.write(str);doc.close();")
	private static native void documentWrite(HTMLDocument doc, String str);

	public static void openCreditsPopup(String text) {
		Window currentWin = PlatformRuntime.win;
		
		int w = (int)(850 * PlatformInput.getDPI());
		int h = (int)(700 * PlatformInput.getDPI());
		
		int x = (currentWin.getScreen().getWidth() - w) / 2;
		int y = (currentWin.getScreen().getHeight() - h) / 2;
		
		Window newWin = Window.current().open("", "_blank", "top=" + y + ",left=" + x + ",width=" + w + ",height=" + h + ",menubar=0,status=0,titlebar=0,toolbar=0");
		if(newWin == null || TeaVMUtils.isNotTruthy(newWin)) {
			Window.alert("ERROR: Popup blocked!\n\nPlease make sure you have popups enabled for this site!");
			return;
		}

		newWin.focus();
		documentWrite(newWin.getDocument(), "<!DOCTYPE html><html><head><meta charset=\"UTF-8\" />"
				+ "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\" /><title>EaglercraftX 1.8 Credits</title>"
				+ "<link type=\"image/png\" rel=\"shortcut icon\" href=\"" + PlatformApplication.faviconURLTeaVM() + "\" />"
						+ "</head><body><pre style=\"font:15px Consolas,monospace;\">" + text + "</pre></body></html>");
	}

	public static void clearFileChooserResult() {
		fileChooserHasResult = false;
		fileChooserResultObject = null;
		if(fileChooserMobileElement != null) {
			PlatformRuntime.parent.removeChild(fileChooserMobileElement);
			fileChooserMobileElement = null;
			fileChooserElement = null;
		}else if(fileChooserElement != null) {
			PlatformRuntime.parent.removeChild(fileChooserElement);
			fileChooserElement = null;
		}
	}

	@JSFunctor
	static interface DownloadBytesBlobURLRevoke extends JSObject {
		void call();
	}

	@JSBody(params = { "name", "url", "revokeFunc", "parentElement" }, script =
			"var vigg = function(el){" +
			"el.style.position = \"absolute\";" +
			"el.style.left = \"0px\";" +
			"el.style.top = \"0px\";" +
			"el.style.zIndex = \"-100\";" +
			"el.style.color = \"transparent\";" +
			"el.innerText = \"Download File\";" +
			"el.href = url;" +
			"el.target = \"_blank\";" +
			"el.download = name;" +
			"parentElement.appendChild(el);" +
			"setTimeout(function() { el.click();" +
			"setTimeout(function() { parentElement.removeChild(el); }, 50);" +
			"setTimeout(function() { revokeFunc(); }, 60000);" +
			"}, 50);" +
			"}; vigg(document.createElement(\"a\"));")
	private static native void downloadBytesImpl(String str, String url, DownloadBytesBlobURLRevoke revokeFunc, HTMLElement parentElement);

	public static void downloadFileWithName(String str, byte[] dat) {
		TeaVMBlobURLHandle blobHandle = TeaVMBlobURLManager.registerNewURLByte(dat, "application/octet-stream");
		downloadBytesImpl(str, blobHandle.toExternalForm(), blobHandle::release, PlatformRuntime.parent);
	}

	public static void downloadFileWithNameTeaVM(String str, ArrayBuffer dat) {
		TeaVMBlobURLHandle blobHandle = TeaVMBlobURLManager.registerNewURLArrayBuffer(dat, "application/octet-stream");
		downloadBytesImpl(str, blobHandle.toExternalForm(), blobHandle::release, PlatformRuntime.parent);
	}

	static void downloadURLWithNameTeaVM(String str, String url, DownloadBytesBlobURLRevoke revoker) {
		downloadBytesImpl(str, url, revoker, PlatformRuntime.parent);
	}

	public static void showDebugConsole() {
		DebugConsoleWindow.showDebugConsole();
	}

	public static void addLogMessage(String text, boolean err) {
		DebugConsoleWindow.addLogMessage(text, err);
	}

	public static boolean isShowingDebugConsole() {
		return DebugConsoleWindow.isShowingDebugConsole();
	}

	@JSBody(params = { "str" }, script = "window.minecraftServer = str;")
	public static native void setMCServerWindowGlobal(String str);

}