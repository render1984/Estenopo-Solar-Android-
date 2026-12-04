package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.EGL14
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.HorizonObstructionProfile
import com.example.domain.OpticsMetrics
import com.example.domain.SolarAstronomyEngine
import com.example.domain.SolarDomeArc3D
import com.example.domain.SunRaySample3D
import com.example.i18n.AppStrings
import com.example.i18n.DomainLocalizer
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class Camera3DViewMode {
    ORBIT,
    PINHOLE_PERSPECTIVE,
    ZENITH;

    fun label(strings: AppStrings): String = when (this) {
        ORBIT -> strings.view3dOrbit
        PINHOLE_PERSPECTIVE -> strings.view3dPerspective
        ZENITH -> strings.view3dZenith
    }
}

internal data class Scene3DSnapshot(
    val config: CameraConfig,
    val metrics: OpticsMetrics,
    val domeArcs: List<SolarDomeArc3D>,
    val horizonProfile: HorizonObstructionProfile,
    val sunRaySample: SunRaySample3D?
)

class SolarDome3DCaptureController internal constructor() {
    @Volatile internal var renderer: SolarDome3DRenderer? = null
    @Volatile internal var glView: GLSurfaceView? = null

    fun captureSnapshot(onCaptured: (Bitmap?) -> Unit) {
        val r = renderer
        val v = glView
        if (r == null || v == null) {
            onCaptured(null)
            return
        }
        r.requestNextFrameCapture(onCaptured)
        v.requestRender()
    }
}

@Composable
fun rememberSolarDome3DCaptureController(): SolarDome3DCaptureController =
    remember { SolarDome3DCaptureController() }

@Composable
fun SolarDome3DCanvas(
    config: CameraConfig,
    metrics: OpticsMetrics,
    domeArcs: List<SolarDomeArc3D>,
    horizonProfile: HorizonObstructionProfile,
    sunRayEnabled: Boolean,
    sunRayDayOfYear: Int,
    sunRayHour: Double,
    sunRaySample: SunRaySample3D?,
    onSunRayChange: (enabled: Boolean, dayOfYear: Int, solarHour: Double) -> Unit,
    viewMode: Camera3DViewMode,
    autoRotate: Boolean,
    onToggleAutoRotate: () -> Unit,
    onSelectViewMode: (Camera3DViewMode) -> Unit,
    modifier: Modifier = Modifier,
    overlayTopPadding: Dp = 0.dp,
    overlayBottomPadding: Dp = 0.dp,
    captureController: SolarDome3DCaptureController? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val renderer = remember { SolarDome3DRenderer() }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(captureController, renderer, glViewRef) {
        captureController?.renderer = renderer
        captureController?.glView = glViewRef
        onDispose {
            if (captureController?.renderer === renderer) {
                captureController.renderer = null
                captureController.glView = null
            }
        }
    }

    var yawOffsetDeg by remember { mutableFloatStateOf(28f) }
    var pitchDeg by remember { mutableFloatStateOf(26f) }
    var distance by remember { mutableFloatStateOf(19.5f) }
    var isPlayingSunRay by remember { mutableStateOf(false) }

    LaunchedEffect(strings.compassDirections) {
        renderer.setCompassDirections(strings.compassDirections)
        glViewRef?.requestRender()
    }

    // Playback loop for animated 3D sun ray along the day
    LaunchedEffect(sunRayEnabled, isPlayingSunRay, sunRayDayOfYear) {
        if (!sunRayEnabled || !isPlayingSunRay) return@LaunchedEffect
        var currentH = sunRayHour
        while (sunRayEnabled && isPlayingSunRay) {
            delay(50L)
            currentH += 0.14
            if (currentH > 20.5) currentH = 5.5
            onSunRayChange(true, sunRayDayOfYear, currentH)
        }
    }

    LaunchedEffect(viewMode) {
        when (viewMode) {
            Camera3DViewMode.ORBIT -> {
                yawOffsetDeg = 28f
                pitchDeg = 26f
                distance = 19.5f
            }
            Camera3DViewMode.PINHOLE_PERSPECTIVE -> {
                yawOffsetDeg = 0f
                pitchDeg = 0f
                distance = 0.2f
            }
            Camera3DViewMode.ZENITH -> {
                yawOffsetDeg = 0f
                pitchDeg = 86f
                distance = 22.0f
            }
        }
        renderer.setCameraState(viewMode, yawOffsetDeg, pitchDeg, distance)
        glViewRef?.requestRender()
    }

    LaunchedEffect(config, metrics, domeArcs, horizonProfile, sunRaySample) {
        renderer.updateScene(
            Scene3DSnapshot(
                config = config,
                metrics = metrics,
                domeArcs = domeArcs,
                horizonProfile = horizonProfile,
                sunRaySample = sunRaySample
            )
        )
        glViewRef?.requestRender()
    }

    LaunchedEffect(autoRotate, viewMode) {
        val view = glViewRef ?: return@LaunchedEffect
        val shouldAnimate = autoRotate && viewMode == Camera3DViewMode.ORBIT
        renderer.setAutoRotate(shouldAnimate)
        view.renderMode = if (shouldAnimate) {
            GLSurfaceView.RENDERMODE_CONTINUOUSLY
        } else {
            GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        view.requestRender()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { glViewRef?.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { glViewRef?.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { glViewRef?.onPause() }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                InteractiveDomeGLSurfaceView(
                    context = ctx,
                    renderer = renderer,
                    onGestureDelta = { dYaw, dPitch, scaleFactor ->
                        if (viewMode == Camera3DViewMode.PINHOLE_PERSPECTIVE) {
                            yawOffsetDeg = (yawOffsetDeg + dYaw * 0.45f).coerceIn(-65f, 65f)
                            pitchDeg = (pitchDeg + dPitch * 0.45f).coerceIn(-45f, 45f)
                        } else {
                            yawOffsetDeg = (yawOffsetDeg + dYaw) % 360f
                            pitchDeg = (pitchDeg + dPitch).coerceIn(-8f, 88f)
                            if (scaleFactor != 1f) {
                                distance = (distance / scaleFactor).coerceIn(3.5f, 29f)
                            }
                        }
                        renderer.setCameraState(viewMode, yawOffsetDeg, pitchDeg, distance)
                    }
                ).also { view ->
                    glViewRef = view
                    captureController?.renderer = renderer
                    captureController?.glView = view
                    renderer.updateScene(
                        Scene3DSnapshot(
                            config = config,
                            metrics = metrics,
                            domeArcs = domeArcs,
                            horizonProfile = horizonProfile,
                            sunRaySample = sunRaySample
                        )
                    )
                    renderer.setCameraState(viewMode, yawOffsetDeg, pitchDeg, distance)
                    view.requestRender()
                }
            },
            update = { view ->
                glViewRef = view
                captureController?.renderer = renderer
                captureController?.glView = view
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("gl_3d_surface")
        )

        // Top-left 3D view mode selector chips
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, end = 8.dp, top = 8.dp + overlayTopPadding, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Camera3DViewMode.entries.forEach { m ->
                val active = viewMode == m
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) Color(0xDD3A280A) else Color(0xBB0D1320),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (active) SolarAmber else Color(0xFF2D3B55),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectViewMode(m) }
                        .testTag("cam3d_mode_${m.name}")
                ) {
                    Text(
                        text = m.label(strings),
                        style = MonoMetricSmall,
                        color = if (active) SolarAmber else Color(0xFFD0D9E8),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Bottom-left animated Sun Ray toggle + Bottom-right Auto-orbit pill
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = 8.dp,
                    end = 8.dp,
                    bottom = (if (sunRayEnabled) 96.dp else 32.dp) + overlayBottomPadding
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (sunRayEnabled) Color(0xDD3A280A) else Color(0xBB0D1320),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        1.dp,
                        if (sunRayEnabled) SolarAmber else Color(0xFF2D3B55),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        val nextEnabled = !sunRayEnabled
                        if (!nextEnabled) isPlayingSunRay = false
                        onSunRayChange(nextEnabled, sunRayDayOfYear, sunRayHour)
                    }
                    .testTag("cam3d_toggle_sunray")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = strings.cdSimSunRay,
                        tint = if (sunRayEnabled) SolarAmber else Color(0xFFB4C0D4),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (sunRayEnabled) strings.sunRayOn else strings.sunRay3d,
                        style = MonoMetricSmall,
                        color = if (sunRayEnabled) SolarAmber else Color(0xFFD0D9E8)
                    )
                }
            }

            if (viewMode == Camera3DViewMode.ORBIT) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (autoRotate) Color(0xDD0C2D42) else Color(0xBB0D1320),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (autoRotate) CelestialCyan else Color(0xFF2D3B55),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(onClick = onToggleAutoRotate)
                        .testTag("cam3d_auto_rotate")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = strings.cdAutoRotate3d,
                            tint = if (autoRotate) CelestialCyan else Color(0xFFB4C0D4),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (autoRotate) strings.rotatingLabel else strings.rotateLabel,
                            style = MonoMetricSmall,
                            color = if (autoRotate) CelestialCyan else Color(0xFFB4C0D4)
                        )
                    }
                }
            }
        }

        // Animated Sun-Ray temporal scrubber bar (when toggled ON)
        if (sunRayEnabled) {
            val wholeH = sunRayHour.toInt()
            val mins = (((sunRayHour - wholeH) * 60.0).roundToInt()).coerceIn(0, 59)
            val timeStr = "%02d:%02d".format(wholeH, mins)
            val dateStr = DomainLocalizer.formatDayOfYear(sunRayDayOfYear, activeLang)
            val statusStr = when {
                sunRaySample == null || !sunRaySample.isAboveHorizon -> strings.sunBelowHorizon
                sunRaySample.isInsidePaper -> strings.sunHitOk
                else -> strings.sunOutsidePaper
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xE00A101D),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, bottom = 30.dp + overlayBottomPadding)
                    .border(1.dp, Color(0xFF33415C), RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$dateStr · $timeStr · $statusStr",
                            style = MonoMetricSmall,
                            color = if (sunRaySample?.isInsidePaper == true) SolarAmber else Color(0xFF94A3B8)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                SolarAstronomyEngine.DAY_JUNE_SOLSTICE to strings.shortSummer,
                                SolarAstronomyEngine.DAY_MARCH_EQUINOX to strings.shortEquinox,
                                SolarAstronomyEngine.DAY_DEC_SOLSTICE to strings.shortWinter
                            ).forEach { (d, lbl) ->
                                val sel = kotlin.math.abs(sunRayDayOfYear - d) <= 2
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (sel) Color(0xFF3A280A) else Color(0xFF162033),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onSunRayChange(true, d, sunRayHour) }
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MonoMetricSmall,
                                        color = if (sel) SolarAmber else Color(0xFFB4C0D4),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1C273D),
                            modifier = Modifier.size(30.dp)
                        ) {
                            IconButton(
                                onClick = { isPlayingSunRay = !isPlayingSunRay },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("cam3d_play_sunray")
                            ) {
                                Icon(
                                    imageVector = if (isPlayingSunRay) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = strings.cdPlaySunRay,
                                    tint = SolarAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Slider(
                            value = sunRayHour.toFloat(),
                            onValueChange = { h ->
                                isPlayingSunRay = false
                                onSunRayChange(true, sunRayDayOfYear, h.toDouble())
                            },
                            valueRange = 5.0f..20.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = SolarAmber,
                                activeTrackColor = SolarAmber
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .testTag("cam3d_sunray_hour_slider")
                        )
                    }
                }
            }
        }
    }
}

