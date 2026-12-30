package com.ag.sampleadsfirstflow.effect.gl

/**
 * GLSL sources. `vUv` always runs 0..1 from the top-left corner of the scene. Rendered textures are
 * stored bottom-up, so shaders read them through `scene()`, which flips v.
 */
internal object Shaders {
    const val VERTEX = """
attribute vec2 aPosition;
varying vec2 vUv;
void main() {
  vUv = vec2(aPosition.x * 0.5 + 0.5, 0.5 - aPosition.y * 0.5);
  gl_Position = vec4(aPosition, 0.0, 1.0);
}
"""

    const val SPRITE_VERTEX = """
attribute vec2 aPosition;
uniform vec4 uRect;
uniform vec2 uRotation;
uniform float uAspect;
varying vec2 vUv;
void main() {
  vUv = vec2(aPosition.x * 0.5 + 0.5, 0.5 - aPosition.y * 0.5);
  vec2 local = vec2(aPosition.x, -aPosition.y) * uRect.zw * 0.5;
  vec2 turned = vec2(local.x * uRotation.x - local.y * uRotation.y, local.x * uRotation.y + local.y * uRotation.x);
  vec2 p = uRect.xy + turned;
  gl_Position = vec4(p.x / uAspect * 2.0 - 1.0, 1.0 - p.y * 2.0, 0.0, 1.0);
}
"""

    const val CAMERA = """
#extension GL_OES_EGL_image_external : require
precision mediump float;
varying highp vec2 vUv;
uniform samplerExternalOES uTexture;
uniform highp mat4 uTexMatrix;
uniform highp vec2 uVisible;
void main() {
  highp vec2 st = 0.5 + (vec2(vUv.x, 1.0 - vUv.y) - 0.5) * uVisible;
  gl_FragColor = vec4(texture2D(uTexture, (uTexMatrix * vec4(st, 0.0, 1.0)).xy).rgb, 1.0);
}
"""

    const val IMAGE = """
precision mediump float;
varying highp vec2 vUv;
uniform sampler2D uTexture;
uniform highp vec2 uVisible;
void main() { gl_FragColor = vec4(texture2D(uTexture, 0.5 + (vUv - 0.5) * uVisible).rgb, 1.0); }
"""

    const val COPY = """
precision mediump float;
varying highp vec2 vUv;
uniform sampler2D uTexture;
void main() { gl_FragColor = vec4(texture2D(uTexture, vec2(vUv.x, 1.0 - vUv.y)).rgb, 1.0); }
"""

    /** Bitmaps are uploaded with premultiplied alpha. */
    const val SPRITE = """
precision mediump float;
varying highp vec2 vUv;
uniform sampler2D uTexture;
uniform float uAlpha;
void main() { gl_FragColor = texture2D(uTexture, vUv) * uAlpha; }
"""

    private const val COMMON = """
precision highp float;
varying vec2 vUv;
uniform sampler2D uTexture;
uniform float uTime;
uniform float uAspect;

vec3 scene(vec2 uv) { uv = clamp(uv, 0.0, 1.0); return texture2D(uTexture, vec2(uv.x, 1.0 - uv.y)).rgb; }
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
float hash(vec2 p) { p = fract(p * vec2(123.34, 345.45)); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}
float fbm(vec2 p) { return noise(p) * 0.55 + noise(p * 2.1 + 7.3) * 0.3 + noise(p * 4.3 + 1.7) * 0.15; }
vec3 rainbow(float t) { return 0.5 + 0.5 * cos(6.2832 * (t + vec3(0.0, 0.33, 0.67))); }
vec2 turn(vec2 p, float a) { float s = sin(a), c = cos(a); return vec2(c * p.x - s * p.y, s * p.x + c * p.y); }
"""

