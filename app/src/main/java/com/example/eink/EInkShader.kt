package com.example.eink

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.sin

private const val EINK_AGSL_SHADER = """
uniform shader composable;
uniform float grainStrength;
uniform float3 inkColor;
uniform float3 paperColor;
uniform float ditherEnabled;
uniform float boldnessGamma;
uniform float warmthAmount;
uniform float dimAlpha;
uniform float isDarkMode;

float random(float2 st) {
    return fract(sin(dot(st.xy, float2(12.9898, 78.233))) * 43758.5453123);
}

float bayer4x4(float2 pos) {
    int x = int(mod(pos.x, 4.0));
    int y = int(mod(pos.y, 4.0));
    int index = x + y * 4;
    if (index == 0) return 0.0 / 16.0;   if (index == 1) return 8.0 / 16.0;
    if (index == 2) return 2.0 / 16.0;   if (index == 3) return 10.0 / 16.0;
    if (index == 4) return 12.0 / 16.0;  if (index == 5) return 4.0 / 16.0;
    if (index == 6) return 14.0 / 16.0;  if (index == 7) return 6.0 / 16.0;
    if (index == 8) return 3.0 / 16.0;   if (index == 9) return 11.0 / 16.0;
    if (index == 10) return 1.0 / 16.0;  if (index == 11) return 9.0 / 16.0;
    if (index == 12) return 15.0 / 16.0; if (index == 13) return 7.0 / 16.0;
    if (index == 14) return 13.0 / 16.0;
    return 5.0 / 16.0;
}

half4 main(float2 fragCoord) {
    half4 color = composable.eval(fragCoord);
    float3 src = float3(color.rgb);

    // 1. Rec. 709 luma & ink-to-paper normalization
    float luma = dot(src, float3(0.2126, 0.7152, 0.0722));
    float inkLuma = dot(inkColor, float3(0.2126, 0.7152, 0.0722));
    float paperLuma = dot(paperColor, float3(0.2126, 0.7152, 0.0722));
    float lowL = min(inkLuma, paperLuma);
    float highL = max(inkLuma, paperLuma);
    float span = max(highL - lowL, 0.05);
    float normalized = clamp((luma - lowL) / span, 0.0, 1.0);

    // 2. Optical boldness gamma (0->1.0, 1->1.12, 2->1.24, 3->1.38, 4->1.54)
    if (isDarkMode < 0.5) {
        normalized = pow(normalized, boldnessGamma);
    } else {
        normalized = 1.0 - pow(1.0 - normalized, boldnessGamma);
    }

    // 3. Bayer 4x4 dithering + 16-level (4-bit) quantization
    float dither = ((bayer4x4(fragCoord) - 0.5) / 15.0) * ditherEnabled;
    float quantized = floor(clamp(normalized + dither, 0.0, 1.0) * 15.0 + 0.5) / 15.0;

    // 4. Map back to calibrated ink/paper tones
    float3 lowTone = (isDarkMode < 0.5) ? inkColor : paperColor;
    float3 highTone = (isDarkMode < 0.5) ? paperColor : inkColor;
    float3 finalColor = mix(lowTone, highTone, quantized);

    // 5. Static screen-space paper grain (locked to fragCoord)
    float grain = (random(fragCoord) - 0.5) * grainStrength;
    finalColor = clamp(finalColor + grain, 0.0, 1.0);

    // 6. Blue-light warmth filter
    finalColor.b = clamp(finalColor.b * (1.0 - warmthAmount * 0.28), 0.0, 1.0);
    finalColor.g = clamp(finalColor.g * (1.0 - warmthAmount * 0.08), 0.0, 1.0);

    // 7. Full-range brightness / software dimmer
    finalColor = finalColor * (1.0 - clamp(dimAlpha, 0.0, 0.84));
    return half4(finalColor, color.a);
}
"""

object EInkOpticalMath {
    fun boldnessGamma(level: Int): Float = when (level.coerceIn(0, 4)) {
        0 -> 1.00f
        1 -> 1.12f
        2 -> 1.24f
        3 -> 1.38f
        else -> 1.54f
    }

    fun computeTotalDim(settings: EInkSettings, ambientLight: AmbientLightState): Float {
        val autoOrManualDim = if (settings.ambientMatchingEnabled) {
            ambientLight.autoDimAlpha
        } else {
            (1.0f - settings.manualBrightness.coerceIn(0.03f, 1.0f)) * 0.82f
        }
        return (autoOrManualDim + settings.manualDimmer).coerceIn(0f, 0.84f)
    }

    fun computeTotalWarmth(settings: EInkSettings, ambientLight: AmbientLightState): Float {
        val autoWarmth = if (settings.ambientMatchingEnabled) ambientLight.autoWarmthFactor else 0f
        return (settings.blueLightFilter + autoWarmth).coerceIn(0f, 1.0f)
    }