private class InteractiveDomeGLSurfaceView(
    context: Context,
    renderer: SolarDome3DRenderer,
    private val onGestureDelta: (dYaw: Float, dPitch: Float, scaleFactor: Float) -> Unit
) : GLSurfaceView(context) {

    private var lastX = 0f
    private var lastY = 0f
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private val scaleDetector: ScaleGestureDetector

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(ResilientEglConfigChooser())
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY

        scaleDetector = ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    onGestureDelta(0f, 0f, detector.scaleFactor)
                    requestRender()
                    return true
                }
            }
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                activePointerId = event.getPointerId(0)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        val x = event.getX(idx)
                        val y = event.getY(idx)
                        val dx = x - lastX
                        val dy = y - lastY
                        lastX = x
                        lastY = y
                        onGestureDelta(-dx * 0.35f, dy * 0.30f, 1f)
                        requestRender()
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val pointerIdx = event.actionIndex
                if (event.getPointerId(pointerIdx) == activePointerId) {
                    val newIdx = if (pointerIdx == 0) 1 else 0
                    if (newIdx < event.pointerCount) {
                        lastX = event.getX(newIdx)
                        lastY = event.getY(newIdx)
                        activePointerId = event.getPointerId(newIdx)
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                activePointerId = MotionEvent.INVALID_POINTER_ID
            }
        }
        return true
    }
}

private class ResilientEglConfigChooser : GLSurfaceView.EGLConfigChooser {

    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val es2Spec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
            EGL10.EGL_NONE
        )
        val countArr = IntArray(1)
        var configs: Array<EGLConfig?> = emptyArray()

        if (egl.eglChooseConfig(display, es2Spec, null, 0, countArr) && countArr[0] > 0) {
            val matched = arrayOfNulls<EGLConfig>(countArr[0])
            if (egl.eglChooseConfig(display, es2Spec, matched, matched.size, countArr) && countArr[0] > 0) {
                configs = matched.copyOf(countArr[0])
            }
        }

        if (configs.isEmpty()) {
            countArr[0] = 0
            if (egl.eglGetConfigs(display, null, 0, countArr) && countArr[0] > 0) {
                val all = arrayOfNulls<EGLConfig>(countArr[0])
                if (egl.eglGetConfigs(display, all, all.size, countArr) && countArr[0] > 0) {
                    configs = all.copyOf(countArr[0])
                }
            }
        }

        var bestConfig: EGLConfig? = null
        var bestScore = Int.MIN_VALUE

        for (cfg in configs) {
            if (cfg == null) continue
            val r = findAttrib(egl, display, cfg, EGL10.EGL_RED_SIZE)
            val g = findAttrib(egl, display, cfg, EGL10.EGL_GREEN_SIZE)
            val b = findAttrib(egl, display, cfg, EGL10.EGL_BLUE_SIZE)
            val a = findAttrib(egl, display, cfg, EGL10.EGL_ALPHA_SIZE)
            val depth = findAttrib(egl, display, cfg, EGL10.EGL_DEPTH_SIZE)
            val stencil = findAttrib(egl, display, cfg, EGL10.EGL_STENCIL_SIZE)
            val renderable = findAttrib(egl, display, cfg, EGL10.EGL_RENDERABLE_TYPE)
            val surface = findAttrib(egl, display, cfg, EGL10.EGL_SURFACE_TYPE)
            val caveat = findAttrib(egl, display, cfg, EGL10.EGL_CONFIG_CAVEAT)

            var score = 0
            if ((renderable and EGL14.EGL_OPENGL_ES2_BIT) != 0) score += 100_000
            if ((surface and EGL10.EGL_WINDOW_BIT) != 0) score += 50_000
            if (caveat != EGL10.EGL_SLOW_CONFIG) score += 10_000
            if (depth >= 16) score += 5_000 else if (depth >= 8) score += 1_000
            if (r >= 8 && g >= 8 && b >= 8) score += 2_000 else if (r >= 5 && g >= 6 && b >= 5) score += 800
            if (a >= 8) score += 500
            if (stencil == 0) score += 100
            if (depth == 16) score += 50
            if (r == 8 && g == 8 && b == 8) score += 50

            if (score > bestScore) {
                bestScore = score
                bestConfig = cfg
            }
        }

        return bestConfig ?: throw IllegalArgumentException("No EGLConfig available for GLSurfaceView")
    }

    private fun findAttrib(egl: EGL10, display: EGLDisplay, config: EGLConfig, attribute: Int): Int {
        val value = IntArray(1)
        return if (egl.eglGetConfigAttrib(display, config, attribute, value)) value[0] else 0
    }
}

/**
 * Primitive float array builder avoiding List<Float> boxing overhead for OpenGL vertex buffers.
 */
private class FloatArrayBuilder(initialCapacity: Int = 1024) {
    private var data = FloatArray(initialCapacity)
    var size: Int = 0
        private set

    private fun ensureCapacity(extra: Int) {
        val needed = size + extra
        if (needed > data.size) {
            val nextCap = maxOf(data.size * 2, needed)
            data = data.copyOf(nextCap)
        }
    }

    fun add(v: Float) {
        ensureCapacity(1)
        data[size++] = v
    }

    fun add3(a: Float, b: Float, c: Float) {
        ensureCapacity(3)
        data[size++] = a
        data[size++] = b
        data[size++] = c
    }

    fun add7(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        ensureCapacity(7)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = r
        data[size++] = g
        data[size++] = b
        data[size++] = a
    }

    fun toDirectFloatBuffer(): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(size * 4)
        bb.order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, size)
        fb.position(0)
        return fb
    }
}

private class GpuVboHandle {
    var vboId: Int = 0
    var vertexCount: Int = 0

    fun upload(builder: FloatArrayBuilder, floatsPerVertex: Int) {
        if (vboId == 0) {
            val arr = IntArray(1)
            GLES20.glGenBuffers(1, arr, 0)
            vboId = arr[0]
        }
        vertexCount = builder.size / floatsPerVertex
        if (vertexCount == 0) return
        val fb = builder.toDirectFloatBuffer()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, builder.size * 4, fb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun clear() {
        vertexCount = 0
    }
}

internal class SolarDome3DRenderer : GLSurfaceView.Renderer {