    /** Each body returns the colour of the effect at `uv`; `p` is the offset from the frame centre. */
    private val EFFECTS = listOf(
        // Golden Aura
        """vec3 c = scene(uv); float l = luma(c);
        vec3 gold = mix(vec3(0.16, 0.05, 0.0), vec3(1.0, 0.72, 0.18), l) + vec3(1.0, 0.95, 0.7) * pow(l, 4.0);
        float glint = pow(noise(uv * vec2(uAspect, 1.0) * 90.0 + uTime), 14.0) * 5.0;
        return gold + glint * vec3(1.0, 0.85, 0.4) + 0.18 * vec3(1.0, 0.7, 0.2) * sin(length(p) * 40.0 - uTime * 5.0);""",
        // Flame Palm
        """vec2 q = vec2(p.x * 9.0, p.y * 6.0 + uTime * 2.6); float n = fbm(q + fbm(q * 1.4) * 1.3);
        float heat = clamp(n * 1.7 - 0.35 + clamp(p.y, -0.2, 0.2) * 1.4, 0.0, 1.3);
        vec3 fire = vec3(1.5, 0.75, 0.22) * heat + vec3(1.0, 0.75, 0.3) * pow(heat, 4.0) * 0.6;
        return scene(uv + (n - 0.5) * 0.02) * vec3(0.55, 0.3, 0.25) + fire;""",
        // Light Burst
        """vec2 d = (uv - uCenterUv) * 0.05; vec3 c = scene(uv); vec3 sum = vec3(0.0);
        for (int i = 0; i < 8; i++) { vec3 s = scene(uv - d * float(i)); sum += s * smoothstep(0.35, 1.0, luma(s)); }
        float a = atan(p.y, p.x); float rays = pow(noise(vec2(a * 6.0, uTime * 0.8)), 2.0) * exp(-length(p) * 4.0);
        return c * 0.75 + sum * 0.28 + vec3(1.0, 0.95, 0.75) * (rays * 1.3 + 0.03 / (length(p) + 0.05));""",
        // Star Dust
        """vec3 c = vec3(luma(scene(uv))) * vec3(0.35, 0.42, 0.95); vec3 s = vec3(0.0);
        for (int i = 0; i < 3; i++) { float k = float(i); vec2 g = p * (14.0 + k * 11.0) + vec2(k * 3.7, uTime * (0.5 + k * 0.35));
          vec2 id = floor(g); vec2 f = fract(g) - 0.5; float h = hash(id + k);
          f -= (vec2(h, fract(h * 17.0)) - 0.5) * 0.6; float tw = 0.5 + 0.5 * sin(uTime * 4.0 + h * 40.0);
          s += step(0.55, h) * tw * 0.018 / (dot(f, f) + 0.012) * rainbow(h) * 0.7; }
        return c + s;""",
        // Energy Ring
        """float r = length(p); float a = atan(p.y, p.x);
        float w = sin(r * 70.0 - uTime * 8.0 + sin(a * 3.0 + uTime * 2.0)); vec2 off = normalize(p + 1e-4) * w * 0.006;
        vec3 c = vec3(scene(uv + off).r, scene(uv).g, scene(uv - off).b) * vec3(0.55, 0.8, 1.1);
        float ring = smoothstep(0.75, 1.0, w); float seg = 0.5 + 0.5 * step(0.0, sin(a * 8.0 + uTime * 3.0));
        return c + ring * seg * vec3(0.1, 0.75, 1.0);""",
        // Spark Trail
        """vec3 c = scene(uv) * vec3(0.7, 0.5, 0.4); vec3 s = vec3(0.0);
        for (int i = 0; i < 3; i++) { float k = float(i); vec2 g = turn(p, 0.35) * vec2(26.0 + k * 8.0, 5.0) - vec2(0.0, uTime * (2.4 + k));
          float h = hash(vec2(floor(g.x), k)); g.y += h * 9.0; float n = hash(floor(g) + k); vec2 f = fract(g);
          float streak = smoothstep(0.35, 0.0, abs(f.x - 0.5)) * pow(f.y, 6.0); s += step(0.6, n) * streak * vec3(1.6, 0.8, 0.25); }
        return c + s;""",
        // Glow Hands
        """vec2 e = vec2(0.0022 / uAspect, 0.0022);
        float gx = luma(scene(uv + vec2(e.x, 0.0))) - luma(scene(uv - vec2(e.x, 0.0)));
        float gy = luma(scene(uv + vec2(0.0, e.y))) - luma(scene(uv - vec2(0.0, e.y)));
        float edge = clamp(length(vec2(gx, gy)) * 7.0, 0.0, 1.0);
        vec3 tint = mix(vec3(0.1, 1.0, 0.8), vec3(0.6, 0.3, 1.0), 0.5 + 0.5 * sin(uTime + uv.y * 8.0));
        return scene(uv) * 0.16 + edge * tint * 1.7;""",
        // Aurora
        """vec3 c = scene(uv) * vec3(0.35, 0.5, 0.6); float n = fbm(vec2(p.x * 5.0 + uTime * 0.4, uTime * 0.25));
        float wave = p.y * 5.0 + n * 3.0 - 1.4; float veil = exp(-wave * wave * 1.6); float lines = 0.65 + 0.35 * noise(vec2(p.x * 60.0, uTime));
        vec3 col = mix(vec3(0.15, 1.0, 0.55), vec3(0.6, 0.3, 1.0), clamp(p.y * 3.0 + 0.5, 0.0, 1.0));
        return c + col * lines * (veil + 0.35 * exp(-abs(wave + 1.6)));""",
        // Pulse Wave
        """float r = length(p); float w = sin(r * 45.0 - uTime * 7.0) * exp(-r * 2.5);
        vec2 off = normalize(p + 1e-4) * w * 0.022; vec3 c = scene(uv + vec2(off.x / uAspect, off.y));
        return c * vec3(0.6, 0.85, 1.15) + max(w, 0.0) * vec3(0.15, 0.5, 0.9);""",
        // Halo
        """vec3 c = scene(uv); vec3 b = vec3(0.0);
        for (int i = 0; i < 8; i++) { float a = float(i) * 0.785; b += scene(uv + vec2(cos(a) / uAspect, sin(a)) * 0.012); }
        float r = length(p); float ring = exp(-pow((r - 0.11 - 0.012 * sin(uTime * 2.0)) * 38.0, 2.0));
        return mix(c, b / 8.0, 0.6) * vec3(1.08, 0.92, 1.12) + 0.08 + ring * rainbow(atan(p.y, p.x) / 6.2832 + uTime * 0.15);""",
        // Comet
        """vec3 c = vec3(luma(scene(uv))) * vec3(0.2, 0.32, 0.6); vec3 s = vec3(0.0);
        for (int i = 0; i < 4; i++) { float k = float(i); float t = fract(uTime * (0.35 + k * 0.07) + k * 0.27);
          vec2 h = vec2(-0.3 + t * 0.6, -0.16 + k * 0.1 + t * 0.12); vec2 d = p - h; vec2 dir = normalize(vec2(0.6, 0.12));
          float along = dot(d, -dir); float side = abs(dot(d, vec2(-dir.y, dir.x)));
          float tail = step(0.0, along) * exp(-along * 9.0) * smoothstep(0.012 * (1.0 - along * 2.0), 0.0, side);
          s += (tail + 0.00035 / (dot(d, d) + 0.0002)) * mix(vec3(0.7, 0.9, 1.0), vec3(1.0, 0.6, 0.35), k * 0.3); }
        return c + s;""",
        // Prism
        """float a = atan(p.y, p.x) + uTime * 0.2; float r = length(p); float seg = 1.0472; a = abs(mod(a, seg) - seg * 0.5);
        vec2 q = vec2(cos(a), sin(a)) * r; q = vec2(q.x / uAspect, q.y);
        vec3 c = vec3(scene(uCenterUv + q * 1.05).r, scene(uCenterUv + q).g, scene(uCenterUv + q * 0.95).b);
        return c * 0.85 + rainbow(r * 4.0 - uTime * 0.3) * 0.22;""",
    )