    fun createBayer4x4Bitmap(): Bitmap {
        val matrix = intArrayOf(
            0, 8, 2, 10,
            12, 4, 14, 6,
            3, 11, 1, 9,
            15, 7, 13, 5
        )
        val pixels = IntArray(16)
        for (i in 0 until 16) {
            val v = (matrix[i] * 255) / 15
            pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(pixels, 4, 4, Bitmap.Config.ARGB_8888)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildRuntimeRenderEffect(
    paperR: Float,
    paperG: Float,
    paperB: Float,
    inkR: Float,
    inkG: Float,
    inkB: Float,
    grain: Float,
    dither: Float,
    gamma: Float,
    warmth: Float,
    dimAlpha: Float,
    darkFlag: Float
): RenderEffect {
    val shader = RuntimeShader(EINK_AGSL_SHADER).apply {
        setFloatUniform("grainStrength", grain)
        setFloatUniform("inkColor", inkR, inkG, inkB)
        setFloatUniform("paperColor", paperR, paperG, paperB)
        setFloatUniform("ditherEnabled", dither)
        setFloatUniform("boldnessGamma", gamma)
        setFloatUniform("warmthAmount", warmth)
        setFloatUniform("dimAlpha", dimAlpha)
        setFloatUniform("isDarkMode", darkFlag)
    }
    return RenderEffect.createRuntimeShaderEffect(shader, "composable")
}

fun Modifier.eInkOpticalSurface(
    settings: EInkSettings,
    ambientLight: AmbientLightState
): Modifier = composed {
    val tone = settings.paperTone
    val reflectance = if (settings.ambientMatchingEnabled) {
        ambientLight.reflectanceGain
    } else {
        AmbientLightCurve.computeManual(settings.manualBrightness).reflectanceGain
    }
    val paperR = (tone.paperBase.red * reflectance).coerceIn(0f, 1f)
    val paperG = (tone.paperBase.green * reflectance).coerceIn(0f, 1f)
    val paperB = (tone.paperBase.blue * reflectance).coerceIn(0f, 1f)
    val inkR = tone.inkPrimary.red
    val inkG = tone.inkPrimary.green
    val inkB = tone.inkPrimary.blue
    val totalDim = EInkOpticalMath.computeTotalDim(settings, ambientLight)
    val totalWarmth = EInkOpticalMath.computeTotalWarmth(settings, ambientLight)
    val gamma = EInkOpticalMath.boldnessGamma(settings.opticalBoldness)
    val grain = if (settings.shaderEnabled) settings.grainStrength else 0f
    val dither = if (settings.shaderEnabled && settings.ditheringEnabled) 1f else 0f
    val darkFlag = if (tone.isDark) 1f else 0f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && settings.shaderEnabled) {
        val effect = remember(
            paperR, paperG, paperB,
            inkR, inkG, inkB,
            grain, dither, gamma, totalWarmth, totalDim, darkFlag
        ) {
            buildRuntimeRenderEffect(
                paperR = paperR, paperG = paperG, paperB = paperB,
                inkR = inkR, inkG = inkG, inkB = inkB,
                grain = grain, dither = dither, gamma = gamma,
                warmth = totalWarmth, dimAlpha = totalDim, darkFlag = darkFlag
            ).asComposeRenderEffect()
        }
        this.graphicsLayer {
            renderEffect = effect
            clip = false
        }
    } else {
        // Fallback for Android < 13 or shader disabled: static paper grain + warmth + dimmer overlays
        val grainPoints = remember {
            buildList {
                var seed = 1337
                repeat(900) {
                    val fx = (sin(seed * 12.9898f) * 43758.5453f).let { it - kotlin.math.floor(it) }
                    val fy = (sin(seed * 78.233f) * 24634.6345f).let { it - kotlin.math.floor(it) }
                    add(Triple(fx, fy, (seed % 2) == 0))
                    seed += 17
                }
            }
        }
        this.drawWithContent {
            drawContent()
            if (grain > 0.001f) {
                val alpha = (grain * 1.1f).coerceIn(0f, 0.14f)
                grainPoints.forEach { (fx, fy, dark) ->
                    drawCircle(
                        color = if (dark) Color(0xFF222222).copy(alpha = alpha)
                        else Color(0xFFE8E6E1).copy(alpha = alpha),
                        radius = 1.2f,
                        center = Offset(fx * size.width, fy * size.height)
                    )
                }
            }
            if (totalWarmth > 0.01f) {
                drawRect(
                    color = Color(0xFFC88A3B).copy(alpha = (totalWarmth * 0.18f).coerceIn(0f, 0.22f))
                )
            }
            if (totalDim > 0.005f) {
                drawRect(
                    color = Color(0xFF141414).copy(alpha = totalDim.coerceIn(0f, 0.84f))
                )
            }
        }
    }
}