    private companion object {
        const val DOME_RADIUS = 10.0f
        const val PROJECTION_RADIUS = 9.84f
        const val TRAIL_RADIUS = 9.91f
        const val WALL_RADIUS = 9.88f
        const val COMPASS_RADIUS = 11.15f
        const val FLOATS_PER_COLOR_VERTEX = 7 // x, y, z, r, g, b, a
        const val BYTES_PER_FLOAT = 4
    }

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private var viewportAspect = 1.5f
    @Volatile private var viewportWidth = 0
    @Volatile private var viewportHeight = 0

    private val mainHandler = Handler(Looper.getMainLooper())
    private val captureLock = Any()
    private val pendingCaptureCallbacks = mutableListOf<(Bitmap?) -> Unit>()

    @Volatile private var cameraMode = Camera3DViewMode.ORBIT
    @Volatile private var yawOffsetDeg = 28f
    @Volatile private var pitchDeg = 26f
    @Volatile private var distance = 19.5f
    @Volatile private var autoRotate = false
    private var autoSpinAngle = 0f
    private var lastFrameNanos = 0L

    @Volatile private var pendingSnapshot: Scene3DSnapshot? = null
    private var activeSnapshot: Scene3DSnapshot? = null

    // Last uploaded state references to avoid redundant VBO rebuilds
    private var lastArcsRef: List<SolarDomeArc3D>? = null
    private var lastHorizonProfile: HorizonObstructionProfile? = null
    private var lastConfig: CameraConfig? = null
    private var lastMetrics: OpticsMetrics? = null
    private var lastSunRaySample: SunRaySample3D? = null

    private var skyProgram = 0
    private var skyPosHandle = 0
    private var skyMvpHandle = 0

    private var colorProgram = 0
    private var colorPosHandle = 0
    private var colorValHandle = 0
    private var colorMvpHandle = 0

    private var texProgram = 0
    private var texPosHandle = 0
    private var texUvHandle = 0
    private var texMvpHandle = 0
    private var texSamplerHandle = 0
    private var glReady = false

    // Independent GPU VBOs
    private val skyDomeVbo = GpuVboHandle()
    private val staticGridVbo = GpuVboHandle()
    private val arcsLineVbo = GpuVboHandle()
    private val arcsPointVbo = GpuVboHandle()
    private val horizonWallTriVbo = GpuVboHandle()
    private val horizonWallLineVbo = GpuVboHandle()
    private val cameraTriVbo = GpuVboHandle()
    private val cameraLineVbo = GpuVboHandle()
    private val cameraPointVbo = GpuVboHandle()
    private val sunAnimTriVbo = GpuVboHandle()
    private val sunAnimLineVbo = GpuVboHandle()
    private val sunAnimPointVbo = GpuVboHandle()

    private val compassTexIds = IntArray(4)
    private var compassQuadVboId = 0
    @Volatile private var pendingCompassDirs: List<String>? = null
    private var activeCompassDirs: List<String> = listOf("N", "E", "S", "O")

    fun updateScene(snapshot: Scene3DSnapshot) {
        pendingSnapshot = snapshot
    }

    fun setCompassDirections(dirs: List<String>) {
        if (dirs.size == 4) {
            pendingCompassDirs = dirs
        }
    }

    fun setCameraState(mode: Camera3DViewMode, yawOffset: Float, pitch: Float, dist: Float) {
        cameraMode = mode
        yawOffsetDeg = yawOffset
        pitchDeg = pitch
        distance = dist
    }

    fun setAutoRotate(enabled: Boolean) {
        autoRotate = enabled
        lastFrameNanos = System.nanoTime()
    }

