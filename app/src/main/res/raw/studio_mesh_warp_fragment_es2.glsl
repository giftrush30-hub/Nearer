#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform vec4 uWarpPins[8];
uniform float uWarpRadii[8];
uniform float uWarpCount;
uniform float uFrameAspect;
varying vec2 vTexSamplingCoord;

void main() {
  vec2 sourceUv = vTexSamplingCoord;
  for (int i = 0; i < 8; i++) {
    if (float(i) < uWarpCount) {
      vec4 pin = uWarpPins[i];
      float radius = max(uWarpRadii[i], 0.001);
      vec2 pixelSpaceDelta = (sourceUv - pin.xy) * vec2(uFrameAspect, 1.0);
      float distanceToPin = length(pixelSpaceDelta);
      float influence = 1.0 - smoothstep(0.0, radius, distanceToPin);
      sourceUv -= pin.zw * influence;
    }
  }
  sourceUv = clamp(sourceUv, vec2(0.0), vec2(1.0));
  gl_FragColor = texture2D(uTexSampler, sourceUv);
}
