package net.lax1dude.eaglercraft.opengl;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.IProgramGL;
import net.lax1dude.eaglercraft.internal.IShaderGL;
import net.lax1dude.eaglercraft.internal.IUniformGL;
import net.lax1dude.eaglercraft.internal.buffer.FloatBuffer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Aero Client: draws a picture of the world over the screen with a color
 * change (Color Filter) and a see-through amount (Motion Blur), using one
 * small shader on Eaglercraft's standard full-screen quad.
 *
 * The color change is a 3x3 color matrix plus an offset, which covers
 * saturation, brightness, contrast, warm/cool tints and black and white.
 */
public final class AeroPostEffects {

	private static final Logger LOGGER = LogManager.getLogger("AeroPostEffects");

	private static final String FRAGMENT = "EAGLER_IN(vec2, v_position2f)\n" //
			+ "EAGLER_FRAG_OUT()\n" //
			+ "uniform sampler2D u_inputTexture;\n" //
			+ "uniform mat3 u_colorMatrix3f;\n" //
			+ "uniform vec3 u_colorOffset3f;\n" //
			+ "uniform float u_alpha1f;\n" //
			+ "void main() {\n" //
			+ "	vec3 c = EAGLER_TEXTURE_2D(u_inputTexture, v_position2f).rgb;\n" //
			+ "	EAGLER_FRAG_COLOR = vec4(clamp(u_colorMatrix3f * c + u_colorOffset3f, 0.0, 1.0), u_alpha1f);\n" //
			+ "}\n";
	// AeroBlur: one direction of a soft blur (9 pixels wide, using 5 smooth reads)
	private static final String BLUR = "EAGLER_IN(vec2, v_position2f)\n" //
			+ "EAGLER_FRAG_OUT()\n" //
			+ "uniform sampler2D u_inputTexture;\n" //
			+ "uniform vec2 u_step2f;\n" //
			+ "void main() {\n" //
			+ "	vec3 c = EAGLER_TEXTURE_2D(u_inputTexture, v_position2f).rgb * 0.2270270;\n" //
			+ "	c += EAGLER_TEXTURE_2D(u_inputTexture, v_position2f + u_step2f * 1.3846154).rgb * 0.3162162;\n" //
			+ "	c += EAGLER_TEXTURE_2D(u_inputTexture, v_position2f - u_step2f * 1.3846154).rgb * 0.3162162;\n" //
			+ "	c += EAGLER_TEXTURE_2D(u_inputTexture, v_position2f + u_step2f * 3.2307692).rgb * 0.0702703;\n" //
			+ "	c += EAGLER_TEXTURE_2D(u_inputTexture, v_position2f - u_step2f * 3.2307692).rgb * 0.0702703;\n" //
			+ "	EAGLER_FRAG_COLOR = vec4(c, 1.0);\n" //
			+ "}\n";
	private static final String PRECISION = "precision lowp int;\nprecision mediump float;\nprecision mediump sampler2D;\n";

	private static IProgramGL program = null;
	private static IUniformGL uTexture, uMatrix, uOffset, uAlpha;
	private static boolean failed = false;
	private static IProgramGL blurProgram = null;
	private static IUniformGL uBlurTexture, uBlurStep;
	private static boolean blurFailed = false;
	private static FloatBuffer matrixBuffer = null;

	private AeroPostEffects() {
	}

	private static boolean init() {
		if (program != null) {
			return true;
		}
		if (failed) {
			return false;
		}
		try {
			if (DrawUtils.vshLocal == null) {
				DrawUtils.init();
			}
			IProgramGL p = compile(FRAGMENT);
			if (p == null) {
				failed = true;
				return false;
			}
			program = p;
			EaglercraftGPU.bindGLShaderProgram(p);
			uTexture = _wglGetUniformLocation(p, "u_inputTexture");
			uMatrix = _wglGetUniformLocation(p, "u_colorMatrix3f");
			uOffset = _wglGetUniformLocation(p, "u_colorOffset3f");
			uAlpha = _wglGetUniformLocation(p, "u_alpha1f");
			_wglUniform1i(uTexture, 0);
			matrixBuffer = EagRuntime.allocateFloatBuffer(9);
			return true;
		} catch (Throwable t) {
			LOGGER.error("Screen effects aren't available here");
			LOGGER.error(t);
			failed = true;
			return false;
		}
	}

