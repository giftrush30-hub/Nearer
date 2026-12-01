# GPU blend reference validation

`StudioGpuBlendReference` is a graphics-free, straight-alpha CPU oracle for the equations in
`studio_blend_fragment_es2.glsl`. It exists for deterministic JVM tests on tiny pixel samples only;
it must never be selected as a full-resolution movie-rendering fallback.

The tests cover transparent source/backdrop behavior, source-over opacity, Normal, Add,
Multiply, Screen, Overlay, Darken and Lighten, plus invalid numeric input. Overlay explicitly
branches on the backdrop channel, as required by the blend-mode definition.

A future runtime compositor must compare captured GLES output against this oracle for known
RGBA fixtures (including partially transparent pixels), with a small tolerance appropriate to
the shader precision. JVM agreement does not replace device GPU tests, preview/export parity,
or lifecycle tests.
