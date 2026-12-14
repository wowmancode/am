# 3D layer controls in Move & Transform

Move now has X, Y, and Z value boxes in the existing panel. Select Z, then swipe left/right on the normal trackpad to adjust depth; select X or Y to return to normal planar movement. Rotate now has X/Y/Z selectors above the existing dial. Select an axis to use the dial, then tap that axis again (or hold it) to enter a number. Z rotation remains the original native rotation property. Numeric dialogs include Reset and validate finite values.

The new boxes copy the native field background, typeface, text size, colors, 63×25 dp sizing, 15 dp top offset, and 5 dp gaps. Axis labels use the existing small label style; selected axes have a thin native accent border. The controls appear only in Move and Rotate. Existing Scale, Pivot, and Skew panels keep their controls.

Depth, X rotation, and Y rotation use native float keyables in an internal layer projection effect. Selecting one replaces the active keyframe binding with that axis, using the existing keyframe, easing, and animator machinery. Z rotation keeps its native keyable. Updates copy the immutable layer/effect records and use the existing scene holder and undo transactions. Projects and project XML use the app's ordinary effect/keyframe serialization; no preferences or sidecar state store the transform values. Opening Move & Transform alone adds no effect to the layer.

The easing editor stores lens reference paths in its Fragment arguments and restores them with the native reference parser. Each custom axis now has a stable path under `SceneElement::transform.__custom3d_`, with a narrowly scoped parser extension that restores its axis lens. Native parsing then continues for nested animator properties and list indices. This also works when Android recreates the easing Fragment, without depending on the original Move & Transform view or effect instance ID. The earlier helper inherited `Object.toString()`, producing an unresolvable reference and a crash when opening the easing editor. Native XY movement and Z rotation bypass custom lens initialization entirely.

The trackpad's existing undo grouping is retained for depth movement, and its XY snapping is disabled while Z is selected. The rotation dial keeps its normal gesture/undo handlers. Numeric updates use an explicit native undo transaction. The axis selector itself is view state and does not mutate the project.

## Projection and scope

This is a perspective transform of a flat layer, including images, shapes, text, and rendered groups. Positive Z moves the layer away; negative Z brings it closer. The fixed focal distance is 1000 layer units. X/Y tilt is applied about the native layer pivot, with native Z rotation and planar movement preserved. Camera/plane intersection clips points behind the camera and handles edge-on planes without divisions by zero. Back faces are visible. Alpha stays premultiplied.

Orientation is calculated in the vertex shader, with one source sample per fragment. With depth and tilt at zero the shader returns the original pixel directly. No projection effect is attached until a 3D value/keyframe is changed. Preview and export use the same projection independent of framebuffer resolution.

## Intersections and particles

During preview and export, the drawing loop evaluates each active layer’s Position Z at the current frame. Positive values go behind layers at zero, negative values come forward. Layers without a 3D effect sit at zero. Equal flat depths preserve timeline order. Nested groups form their own scene, so their children interact inside that group. Selection outlines and XY motion paths remain planar.

The renderer splits a tilted plane into depth intervals and composites those pieces around flat surfaces. Two tilted planes use extra intervals to approximate their intersection. To limit rendering work, each frame allows up to 64 additional passes for splitting, shared across tilted surfaces. Closely spaced crossings in dense scenes may show stepping. A layer with many effects is more expensive to split. The original scene and timeline stay intact.

Choose the dotted **3D** tile in Shape. This creates a rectangle named **3D Particles** with a procedural effect and a transform. Resize the rectangle to set the emitter area. Open Effects → 3D Particles to change count (1–256), depth range, radius, size variation, horizontal and vertical speed, drift, frequency, softness, opacity, twinkle, seed, and red, green and blue levels. Particles occupy up to eight depth planes centered on the layer’s animated Z. The same seed and time reproduce the same particle positions.

## Projects and effects

From **Backup & Import**, choose **Back up all projects** to save a ZIP of local UUID-named project XML files. Linked media, fonts and custom shader definitions are separate. Keep those available when moving to another device. **Import all projects** checks the ZIP, validates each XML using the native scene reader and stages files before adding them. It skips IDs already present, including projects with pending recovery files. There are limits of 32 MiB per XML and 512 MiB of total uncompressed data. **Import project XML** still opens the native single-project importer.

Recent effects use the name stored with a custom effect when it loads or changes. Other effects use the existing translated title. Border & Shadow suppresses switch callbacks during view binding, skips stale border clicks and defers adapter use until initialization.

## Device checks

1. Make a backup of two projects. Import it into a fresh installation and check the titles, timelines and media links. Reimport it and verify the skip count.
2. Save a custom effect, apply it, check its name in Recents, rename it and reopen the app.
3. Enable a border and a shadow, close and reopen Border & Shadow, then delete a border, undo and reopen again.
4. Move a rectangle through a particle cloud from Z = 400 to −400, then rotate it around X. Compare preview and export at the same frames. Confirm no extra layers appear after saving and reopening.

## Build and validation

The helper is maintained as Java in `patch/java/com/wowmancode/customfx/Transform3dUi.java`. The build generates compile-time stubs from the source APK's exact public method descriptors, builds only the helper classes with Java 8 bytecode, then converts them to smali in the smallest DEX. App, Android, and Kotlin stubs are never packaged. Tool downloads have pinned SHA-256 values. The immutable copy adapters are generated from the native method signatures, using Kotlin masks to preserve unrelated fields.

Every build checks the helper's native method references against the actual APK, including inheritance, access, static calls, and interface dispatch. Hook anchors reject changed native callbacks instead of guessing. Repeated injection of the scene tools is checked locally, and the complete DEX is reassembled from the original APK.

`check-transform3d-keyframes.py` executes the compiled axis path serialization/restoration and the APK's actual reference-parser smali in a bounded interpreter, with mocked Kotlin reflection/model objects. Twelve round trips cover all three new axes, nested animator indices/properties, stable axis identity, and existing native paths. It also reproduces rejection of the previous `Object.toString()` reference and checks the synthetic path's scope. Unknown instructions/APIs fail the check. This verifies the reference round trip; it does not substitute for touch/keyframe playback tests on a phone.

The internal shader compiles and links as GLSL ES 1.00. A separate GPU check compares its output against an independent homography derived by projecting plane corners. Its 96 cases cover positive/negative depth, combined tilts, back faces, pivot offsets, native Z/XY transforms, premultiplied transparency, camera clipping, edge-on planes, and two preview/export raster sizes. Maximum observed RGBA difference was 0.00003064. Existing FX filters retain their 356 passing GPU comparisons and all 56 applied preview assets.

The internal projection is excluded from the public effect gallery and its preview-coverage list. It is bundled and integrity-hashed with the other effects. The signed workflow runs the GPU checks and validates the resulting APK. There is no attached Android device/emulator, so actual touch interactions, native keyframe/undo interaction, project reopening, and phone export still need device testing.