	/** Builds a full-screen shader program, or returns null (and logs why) if it doesn't work here. */
	private static IProgramGL compile(String fragment) {
		if (DrawUtils.vshLocal == null) {
			DrawUtils.init();
		}
		IShaderGL frag = _wglCreateShader(GL_FRAGMENT_SHADER);
		_wglShaderSource(frag, GLSLHeader.getFragmentHeaderCompat(fragment, PRECISION));
		_wglCompileShader(frag);
		if (_wglGetShaderi(frag, GL_COMPILE_STATUS) != GL_TRUE) {
			LOGGER.error("Screen effects shader didn't compile: {}", _wglGetShaderInfoLog(frag));
			_wglDeleteShader(frag);
			return null;
		}
		IProgramGL p = _wglCreateProgram();
		_wglAttachShader(p, DrawUtils.vshLocal);
		_wglAttachShader(p, frag);
		if (EaglercraftGPU.checkOpenGLESVersion() == 200) {
			VSHInputLayoutParser.applyLayout(p, DrawUtils.vshLocalLayout);
		}
		_wglLinkProgram(p);
		_wglDetachShader(p, DrawUtils.vshLocal);
		_wglDetachShader(p, frag);
		_wglDeleteShader(frag);
		if (_wglGetProgrami(p, GL_LINK_STATUS) != GL_TRUE) {
			LOGGER.error("Screen effects shader didn't link: {}", _wglGetProgramInfoLog(p));
			_wglDeleteProgram(p);
			return null;
		}
		return p;
	}

	/** True if the blur shader (AeroBlur) works in this browser. */
	public static boolean blurAvailable() {
		if (blurProgram != null) {
			return true;
		}
		if (blurFailed) {
			return false;
		}
		try {
			IProgramGL p = compile(BLUR);
			if (p == null) {
				blurFailed = true;
				return false;
			}
			blurProgram = p;
			EaglercraftGPU.bindGLShaderProgram(p);
			uBlurTexture = _wglGetUniformLocation(p, "u_inputTexture");
			uBlurStep = _wglGetUniformLocation(p, "u_step2f");
			_wglUniform1i(uBlurTexture, 0);
			return true;
		} catch (Throwable t) {
			LOGGER.error("Menu blur isn't available here");
			LOGGER.error(t);
			blurFailed = true;
			return false;
		}
	}

	/**
	 * Draws the texture over the whole viewport, blurred in one direction.
	 * (stepX, stepY) is one pixel of the texture in that direction, in 0-1 units.
	 */
	public static void drawBlur(int texture, float stepX, float stepY) {
		if (!blurAvailable()) {
			return;
		}
		EaglercraftGPU.bindGLShaderProgram(blurProgram);
		_wglUniform2f(uBlurStep, stepX, stepY);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
		GlStateManager.bindTexture(texture);
		DrawUtils.drawStandardQuad2D();
	}

	/** True if the shader works in this browser. */
	public static boolean available() {
		return init();
	}

	/**
	 * Draws the texture over the whole viewport: color = matrix * color + offset
	 * (the matrix in rows, 9 numbers), with this see-through amount. Blending
	 * must be set up by the caller.
	 */
	public static void draw(int texture, float[] matrix, float offR, float offG, float offB, float alpha) {
		if (!init()) {
			return;
		}
		EaglercraftGPU.bindGLShaderProgram(program);
		matrixBuffer.clear();
		// GLSL wants columns: store the rows transposed
		matrixBuffer.put(matrix[0]).put(matrix[3]).put(matrix[6]);
		matrixBuffer.put(matrix[1]).put(matrix[4]).put(matrix[7]);
		matrixBuffer.put(matrix[2]).put(matrix[5]).put(matrix[8]);
		matrixBuffer.flip();
		_wglUniformMatrix3fv(uMatrix, false, matrixBuffer);
		_wglUniform3f(uOffset, offR, offG, offB);
		_wglUniform1f(uAlpha, alpha);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
		GlStateManager.bindTexture(texture);
		DrawUtils.drawStandardQuad2D();
	}
}