    val effectCount: Int get() = EFFECTS.size

    fun frameEffect(index: Int): String = COMMON + """
const int MAX_POINTS = 6;
uniform vec2 uPoints[MAX_POINTS];
uniform vec2 uNextPoints[MAX_POINTS];
uniform int uPointCount;
uniform vec2 uCenterUv;
uniform float uIntensity;
uniform float uReverse;
uniform vec3 uColor;

vec3 effect(vec2 uv, vec2 p) {
${EFFECTS[index]}
}

float polygonDistance(vec2 p) {
  float d = 1e6; float s = 1.0;
  for (int i = 0; i < MAX_POINTS; i++) {
    if (i >= uPointCount) break;
    vec2 a = uPoints[i];
    vec2 b = uNextPoints[i];
    vec2 e = a - b; vec2 w = p - b;
    vec2 q = w - e * clamp(dot(w, e) / max(dot(e, e), 1e-6), 0.0, 1.0);
    d = min(d, dot(q, q));
    bvec3 c = bvec3(p.y >= b.y, p.y < a.y, e.x * w.y > e.y * w.x);
    if (all(c) || all(not(c))) s = -s;
  }
  return s * sqrt(d);
}

void main() {
  vec3 base = scene(vUv);
  if (uIntensity <= 0.001 || uPointCount < 3) { gl_FragColor = vec4(base, 1.0); return; }
  vec2 pos = vec2(vUv.x * uAspect, vUv.y);
  float d = polygonDistance(pos);
  float mask = smoothstep(0.002, -0.002, d);
  mask = mix(mask, 1.0 - mask, uReverse) * uIntensity;
  vec3 color = base;
  if (mask > 0.001) color = mix(base, clamp(effect(vUv, pos - vec2(uCenterUv.x * uAspect, uCenterUv.y)), 0.0, 1.0), mask);
  float line = smoothstep(0.0032, 0.0012, abs(d)) + 0.55 * exp(-abs(d) * 75.0);
  gl_FragColor = vec4(color + uColor * line * uIntensity, 1.0);
}
"""

