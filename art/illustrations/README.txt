Pingogram illustration system, final (49 illustrations: 01-47, with 10a/10b/10c)

Sizes  240 x 180: most empty states (16 px margin)
       320 x 200: s09, s10a, s10b, s10c (16 px margin)
       120 x 120: s29, s30-s47, drawn natively (8 px margin)

svg/            One static SVG per scene = the still frame = the reduced-motion frame.
                <path> only. No transforms at rest, no dasharray/pathLength/vector-effect,
                no group opacity, no hex colours.
  class         Slot name: slot-primary, slot-primary-container, slot-secondary-container,
                slot-tertiary-container, slot-surface-high, slot-line, slot-accent.
  data-paint    fill | stroke | fill+stroke. fill+stroke = fill and stroke in the same slot
                (3 px round join on slot-primary softens the dart's corners; 1.5 px on accents).
  stroke        slot-line strokes are 2 px, round caps and joins. The line's "break" is drawn
                as an open path, so no trim is needed.
  *-opacity     A resting fillAlpha/strokeAlpha (e.g. faded speed lines in s05).
  anim-* groups Animated groups; data-pivot = pivotX,pivotY in viewport units.
                Paths inside are named group/part (anim-speed/line-1) for alpha tracks.
  fill-rule     Rings with holes are an outer shape plus a reversed inner one (nonZero works):
                s03 lens, s28 story ring, s39 link rings, s43 key bow.

motion-spec.json  All 49 scenes in one file, keyed s01...s47. Per scene: entrance, then loop x2, then rest on the still frame.
                  Groups move by translateX/Y, rotation, scaleX/Y only; fades are
                  fillAlpha/strokeAlpha on named paths. Easing = M3 tokens; entrances are a
                  spring (medium stiffness, low bounce). Loop delays are offsets within the loop.

contact-sheet.pdf / .png  Every still frame in light and dark, plus the in-app size at 1x.
                Review only. Animated previews are in the per-set zips.
RTL             Ship with autoMirror on; no second drawing.
  autoMirror off: s16, s37
                Both show time (s16's clock hand sweeps clockwise, s37's restore arrow turns
                counter-clockwise), and time keeps its direction in RTL. Every other scene
                ships with autoMirror on.
  s35           Headphones are symmetric; autoMirror on is harmless.

App code       The app draws these files through generated Kotlin (docs/adr/0046-illustrations.md):
                 python3 tools/illustrations/generate.py
               rewrites core/ui/src/main/kotlin/dev/kyralabs/pingogram/core/ui/illustration/Illustrations.kt
               from every SVG, motion-spec.json and this file's autoMirror line (Python 3, no packages).
               Run it after changing any of them and commit both; core:ui's IllustrationSourcesTest fails
               while the generated file is stale. The script stops, naming the scene and the string, on
               anything it cannot read exactly.