    fun requestNextFrameCapture(callback: (Bitmap?) -> Unit) {
        synchronized(captureLock) {
            pendingCaptureCallbacks.add(callback)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        glReady = false
        runCatching {
            GLES20.glClearColor(0.025f, 0.036f, 0.068f, 1.0f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

            // Reset ALL VBO and texture IDs cleanly on EGL context recreation
            skyDomeVbo.vboId = 0
            staticGridVbo.vboId = 0
            arcsLineVbo.vboId = 0
            arcsPointVbo.vboId = 0
            horizonWallTriVbo.vboId = 0
            horizonWallLineVbo.vboId = 0
            cameraTriVbo.vboId = 0
            cameraLineVbo.vboId = 0
            cameraPointVbo.vboId = 0
            sunAnimTriVbo.vboId = 0
            sunAnimLineVbo.vboId = 0
            sunAnimPointVbo.vboId = 0

            lastArcsRef = null
            lastHorizonProfile = null
            lastConfig = null
            lastMetrics = null
            lastSunRaySample = null
            compassTexIds.fill(0)
            compassQuadVboId = 0

            initShaders()
            glReady = skyProgram != 0 && colorProgram != 0 && texProgram != 0
            if (!glReady) return

            buildStaticSkyAndGrid()
            val dirs = pendingCompassDirs ?: activeCompassDirs
            activeCompassDirs = dirs
            pendingCompassDirs = null
            initCompassTextures(dirs)
            lastFrameNanos = System.nanoTime()

            val snapToUpload = pendingSnapshot ?: activeSnapshot
            if (snapToUpload != null) {
                activeSnapshot = snapToUpload
                syncDirtyGpuBuffers(snapToUpload)
                pendingSnapshot = null
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        runCatching {
            val safeW = width.coerceAtLeast(1)
            val safeH = height.coerceAtLeast(1)
            viewportWidth = safeW
            viewportHeight = safeH
            GLES20.glViewport(0, 0, safeW, safeH)
            viewportAspect = (safeW.toFloat() / safeH.toFloat()).coerceIn(0.1f, 10f)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        runCatching {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (!glReady) {
                drainCaptureCallbacksWith(null)
                return
            }

            val snap = pendingSnapshot
            if (snap != null) {
                activeSnapshot = snap
                syncDirtyGpuBuffers(snap)
                pendingSnapshot = null
            }

            val newDirs = pendingCompassDirs
            if (newDirs != null && newDirs != activeCompassDirs) {
                activeCompassDirs = newDirs
                pendingCompassDirs = null
                initCompassTextures(newDirs)
            } else {
                pendingCompassDirs = null
            }

            if (autoRotate && cameraMode == Camera3DViewMode.ORBIT) {
                val now = System.nanoTime()
                val dt = ((now - lastFrameNanos) / 1_000_000_000.0f).coerceIn(0f, 0.05f)
                lastFrameNanos = now
                autoSpinAngle = (autoSpinAngle + dt * 16f) % 360f
            } else {
                lastFrameNanos = System.nanoTime()
            }

            updateMatrices()

            // 1. Sky dome atmospheric shell
            GLES20.glDepthMask(false)
            drawSkyDomeVbo()
            GLES20.glDepthMask(true)

            // 2. Celestial wireframe grid
            drawColorLinesVbo(staticGridVbo, 1.4f)

            // 3. Translucent meshes: ground, horizon wall, 3D container, FOV cone, projected paper, animated sun disc
            drawColorTrianglesVbo(cameraTriVbo)
            drawColorTrianglesVbo(horizonWallTriVbo)
            drawColorTrianglesVbo(sunAnimTriVbo)

            // 4. Crisp 3D lines: solar trails, horizon wall ridge, paper grid & FOV rays, animated ray
            drawColorLinesVbo(arcsLineVbo, 2.4f)
            drawColorLinesVbo(horizonWallLineVbo, 2.0f)
            drawColorLinesVbo(cameraLineVbo, 2.4f)
            drawColorLinesVbo(sunAnimLineVbo, 3.0f)

            // 5. Points: noon milestones, optical target, pinhole beacon, sun impact on paper
            drawColorPointsVbo(arcsPointVbo)
            drawColorPointsVbo(cameraPointVbo)
            drawColorPointsVbo(sunAnimPointVbo)

            // 6. Cardinal N/E/S/O compass badges
            drawCompassLabels()

            if (hasPendingCaptures()) {
                val captured = captureFramebufferBitmap()
                drainCaptureCallbacksWith(captured)
            }
        }.onFailure {
            drainCaptureCallbacksWith(null)
        }
    }

    private fun hasPendingCaptures(): Boolean = synchronized(captureLock) {
        pendingCaptureCallbacks.isNotEmpty()
    }

    private fun drainCaptureCallbacksWith(bitmap: Bitmap?) {
        val callbacks = synchronized(captureLock) {
            if (pendingCaptureCallbacks.isEmpty()) emptyList()
            else pendingCaptureCallbacks.toList().also { pendingCaptureCallbacks.clear() }
        }
        if (callbacks.isNotEmpty()) {
            mainHandler.post {
                callbacks.forEach { it(bitmap) }
            }
        }
    }

    private fun captureFramebufferBitmap(): Bitmap? {
        val w = viewportWidth
        val h = viewportHeight
        if (w <= 0 || h <= 0) return null
        return try {
            GLES20.glFinish()
            val rawBytes = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            rawBytes.position(0)
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, rawBytes)
            val rgba = ByteArray(w * h * 4)
            rawBytes.position(0)
            rawBytes.get(rgba)
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                val srcRowOffset = y * w * 4
                val dstRowOffset = (h - 1 - y) * w
                for (x in 0 until w) {
                    val i = srcRowOffset + x * 4
                    val r = rgba[i].toInt() and 0xFF
                    val g = rgba[i + 1].toInt() and 0xFF
                    val b = rgba[i + 2].toInt() and 0xFF
                    val a = rgba[i + 3].toInt() and 0xFF
                    pixels[dstRowOffset + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) {
            null
        }
    }

    private fun syncDirtyGpuBuffers(snapshot: Scene3DSnapshot) {
        if (snapshot.domeArcs !== lastArcsRef) {
            rebuildArcsVbo(snapshot.domeArcs)
            lastArcsRef = snapshot.domeArcs
        }
        if (snapshot.horizonProfile != lastHorizonProfile) {
            rebuildHorizonWallVbo(snapshot.horizonProfile)
            lastHorizonProfile = snapshot.horizonProfile
        }
        if (snapshot.config != lastConfig || snapshot.metrics != lastMetrics) {
            rebuildCameraAndPaperVbo(snapshot.config, snapshot.metrics)
            lastConfig = snapshot.config
            lastMetrics = snapshot.metrics
        }
        if (snapshot.sunRaySample != lastSunRaySample || snapshot.config != lastConfig) {
            rebuildSunRayVbo(snapshot.config, snapshot.sunRaySample)
            lastSunRaySample = snapshot.sunRaySample
        }
    }

    private fun updateMatrices() {
        val currentSnap = activeSnapshot
        val camAzDeg = currentSnap?.config?.azimuthDeg?.toFloat() ?: 180f
        val camTiltDeg = currentSnap?.config?.tiltDeg?.toFloat() ?: 15f
        val camVertFov = currentSnap?.metrics?.verticalFovDeg?.toFloat() ?: 65f

        when (cameraMode) {
            Camera3DViewMode.PINHOLE_PERSPECTIVE -> {
                val perspectiveFov = (camVertFov * 1.18f).coerceIn(48f, 108f)
                Matrix.perspectiveM(projMatrix, 0, perspectiveFov, viewportAspect, 0.1f, 60f)

                val totalAzRad = Math.toRadians((camAzDeg + yawOffsetDeg).toDouble())
                val totalTiltRad = Math.toRadians((camTiltDeg + pitchDeg).coerceIn(-35f, 80f).toDouble())
                val lookX = (cos(totalTiltRad) * sin(totalAzRad)).toFloat()
                val lookY = sin(totalTiltRad).toFloat()
                val lookZ = (-cos(totalTiltRad) * cos(totalAzRad)).toFloat()

                val eyeBack = -0.35f
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    lookX * eyeBack, lookY * eyeBack + 0.08f, lookZ * eyeBack,
                    lookX * 10f, lookY * 10f, lookZ * 10f,
                    0f, 1f, 0f
                )
            }
            Camera3DViewMode.ZENITH -> {
                val safeDist = distance.coerceAtLeast(1.0f)
                Matrix.perspectiveM(projMatrix, 0, 48f, viewportAspect, 0.2f, 80f)
                val azRad = Math.toRadians((camAzDeg + yawOffsetDeg).toDouble())
                val pRad = Math.toRadians(pitchDeg.toDouble())
                val eyeX = (safeDist * cos(pRad) * sin(azRad)).toFloat()
                val eyeY = (safeDist * sin(pRad)).toFloat()
                val eyeZ = (-safeDist * cos(pRad) * cos(azRad)).toFloat()
                Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, 0f, 0f, 0f, 0f, -1f)
            }
            Camera3DViewMode.ORBIT -> {
                val safeDist = distance.coerceAtLeast(1.0f)
                Matrix.perspectiveM(projMatrix, 0, 46f, viewportAspect, 0.2f, 80f)
                val orbitAz = camAzDeg + 180f + yawOffsetDeg + if (autoRotate) autoSpinAngle else 0f
                val azRad = Math.toRadians(orbitAz.toDouble())
                val pRad = Math.toRadians(pitchDeg.toDouble())
                val targetY = 1.6f
                val eyeX = (safeDist * cos(pRad) * sin(azRad)).toFloat()
                val eyeY = (safeDist * sin(pRad)).toFloat() + targetY
                val eyeZ = (-safeDist * cos(pRad) * cos(azRad)).toFloat()
                Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, targetY, 0f, 0f, 1f, 0f)
            }
        }

        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    private fun initShaders() {
        val skyVs = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            varying vec3 vWorldPos;
            void main() {
                vWorldPos = aPosition;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val skyFs = """
            precision mediump float;
            varying vec3 vWorldPos;
            float hash(vec3 p) {
                p = fract(p * 0.3183099 + 0.1);
                p *= 17.0;
                return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
            }
            void main() {
                vec3 dir = normalize(vWorldPos);
                float h = clamp(dir.y, 0.0, 1.0);
                vec3 zenith = vec3(0.024, 0.036, 0.078);
                vec3 midSky = vec3(0.055, 0.098, 0.195);
                vec3 horizon = vec3(0.135, 0.185, 0.285);
                vec3 col = mix(horizon, midSky, smoothstep(0.0, 0.38, h));
                col = mix(col, zenith, smoothstep(0.30, 0.95, h));
                float starVal = hash(floor(dir * 170.0));
                if (starVal > 0.994 && h > 0.12) {
                    float twinkle = (starVal - 0.994) / 0.006;
                    col += vec3(0.75, 0.85, 1.0) * twinkle * 0.45 * smoothstep(0.12, 0.45, h);
                }
                gl_FragColor = vec4(col, 0.96);
            }
        """.trimIndent()

        skyProgram = buildProgram(skyVs, skyFs)
        skyPosHandle = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        skyMvpHandle = GLES20.glGetUniformLocation(skyProgram, "uMvpMatrix")

        val colorVs = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute vec4 aColor;
            varying vec4 vColor;
            void main() {
                vColor = aColor;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
                gl_PointSize = 11.0;
            }
        """.trimIndent()

        val colorFs = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vColor;
            }
        """.trimIndent()

        colorProgram = buildProgram(colorVs, colorFs)
        colorPosHandle = GLES20.glGetAttribLocation(colorProgram, "aPosition")
        colorValHandle = GLES20.glGetAttribLocation(colorProgram, "aColor")
        colorMvpHandle = GLES20.glGetUniformLocation(colorProgram, "uMvpMatrix")

        val texVs = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val texFs = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vTexCoord;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """.trimIndent()

        texProgram = buildProgram(texVs, texFs)
        texPosHandle = GLES20.glGetAttribLocation(texProgram, "aPosition")
        texUvHandle = GLES20.glGetAttribLocation(texProgram, "aTexCoord")
        texMvpHandle = GLES20.glGetUniformLocation(texProgram, "uMvpMatrix")
        texSamplerHandle = GLES20.glGetUniformLocation(texProgram, "uTexture")
    }

    private fun buildProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES20.glDeleteShader(vs)
            if (fs != 0) GLES20.glDeleteShader(fs)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        if (prog == 0) {
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            return 0
        }
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) return 0
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun buildStaticSkyAndGrid() {
        val skyVerts = FloatArrayBuilder(18 * 40 * 18)
        val latSteps = 18
        val lonSteps = 40
        for (i in 0 until latSteps) {
            val phi0 = (i.toDouble() / latSteps) * (PI / 2.0)
            val phi1 = ((i + 1).toDouble() / latSteps) * (PI / 2.0)
            for (j in 0 until lonSteps) {
                val th0 = (j.toDouble() / lonSteps) * 2.0 * PI
                val th1 = ((j + 1).toDouble() / lonSteps) * 2.0 * PI

                val p00 = domePos(DOME_RADIUS, phi0, th0)
                val p10 = domePos(DOME_RADIUS, phi1, th0)
                val p01 = domePos(DOME_RADIUS, phi0, th1)
                val p11 = domePos(DOME_RADIUS, phi1, th1)

                skyVerts.add3(p00[0], p00[1], p00[2])
                skyVerts.add3(p10[0], p10[1], p10[2])
                skyVerts.add3(p11[0], p11[1], p11[2])

                skyVerts.add3(p00[0], p00[1], p00[2])
                skyVerts.add3(p11[0], p11[1], p11[2])
                skyVerts.add3(p01[0], p01[1], p01[2])
            }
        }
        skyDomeVbo.vboId = 0
        skyDomeVbo.upload(skyVerts, 3)

        val gridVerts = FloatArrayBuilder(16000)
        val gridR = 9.96f
        val altRings = listOf(0, 15, 30, 45, 60, 75)
        for (altDeg in altRings) {
            val altRad = Math.toRadians(altDeg.toDouble())
            val y = (gridR * sin(altRad)).toFloat()
            val ringR = (gridR * cos(altRad)).toFloat()
            val isHorizon = altDeg == 0
            val r = if (isHorizon) 0.56f else 0.35f
            val g = if (isHorizon) 0.65f else 0.45f
            val b = if (isHorizon) 0.78f else 0.64f
            val a = if (isHorizon) 0.65f else 0.20f

            val segs = 72
            for (s in 0 until segs) {
                val a0 = (s.toDouble() / segs) * 2.0 * PI
                val a1 = ((s + 1).toDouble() / segs) * 2.0 * PI
                addColorLine(
                    gridVerts,
                    (ringR * sin(a0)).toFloat(), y, (-ringR * cos(a0)).toFloat(),
                    (ringR * sin(a1)).toFloat(), y, (-ringR * cos(a1)).toFloat(),
                    r, g, b, a
                )
            }
        }

        for (k in 0 until 8) {
            val azDeg = k * 45.0
            val azRad = Math.toRadians(azDeg)
            val isNorth = k == 0
            val isSouth = k == 4
            val r = if (isSouth) 0.96f else if (isNorth) 0.22f else 0.35f
            val g = if (isSouth) 0.65f else if (isNorth) 0.74f else 0.45f
            val b = if (isSouth) 0.14f else if (isNorth) 0.97f else 0.64f
            val a = if (isNorth || isSouth) 0.36f else 0.16f

            addColorLine(
                gridVerts,
                0f, 0.01f, 0f,
                (gridR * sin(azRad)).toFloat(), 0.01f, (-gridR * cos(azRad)).toFloat(),
                r, g, b, a * 1.15f
            )

            val arcSegs = 24
            for (s in 0 until arcSegs) {
                val e0 = (s.toDouble() / arcSegs) * (PI / 2.0)
                val e1 = ((s + 1).toDouble() / arcSegs) * (PI / 2.0)
                addColorLine(
                    gridVerts,
                    (gridR * cos(e0) * sin(azRad)).toFloat(), (gridR * sin(e0)).toFloat(), (-gridR * cos(e0) * cos(azRad)).toFloat(),
                    (gridR * cos(e1) * sin(azRad)).toFloat(), (gridR * sin(e1)).toFloat(), (-gridR * cos(e1) * cos(azRad)).toFloat(),
                    r, g, b, a
                )
            }
        }

        for (gr in listOf(2.2f, 5.0f, 7.6f)) {
            val segs = 48
            for (s in 0 until segs) {
                val a0 = (s.toDouble() / segs) * 2.0 * PI
                val a1 = ((s + 1).toDouble() / segs) * 2.0 * PI
                addColorLine(
                    gridVerts,
                    (gr * sin(a0)).toFloat(), 0.01f, (-gr * cos(a0)).toFloat(),
                    (gr * sin(a1)).toFloat(), 0.01f, (-gr * cos(a1)).toFloat(),
                    0.28f, 0.36f, 0.50f, 0.25f
                )
            }
        }

        staticGridVbo.vboId = 0
        staticGridVbo.upload(gridVerts, FLOATS_PER_COLOR_VERTEX)
    }

    private fun rebuildArcsVbo(domeArcs: List<SolarDomeArc3D>) {
        val lineVerts = FloatArrayBuilder(12000)
        val pointVerts = FloatArrayBuilder(512)

        for (arc in domeArcs) {
            val p = arc.seasonProgress
            val r = 0.22f + (1.0f - 0.22f) * p
            val g = 0.74f + (0.76f - 0.74f) * p
            val b = 0.97f + (0.27f - 0.97f) * p
            val baseAlpha = if (arc.isHighlightEvent) 0.95f else 0.52f

            val pts = arc.points
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val trans = (p0.transmission + p1.transmission) * 0.5f
                if (trans <= 0.05f) continue

                addColorLine(
                    lineVerts,
                    p0.x * TRAIL_RADIUS, p0.y * TRAIL_RADIUS, p0.z * TRAIL_RADIUS,
                    p1.x * TRAIL_RADIUS, p1.y * TRAIL_RADIUS, p1.z * TRAIL_RADIUS,
                    r, g, b, (baseAlpha * trans).coerceIn(0.08f, 1.0f)
                )
            }

            if (arc.isHighlightEvent && pts.isNotEmpty()) {
                val noonPt = pts.maxByOrNull { it.y } ?: pts[pts.size / 2]
                addColorPoint(
                    pointVerts,
                    noonPt.x * TRAIL_RADIUS, noonPt.y * TRAIL_RADIUS, noonPt.z * TRAIL_RADIUS,
                    r, g, b, 1.0f
                )
            }
        }

        arcsLineVbo.upload(lineVerts, FLOATS_PER_COLOR_VERTEX)
        arcsPointVbo.upload(pointVerts, FLOATS_PER_COLOR_VERTEX)
    }

    private fun rebuildHorizonWallVbo(profile: HorizonObstructionProfile) {
        if (!profile.hasObstructions) {
            horizonWallTriVbo.clear()
            horizonWallLineVbo.clear()
            return
        }

        val triVerts = FloatArrayBuilder(3200)
        val lineVerts = FloatArrayBuilder(1200)
        val steps = 72
        for (s in 0 until steps) {
            val az0Deg = (s.toDouble() / steps) * 360.0
            val az1Deg = ((s + 1).toDouble() / steps) * 360.0
            val el0Deg = SolarAstronomyEngine.horizonElevationAtAzimuth(az0Deg, profile)
            val el1Deg = SolarAstronomyEngine.horizonElevationAtAzimuth(az1Deg, profile)

            if (el0Deg <= 0.1 && el1Deg <= 0.1) continue

            val az0Rad = Math.toRadians(az0Deg)
            val az1Rad = Math.toRadians(az1Deg)
            val b0 = domePos(WALL_RADIUS, 0.0, az0Rad)
            val b1 = domePos(WALL_RADIUS, 0.0, az1Rad)
            val t0 = domePos(WALL_RADIUS, Math.toRadians(el0Deg), az0Rad)
            val t1 = domePos(WALL_RADIUS, Math.toRadians(el1Deg), az1Rad)

            addColorQuad(
                triVerts,
                b0[0], b0[1], b0[2],
                b1[0], b1[1], b1[2],
                t1[0], t1[1], t1[2],
                t0[0], t0[1], t0[2],
                0.28f, 0.34f, 0.44f, 0.38f
            )
            addColorLine(lineVerts, t0[0], t0[1], t0[2], t1[0], t1[1], t1[2], 0.72f, 0.80f, 0.90f, 0.78f)
        }

        horizonWallTriVbo.upload(triVerts, FLOATS_PER_COLOR_VERTEX)
        horizonWallLineVbo.upload(lineVerts, FLOATS_PER_COLOR_VERTEX)
    }

    private fun rebuildCameraAndPaperVbo(cfg: CameraConfig, metrics: OpticsMetrics) {
        val triVerts = FloatArrayBuilder(14000)
        val lineVerts = FloatArrayBuilder(6000)
        val pointVerts = FloatArrayBuilder(64)

        // Ground disc
        val groundSegs = 48
        for (i in 0 until groundSegs) {
            val a0 = (i.toDouble() / groundSegs) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / groundSegs) * 2.0 * PI
            addColorTri(
                triVerts,
                0f, -0.02f, 0f,
                (DOME_RADIUS * sin(a0)).toFloat(), -0.02f, (-DOME_RADIUS * cos(a0)).toFloat(),
                (DOME_RADIUS * sin(a1)).toFloat(), -0.02f, (-DOME_RADIUS * cos(a1)).toFloat(),
                0.03f, 0.045f, 0.075f, 0.78f
            )
        }

        // 3D Projected Paper Mesh on the Celestial Dome + Perspective FOV Cone Frustum
        val uSteps = 20
        val vSteps = 12
        val rayGrid = Array(uSteps + 1) { Array(vSteps + 1) { Triple(0f, 0f, 0f) } }
        for (iu in 0..uSteps) {
            val u = iu.toFloat() / uSteps
            for (iv in 0..vSteps) {
                val v = iv.toFloat() / vSteps
                rayGrid[iu][iv] = SolarAstronomyEngine.inverseProjectPaperRay(u, v, cfg, metrics)
            }
        }

        for (iu in 0 until uSteps) {
            for (iv in 0 until vSteps) {
                val p00 = rayGrid[iu][iv]
                val p10 = rayGrid[iu + 1][iv]
                val p01 = rayGrid[iu][iv + 1]
                val p11 = rayGrid[iu + 1][iv + 1]

                val avgY = (p00.second + p10.second + p01.second + p11.second) * 0.25f
                val aboveHorizon = avgY >= 0f

                val r = if (aboveHorizon) 0.22f else 0.45f
                val g = if (aboveHorizon) 0.74f else 0.22f
                val b = if (aboveHorizon) 0.97f else 0.30f
                val a = if (aboveHorizon) 0.19f else 0.10f

                addColorQuad(
                    triVerts,
                    p00.first * PROJECTION_RADIUS, p00.second * PROJECTION_RADIUS, p00.third * PROJECTION_RADIUS,
                    p10.first * PROJECTION_RADIUS, p10.second * PROJECTION_RADIUS, p10.third * PROJECTION_RADIUS,
                    p11.first * PROJECTION_RADIUS, p11.second * PROJECTION_RADIUS, p11.third * PROJECTION_RADIUS,
                    p01.first * PROJECTION_RADIUS, p01.second * PROJECTION_RADIUS, p01.third * PROJECTION_RADIUS,
                    r, g, b, a
                )
            }
        }

        for (iu in listOf(4, 8, 12, 16)) {
            for (iv in 0 until vSteps) {
                val a = rayGrid[iu][iv]
                val b = rayGrid[iu][iv + 1]
                addColorLine(
                    lineVerts,
                    a.first * PROJECTION_RADIUS, a.second * PROJECTION_RADIUS, a.third * PROJECTION_RADIUS,
                    b.first * PROJECTION_RADIUS, b.second * PROJECTION_RADIUS, b.third * PROJECTION_RADIUS,
                    0.22f, 0.74f, 0.97f, 0.34f
                )
            }
        }
        for (iv in listOf(3, 6, 9)) {
            for (iu in 0 until uSteps) {
                val a = rayGrid[iu][iv]
                val b = rayGrid[iu + 1][iv]
                addColorLine(
                    lineVerts,
                    a.first * PROJECTION_RADIUS, a.second * PROJECTION_RADIUS, a.third * PROJECTION_RADIUS,
                    b.first * PROJECTION_RADIUS, b.second * PROJECTION_RADIUS, b.third * PROJECTION_RADIUS,
                    0.22f, 0.74f, 0.97f, 0.34f
                )
            }
        }

        for (iu in 0 until uSteps) {
            addBorderSegment(lineVerts, rayGrid[iu][0], rayGrid[iu + 1][0], PROJECTION_RADIUS)
            addBorderSegment(lineVerts, rayGrid[iu][vSteps], rayGrid[iu + 1][vSteps], PROJECTION_RADIUS)
        }
        for (iv in 0 until vSteps) {
            addBorderSegment(lineVerts, rayGrid[0][iv], rayGrid[0][iv + 1], PROJECTION_RADIUS)
            addBorderSegment(lineVerts, rayGrid[uSteps][iv], rayGrid[uSteps][iv + 1], PROJECTION_RADIUS)
        }

        // Volumetric FOV cone from pinhole (0,0,0)
        val pinholeOrigin = Triple(0f, 0f, 0f)
        for (iu in 0 until uSteps) {
            addFovFanTri(triVerts, pinholeOrigin, rayGrid[iu][0], rayGrid[iu + 1][0], PROJECTION_RADIUS, 0.96f, 0.65f, 0.14f, 0.06f)
            addFovFanTri(triVerts, pinholeOrigin, rayGrid[iu + 1][vSteps], rayGrid[iu][vSteps], PROJECTION_RADIUS, 0.22f, 0.74f, 0.97f, 0.05f)
        }
        for (iv in 0 until vSteps) {
            addFovFanTri(triVerts, pinholeOrigin, rayGrid[0][iv + 1], rayGrid[0][iv], PROJECTION_RADIUS, 0.22f, 0.74f, 0.97f, 0.06f)
            addFovFanTri(triVerts, pinholeOrigin, rayGrid[uSteps][iv], rayGrid[uSteps][iv + 1], PROJECTION_RADIUS, 0.22f, 0.74f, 0.97f, 0.06f)
        }

        val frustumAnchors = listOf(
            rayGrid[0][0], rayGrid[uSteps][0], rayGrid[0][vSteps], rayGrid[uSteps][vSteps],
            rayGrid[uSteps / 2][0], rayGrid[uSteps / 2][vSteps],
            rayGrid[0][vSteps / 2], rayGrid[uSteps][vSteps / 2]
        )
        frustumAnchors.forEachIndexed { idx, p ->
            val isCorner = idx < 4
            addColorLine(
                lineVerts,
                0f, 0f, 0f,
                p.first * PROJECTION_RADIUS, p.second * PROJECTION_RADIUS, p.third * PROJECTION_RADIUS,
                0.96f, 0.65f, 0.14f, if (isCorner) 0.75f else 0.35f
            )
        }

        val centerRay = rayGrid[uSteps / 2][vSteps / 2]
        addColorLine(
            lineVerts,
            0f, 0f, 0f,
            centerRay.first * PROJECTION_RADIUS, centerRay.second * PROJECTION_RADIUS, centerRay.third * PROJECTION_RADIUS,
            1.0f, 0.86f, 0.42f, 0.92f
        )
        addColorPoint(
            pointVerts,
            centerRay.first * PROJECTION_RADIUS, centerRay.second * PROJECTION_RADIUS, centerRay.third * PROJECTION_RADIUS,
            1.0f, 0.85f, 0.40f, 1.0f
        )

        build3DCameraModel(triVerts, lineVerts, pointVerts, cfg, metrics)

        cameraTriVbo.upload(triVerts, FLOATS_PER_COLOR_VERTEX)
        cameraLineVbo.upload(lineVerts, FLOATS_PER_COLOR_VERTEX)
        cameraPointVbo.upload(pointVerts, FLOATS_PER_COLOR_VERTEX)
    }

    private fun rebuildSunRayVbo(cfg: CameraConfig, sample: SunRaySample3D?) {
        if (sample == null) {
            sunAnimTriVbo.clear()
            sunAnimLineVbo.clear()
            sunAnimPointVbo.clear()
            return
        }

        val triVerts = FloatArrayBuilder(800)
        val lineVerts = FloatArrayBuilder(128)
        val pointVerts = FloatArrayBuilder(64)

        val sx = sample.sunX * TRAIL_RADIUS
        val sy = sample.sunY * TRAIL_RADIUS
        val sz = sample.sunZ * TRAIL_RADIUS

        // Build glowing 3D solar sphere on the sky dome (low-poly icosphere/lat-lon)
        val sunColorR = if (sample.isAboveHorizon) 1.0f else 0.50f
        val sunColorG = if (sample.isAboveHorizon) 0.80f else 0.38f
        val sunColorB = if (sample.isAboveHorizon) 0.22f else 0.32f
        val sunRadius = 0.36f
        val latS = 6
        val lonS = 12
        for (i in 0 until latS) {
            val ph0 = -PI / 2.0 + (i.toDouble() / latS) * PI
            val ph1 = -PI / 2.0 + ((i + 1).toDouble() / latS) * PI
            for (j in 0 until lonS) {
                val th0 = (j.toDouble() / lonS) * 2.0 * PI
                val th1 = ((j + 1).toDouble() / lonS) * 2.0 * PI

                val p00 = spherePt(sx, sy, sz, sunRadius, ph0, th0)
                val p10 = spherePt(sx, sy, sz, sunRadius, ph1, th0)
                val p01 = spherePt(sx, sy, sz, sunRadius, ph0, th1)
                val p11 = spherePt(sx, sy, sz, sunRadius, ph1, th1)

                addColorQuad(
                    triVerts,
                    p00[0], p00[1], p00[2],
                    p10[0], p10[1], p10[2],
                    p11[0], p11[1], p11[2],
                    p01[0], p01[1], p01[2],
                    sunColorR, sunColorG, sunColorB, if (sample.isAboveHorizon) 0.96f else 0.45f
                )
            }
        }

        addColorPoint(pointVerts, sx, sy, sz, 1.0f, 0.94f, 0.72f, 1.0f)

        if (sample.isAboveHorizon) {
            // Incoming sun ray from vault sun sphere straight to pinhole (0,0,0)
            addColorLine(
                lineVerts,
                sx, sy, sz,
                0f, 0f, 0f,
                1.0f, 0.84f, 0.28f, 0.92f
            )

            // Interior inverted pinhole ray hitting internal photographic paper!
            val lx = sample.hitLocalX
            val ly = sample.hitLocalY
            val lz = sample.hitLocalZ
            if (lx != null && ly != null && lz != null) {
                val azRad = Math.toRadians(cfg.azimuthDeg)
                val tiltRad = Math.toRadians(cfg.tiltDeg)
                val cosAz = cos(azRad).toFloat()
                val sinAz = sin(azRad).toFloat()
                val cosT = cos(tiltRad).toFloat()
                val sinT = sin(tiltRad).toFloat()

                val fwd = floatArrayOf(cosT * sinAz, sinT, -cosT * cosAz)
                val right = floatArrayOf(cosAz, 0f, sinAz)
                val up = floatArrayOf(-sinT * sinAz, cosT, sinT * cosAz)

                val wx = lx * right[0] + ly * up[0] + lz * fwd[0]
                val wy = lx * right[1] + ly * up[1] + lz * fwd[1]
                val wz = lx * right[2] + ly * up[2] + lz * fwd[2]

                val hr = if (sample.isInsidePaper) 0.22f else 0.95f
                val hg = if (sample.isInsidePaper) 0.95f else 0.35f
                val hb = if (sample.isInsidePaper) 1.00f else 0.42f

                addColorLine(lineVerts, 0f, 0f, 0f, wx, wy, wz, hr, hg, hb, 0.96f)
                addColorPoint(pointVerts, wx, wy, wz, hr, hg, hb, 1.0f)

                // Also mark the sky-dome intersection along the inverted optical ray
                val u = sample.paperU
                val v = sample.paperV
                val currentSnap = activeSnapshot
                if (u != null && v != null && currentSnap != null) {
                    val skyHit = SolarAstronomyEngine.inverseProjectPaperRay(u, v, cfg, currentSnap.metrics)
                    addColorPoint(
                        pointVerts,
                        skyHit.first * PROJECTION_RADIUS,
                        skyHit.second * PROJECTION_RADIUS,
                        skyHit.third * PROJECTION_RADIUS,
                        1.0f, 0.92f, 0.45f, 1.0f
                    )
                }
            }
        }

        sunAnimTriVbo.upload(triVerts, FLOATS_PER_COLOR_VERTEX)
        sunAnimLineVbo.upload(lineVerts, FLOATS_PER_COLOR_VERTEX)
        sunAnimPointVbo.upload(pointVerts, FLOATS_PER_COLOR_VERTEX)
    }

    private fun build3DCameraModel(
        triVerts: FloatArrayBuilder,
        lineVerts: FloatArrayBuilder,
        pointVerts: FloatArrayBuilder,
        cfg: CameraConfig,
        metrics: OpticsMetrics
    ) {
        val azRad = Math.toRadians(cfg.azimuthDeg)
        val tiltRad = Math.toRadians(cfg.tiltDeg)
        val cosAz = cos(azRad).toFloat()
        val sinAz = sin(azRad).toFloat()
        val cosT = cos(tiltRad).toFloat()
        val sinT = sin(tiltRad).toFloat()

        val fwd = floatArrayOf(cosT * sinAz, sinT, -cosT * cosAz)
        val right = floatArrayOf(cosAz, 0f, sinAz)
        val up = floatArrayOf(-sinT * sinAz, cosT, sinT * cosAz)

        fun camToWorld(lx: Float, ly: Float, lz: Float): FloatArray {
            return floatArrayOf(
                lx * right[0] + ly * up[0] + lz * fwd[0],
                lx * right[1] + ly * up[1] + lz * fwd[1],
                lx * right[2] + ly * up[2] + lz * fwd[2]
            )
        }

        addColorPoint(pointVerts, 0f, 0f, 0f, 1.0f, 0.72f, 0.18f, 1.0f)

        val arcR = 2.0f
        val tiltSteps = 10
        val horizFwd = floatArrayOf(sinAz, 0f, -cosAz)
        addColorLine(
            lineVerts,
            0f, 0.02f, 0f,
            horizFwd[0] * 2.4f, 0.02f, horizFwd[2] * 2.4f,
            0.60f, 0.68f, 0.80f, 0.65f
        )
        for (i in 0 until tiltSteps) {
            val a0 = tiltRad * (i.toDouble() / tiltSteps)
            val a1 = tiltRad * ((i + 1).toDouble() / tiltSteps)
            addColorLine(
                lineVerts,
                (arcR * cos(a0) * sinAz).toFloat(), (arcR * sin(a0)).toFloat(), (-arcR * cos(a0) * cosAz).toFloat(),
                (arcR * cos(a1) * sinAz).toFloat(), (arcR * sin(a1)).toFloat(), (-arcR * cos(a1) * cosAz).toFloat(),
                0.96f, 0.65f, 0.14f, 0.85f
            )
        }

        val scaleMm = 1.35f / maxOf(metrics.focalLengthMm.toFloat(), 55f)

        if (cfg.geometry == ContainerGeometry.CYLINDER) {
            val radius = (cfg.diameterOrDepthMm.toFloat() / 2f) * scaleMm
            val halfH = (cfg.heightMm.toFloat() / 2f) * scaleMm
            val centerZ = -radius
            val segs = 24

            for (s in 0 until segs) {
                val th0 = (s.toDouble() / segs) * 2.0 * PI
                val th1 = ((s + 1).toDouble() / segs) * 2.0 * PI
                val x0 = (radius * sin(th0)).toFloat()
                val z0 = centerZ - (radius * cos(th0)).toFloat()
                val x1 = (radius * sin(th1)).toFloat()
                val z1 = centerZ - (radius * cos(th1)).toFloat()

                val b0 = camToWorld(x0, -halfH, z0)
                val b1 = camToWorld(x1, -halfH, z1)
                val t0 = camToWorld(x0, halfH, z0)
                val t1 = camToWorld(x1, halfH, z1)

                addColorQuad(
                    triVerts,
                    b0[0], b0[1], b0[2],
                    b1[0], b1[1], b1[2],
                    t1[0], t1[1], t1[2],
                    t0[0], t0[1], t0[2],
                    0.18f, 0.24f, 0.35f, 0.55f
                )
                addColorLine(lineVerts, t0[0], t0[1], t0[2], t1[0], t1[1], t1[2], 0.45f, 0.56f, 0.72f, 0.7f)
                addColorLine(lineVerts, b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], 0.45f, 0.56f, 0.72f, 0.7f)
            }

            val halfPaperArcRad = Math.toRadians(cfg.paperArcDegrees.coerceIn(120.0, 320.0) / 2.0)
            val paperR = radius * 0.92f
            val paperHalfH = halfH * 0.88f
            val pSegs = 16
            for (s in 0 until pSegs) {
                val a0 = -halfPaperArcRad + (s.toDouble() / pSegs) * (2.0 * halfPaperArcRad)
                val a1 = -halfPaperArcRad + ((s + 1).toDouble() / pSegs) * (2.0 * halfPaperArcRad)
                val x0 = (paperR * sin(a0)).toFloat()
                val z0 = centerZ - (paperR * cos(a0)).toFloat()
                val x1 = (paperR * sin(a1)).toFloat()
                val z1 = centerZ - (paperR * cos(a1)).toFloat()

                val pb0 = camToWorld(x0, -paperHalfH, z0)
                val pb1 = camToWorld(x1, -paperHalfH, z1)
                val pt0 = camToWorld(x0, paperHalfH, z0)
                val pt1 = camToWorld(x1, paperHalfH, z1)

                addColorQuad(
                    triVerts,
                    pb0[0], pb0[1], pb0[2],
                    pb1[0], pb1[1], pb1[2],
                    pt1[0], pt1[1], pt1[2],
                    pt0[0], pt0[1], pt0[2],
                    0.22f, 0.74f, 0.97f, 0.75f
                )
            }
        } else {
            val depth = cfg.diameterOrDepthMm.toFloat() * scaleMm
            val halfW = (cfg.widthMm.toFloat() / 2f) * scaleMm
            val halfH = (cfg.heightMm.toFloat() / 2f) * scaleMm

            val fbl = camToWorld(-halfW, -halfH, 0f)
            val fbr = camToWorld(halfW, -halfH, 0f)
            val ftr = camToWorld(halfW, halfH, 0f)
            val ftl = camToWorld(-halfW, halfH, 0f)

            val bbl = camToWorld(-halfW, -halfH, -depth)
            val bbr = camToWorld(halfW, -halfH, -depth)
            val btr = camToWorld(halfW, halfH, -depth)
            val btl = camToWorld(-halfW, halfH, -depth)

            addColorQuad(triVerts, fbl[0], fbl[1], fbl[2], fbr[0], fbr[1], fbr[2], ftr[0], ftr[1], ftr[2], ftl[0], ftl[1], ftl[2], 0.16f, 0.22f, 0.34f, 0.38f)
            addColorQuad(triVerts, fbl[0], fbl[1], fbl[2], bbl[0], bbl[1], bbl[2], btl[0], btl[1], btl[2], ftl[0], ftl[1], ftl[2], 0.16f, 0.22f, 0.34f, 0.42f)
            addColorQuad(triVerts, fbr[0], fbr[1], fbr[2], bbr[0], bbr[1], bbr[2], btr[0], btr[1], btr[2], ftr[0], ftr[1], ftr[2], 0.16f, 0.22f, 0.34f, 0.42f)
            addColorQuad(triVerts, ftl[0], ftl[1], ftl[2], ftr[0], ftr[1], ftr[2], btr[0], btr[1], btr[2], btl[0], btl[1], btl[2], 0.16f, 0.22f, 0.34f, 0.35f)
            addColorQuad(triVerts, fbl[0], fbl[1], fbl[2], fbr[0], fbr[1], fbr[2], bbr[0], bbr[1], bbr[2], bbl[0], bbl[1], bbl[2], 0.16f, 0.22f, 0.34f, 0.35f)

            val pbl = camToWorld(-halfW * 0.92f, -halfH * 0.92f, -depth * 0.98f)
            val pbr = camToWorld(halfW * 0.92f, -halfH * 0.92f, -depth * 0.98f)
            val ptr = camToWorld(halfW * 0.92f, halfH * 0.92f, -depth * 0.98f)
            val ptl = camToWorld(-halfW * 0.92f, halfH * 0.92f, -depth * 0.98f)
            addColorQuad(triVerts, pbl[0], pbl[1], pbl[2], pbr[0], pbr[1], pbr[2], ptr[0], ptr[1], ptr[2], ptl[0], ptl[1], ptl[2], 0.22f, 0.74f, 0.97f, 0.78f)

            val edges = listOf(
                fbl to fbr, fbr to ftr, ftr to ftl, ftl to fbl,
                bbl to bbr, bbr to btr, btr to btl, btl to bbl,
                fbl to bbl, fbr to bbr, ftr to btr, ftl to btl
            )
            for ((e0, e1) in edges) {
                addColorLine(lineVerts, e0[0], e0[1], e0[2], e1[0], e1[1], e1[2], 0.52f, 0.64f, 0.80f, 0.82f)
            }
        }
    }

    private fun initCompassTextures(dirs: List<String>) {
        if (compassTexIds[0] == 0) {
            GLES20.glGenTextures(4, compassTexIds, 0)
        }
        val safeDirs = if (dirs.size == 4) dirs else listOf("N", "E", "S", "O")
        val specs = listOf(
            safeDirs[0] to android.graphics.Color.rgb(56, 189, 248),
            safeDirs[1] to android.graphics.Color.rgb(203, 213, 225),
            safeDirs[2] to android.graphics.Color.rgb(245, 166, 35),
            safeDirs[3] to android.graphics.Color.rgb(203, 213, 225)
        )
        specs.forEachIndexed { idx, (letter, colorInt) ->
            val bmp = createCompassBadgeBitmap(letter, colorInt)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, compassTexIds[idx])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            bmp.recycle()
        }

        if (compassQuadVboId == 0) {
            val quadData = FloatArrayBuilder(32).apply {
                val coords = floatArrayOf(
                    -0.8f, 0f, -0.8f, 0f, 0f,
                    -0.8f, 0f, 0.8f, 0f, 1f,
                    0.8f, 0f, 0.8f, 1f, 1f,
                    -0.8f, 0f, -0.8f, 0f, 0f,
                    0.8f, 0f, 0.8f, 1f, 1f,
                    0.8f, 0f, -0.8f, 1f, 0f
                )
                coords.forEach { add(it) }
            }
            val bufArr = IntArray(1)
            GLES20.glGenBuffers(1, bufArr, 0)
            compassQuadVboId = bufArr[0]
            val fb = quadData.toDirectFloatBuffer()
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, compassQuadVboId)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quadData.size * BYTES_PER_FLOAT, fb, GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    private fun createCompassBadgeBitmap(letter: String, accentColor: Int): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(215, 12, 18, 32)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 72f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawCircle(size / 2f, size / 2f, 54f, bgPaint)
        c.drawCircle(size / 2f, size / 2f, 54f, strokePaint)
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        c.drawText(letter, size / 2f, baseline, textPaint)
        return bmp
    }

    private fun drawSkyDomeVbo() {
        if (skyDomeVbo.vboId == 0 || skyDomeVbo.vertexCount == 0) return
        GLES20.glUseProgram(skyProgram)
        GLES20.glUniformMatrix4fv(skyMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, skyDomeVbo.vboId)
        GLES20.glEnableVertexAttribArray(skyPosHandle)
        GLES20.glVertexAttribPointer(skyPosHandle, 3, GLES20.GL_FLOAT, false, 3 * BYTES_PER_FLOAT, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyDomeVbo.vertexCount)
        GLES20.glDisableVertexAttribArray(skyPosHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawColorTrianglesVbo(vbo: GpuVboHandle) {
        if (vbo.vboId == 0 || vbo.vertexCount == 0) return
        GLES20.glDepthMask(false)
        drawColorPrimitiveVbo(GLES20.GL_TRIANGLES, vbo)
        GLES20.glDepthMask(true)
    }

    private fun drawColorLinesVbo(vbo: GpuVboHandle, lineWidth: Float) {
        if (vbo.vboId == 0 || vbo.vertexCount == 0) return
        GLES20.glLineWidth(lineWidth)
        drawColorPrimitiveVbo(GLES20.GL_LINES, vbo)
    }

    private fun drawColorPointsVbo(vbo: GpuVboHandle) {
        if (vbo.vboId == 0 || vbo.vertexCount == 0) return
        drawColorPrimitiveVbo(GLES20.GL_POINTS, vbo)
    }

    private fun drawColorPrimitiveVbo(mode: Int, vbo: GpuVboHandle) {
        val stride = FLOATS_PER_COLOR_VERTEX * BYTES_PER_FLOAT
        GLES20.glUseProgram(colorProgram)
        GLES20.glUniformMatrix4fv(colorMvpHandle, 1, false, mvpMatrix, 0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo.vboId)
        GLES20.glEnableVertexAttribArray(colorPosHandle)
        GLES20.glVertexAttribPointer(colorPosHandle, 3, GLES20.GL_FLOAT, false, stride, 0)

        GLES20.glEnableVertexAttribArray(colorValHandle)
        GLES20.glVertexAttribPointer(colorValHandle, 4, GLES20.GL_FLOAT, false, stride, 3 * BYTES_PER_FLOAT)

        GLES20.glDrawArrays(mode, 0, vbo.vertexCount)

        GLES20.glDisableVertexAttribArray(colorPosHandle)
        GLES20.glDisableVertexAttribArray(colorValHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawCompassLabels() {
        if (compassQuadVboId == 0) return
        GLES20.glUseProgram(texProgram)
        val stride = 5 * BYTES_PER_FLOAT

        val positions = arrayOf(
            floatArrayOf(0f, 0.05f, -COMPASS_RADIUS),
            floatArrayOf(COMPASS_RADIUS, 0.05f, 0f),
            floatArrayOf(0f, 0.05f, COMPASS_RADIUS),
            floatArrayOf(-COMPASS_RADIUS, 0.05f, 0f)
        )
        val model = FloatArray(16)
        val localMvp = FloatArray(16)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(texSamplerHandle, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, compassQuadVboId)

        for (i in 0 until 4) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, positions[i][0], positions[i][1], positions[i][2])
            Matrix.multiplyMM(localMvp, 0, mvpMatrix, 0, model, 0)
            GLES20.glUniformMatrix4fv(texMvpHandle, 1, false, localMvp, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, compassTexIds[i])

            GLES20.glEnableVertexAttribArray(texPosHandle)
            GLES20.glVertexAttribPointer(texPosHandle, 3, GLES20.GL_FLOAT, false, stride, 0)

            GLES20.glEnableVertexAttribArray(texUvHandle)
            GLES20.glVertexAttribPointer(texUvHandle, 2, GLES20.GL_FLOAT, false, stride, 3 * BYTES_PER_FLOAT)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }
        GLES20.glDisableVertexAttribArray(texPosHandle)
        GLES20.glDisableVertexAttribArray(texUvHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun addBorderSegment(
        verts: FloatArrayBuilder,
        a: Triple<Float, Float, Float>,
        b: Triple<Float, Float, Float>,
        radius: Float
    ) {
        val above = (a.second + b.second) * 0.5f >= 0f
        addColorLine(
            verts,
            a.first * radius, a.second * radius, a.third * radius,
            b.first * radius, b.second * radius, b.third * radius,
            if (above) 0.35f else 0.92f,
            if (above) 0.90f else 0.38f,
            if (above) 1.00f else 0.48f,
            if (above) 0.95f else 0.55f
        )
    }

    private fun addFovFanTri(
        verts: FloatArrayBuilder,
        origin: Triple<Float, Float, Float>,
        p1: Triple<Float, Float, Float>,
        p2: Triple<Float, Float, Float>,
        radius: Float,
        r: Float,
        g: Float,
        b: Float,
        a: Float
    ) {
        addColorTri(
            verts,
            origin.first, origin.second, origin.third,
            p1.first * radius, p1.second * radius, p1.third * radius,
            p2.first * radius, p2.second * radius, p2.third * radius,
            r, g, b, a
        )
    }

    private fun addColorQuad(
        verts: FloatArrayBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        addColorTri(verts, x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b, a)
        addColorTri(verts, x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b, a)
    }

    private fun addColorTri(
        verts: FloatArrayBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        verts.add7(x0, y0, z0, r, g, b, a)
        verts.add7(x1, y1, z1, r, g, b, a)
        verts.add7(x2, y2, z2, r, g, b, a)
    }

    private fun addColorLine(
        verts: FloatArrayBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        verts.add7(x0, y0, z0, r, g, b, a)
        verts.add7(x1, y1, z1, r, g, b, a)
    }

    private fun addColorPoint(
        verts: FloatArrayBuilder,
        x: Float, y: Float, z: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        verts.add7(x, y, z, r, g, b, a)
    }

    private fun domePos(radius: Float, elevRad: Double, azRad: Double): FloatArray {
        val x = (radius * cos(elevRad) * sin(azRad)).toFloat()
        val y = (radius * sin(elevRad)).toFloat()
        val z = (-radius * cos(elevRad) * cos(azRad)).toFloat()
        return floatArrayOf(x, y, z)
    }

    private fun spherePt(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        phi: Double,
        theta: Double
    ): FloatArray {
        return floatArrayOf(
            cx + (radius * cos(phi) * sin(theta)).toFloat(),
            cy + (radius * sin(phi)).toFloat(),
            cz + (-radius * cos(phi) * cos(theta)).toFloat()
        )
    }
}