    /** Orbs, merged vortex and explosion, drawn over the camera image. */
    const val COSMIC = COMMON + """
uniform vec4 uFirst;   // xy position, z radius, w alpha
uniform vec4 uSecond;
uniform vec4 uVortex;
uniform vec4 uBurst;   // xy position, z progress
uniform vec3 uFirstColor;
uniform vec3 uSecondColor;
uniform vec3 uVortexColor;

vec3 orb(vec2 p, vec4 o, vec3 color, float spin) {
  if (o.w <= 0.0) return vec3(0.0);
  vec2 d = (p - o.xy) / o.z; float r = length(d); if (r > 4.0) return vec3(0.0);
  float a = atan(d.y, d.x); float swirl = 0.5 + 0.5 * sin(a * 3.0 + r * 9.0 - uTime * 9.0 * spin);
  float core = exp(-r * r * 3.5) * 1.5; float body = smoothstep(1.05, 0.5, r) * (0.35 + 0.65 * swirl);
  float glow = 0.32 * exp(-r * 1.5) * smoothstep(4.0, 2.0, r);
  return (vec3(1.0) * core * 0.8 + color * (body + glow * 2.0)) * o.w;
}

vec3 vortex(vec2 p, vec4 o) {
  if (o.w <= 0.0) return vec3(0.0);
  vec2 d = (p - o.xy) / o.z; float r = length(d); if (r > 4.0) return vec3(0.0);
  float a = atan(d.y, d.x); float arms = 0.5 + 0.5 * sin(a * 4.0 - log(r + 0.08) * 7.0 - uTime * 7.0);
  arms *= 0.6 + 0.8 * noise(vec2(a * 3.0 + uTime, r * 6.0 - uTime * 2.0));
  float disc = smoothstep(2.0, 0.3, r) * arms; float core = exp(-r * r * 5.0) * 2.2;
  float ring = exp(-pow((r - 1.5 - 0.08 * sin(uTime * 6.0)) * 7.0, 2.0)) * 0.6;
  vec3 mixColor = mix(uFirstColor, uSecondColor, 0.5 + 0.5 * sin(a * 2.0 - uTime * 3.0));
  return (vec3(1.0) * core + mix(uVortexColor, mixColor, 0.45) * (disc * 1.5 + ring) + uVortexColor * 0.5 * exp(-r * 1.3) * smoothstep(4.0, 2.0, r)) * o.w;
}

void main() {
  vec2 p = vec2(vUv.x * uAspect, vUv.y);
  vec2 bend = vec2(0.0);
  if (uVortex.w > 0.0) { vec2 d = p - uVortex.xy; float r = length(d) / uVortex.z; bend = d * 0.28 * exp(-r * 1.2) * uVortex.w; }
  vec3 light = orb(p, uFirst, uFirstColor, 1.0) + orb(p, uSecond, uSecondColor, -1.0) + vortex(p, uVortex);
  if (uBurst.z > 0.0) {
    vec2 d = p - uBurst.xy; float r = length(d); float t = uBurst.z; float fade = 1.0 - t;
    float a = atan(d.y, d.x); float rays = 0.5 + noise(vec2(a * 9.0, t * 4.0));
    light += (exp(-pow((r - t * 0.75) * 16.0, 2.0)) * rays * uVortexColor * 1.8 + vec3(1.0) * exp(-r * (3.0 + t * 9.0)) * 1.4) * fade;
    bend += d / (r + 0.01) * 0.03 * fade * exp(-pow((r - t * 0.75) * 10.0, 2.0));
  }
  vec3 base = scene(vUv + vec2(bend.x / uAspect, bend.y));
  float dim = 1.0 - 0.3 * uVortex.w;
  gl_FragColor = vec4(base * dim + light, 1.0);
}
"""
}
