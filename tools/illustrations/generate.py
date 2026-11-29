#!/usr/bin/env python3
"""Generates core:ui's illustration scenes from art/illustrations (docs/adr/0046-illustrations.md).

Reads every pingogram-sNN.svg (the still frame), motion-spec.json (the motion) and README.txt (which scenes do not
mirror), and writes one Kotlin file in core:ui. Python 3 standard library only; the output depends on the inputs
alone. Anything it cannot read exactly fails the script with the scene and the string: no silent defaults.

    python3 tools/illustrations/generate.py
"""

import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ART = ROOT / "art" / "illustrations"
OUTPUT = ROOT / "core/ui/src/main/kotlin/dev/kyralabs/pingogram/core/ui/illustration/Illustrations.kt"
SVG = "{http://www.w3.org/2000/svg}"

# ADR 0046, point 6.
MAX_PATHS = 40
MAX_SOURCE_BYTES = 12 * 1024

SLOTS = {
    "slot-primary": "Primary",
    "slot-primary-container": "PrimaryContainer",
    "slot-secondary-container": "SecondaryContainer",
    "slot-tertiary-container": "TertiaryContainer",
    "slot-surface-high": "SurfaceHigh",
    "slot-line": "Line",
    "slot-accent": "Accent",
}
PAINTS = {"fill": "Fill", "stroke": "Stroke", "fill+stroke": "FillAndStroke"}
# SVG's own defaults where an attribute is absent: butt caps, miter joins.
CAPS = {"butt": "Butt", "round": "Round", "square": "Square"}
JOINS = {"miter": "Miter", "round": "Round", "bevel": "Bevel"}
PATH_ATTRIBUTES = {
    "id", "class", "data-paint", "d", "fill", "stroke-width", "stroke-linecap", "stroke-linejoin",
    "fill-opacity", "stroke-opacity",
}
EASINGS = {
    "spring, medium stiffness, low bounce": "Spring",
    "emphasized": "Emphasized",
    "emphasized-decelerate": "EmphasizedDecelerate",
    "emphasized-accelerate": "EmphasizedAccelerate",
    "standard": "Standard",
    "standard-decelerate": "StandardDecelerate",
    "standard-accelerate": "StandardAccelerate",
}
# Each spec property and the scalar properties it sets, with the kind of value a keyframe gives it.
PROPERTIES = {
    "translateX/Y": (["TranslateX", "TranslateY"], "pair"),
    "scaleX/Y": (["ScaleX", "ScaleY"], "number"),
    "scaleX": (["ScaleX"], "number"),
    "scaleY": (["ScaleY"], "number"),
    "rotation": (["Rotation"], "degrees"),
    "fillAlpha": (["FillAlpha"], "number"),
    "strokeAlpha": (["StrokeAlpha"], "number"),
}
TRANSFORM_REST = {"TranslateX": 0.0, "TranslateY": 0.0, "ScaleX": 1.0, "ScaleY": 1.0, "Rotation": 0.0}
NUMBER = r"-?\d+(?:\.\d+)?"


class GenerationError(Exception):
    pass


def fail(scene, message, text):
    raise GenerationError(f"{scene}: {message}: {text!r}")


def number(scene, text):
    clean = text.strip().replace("−", "-")
    if not re.fullmatch(NUMBER, clean):
        fail(scene, "not a number", text)
    return float(clean)


def millis(scene, text, signed):
    match = re.fullmatch(r"(\+?)(\d+) ms", text)
    if not match or (match.group(1) == "+") != signed:
        fail(scene, "not a duration" + (" offset (+N ms)" if signed else " (N ms)"), text)
    return int(match.group(2))


def split_top_level(text):
    """Splits at ", " outside parentheses: "(0, -10), -6°" -> ["(0, -10)", "-6°"]."""
    parts, depth, current = [], 0, ""
    for char in text:
        depth += char == "("
        depth -= char == ")"
        if char == "," and depth == 0:
            parts.append(current.strip())
            current = ""
        else:
            current += char
    parts.append(current.strip())
    return parts


def component(scene, kind, text):
    """One property's value in a keyframe, as the scalars it sets."""
    if kind == "pair":
        match = re.fullmatch(r"\((.+),(.+)\)", text)
        if not match:
            fail(scene, "not an (x, y) pair", text)
        return [number(scene, match.group(1)), number(scene, match.group(2))]
    if kind == "degrees":
        if not text.endswith("°"):
            fail(scene, "not an angle in degrees", text)
        return [number(scene, text[:-1])]
    return [number(scene, text)]


def read_svg(scene, path):
    root = ET.parse(path).getroot()
    width, height = root.get("width"), root.get("height")
    if root.get("viewBox") != f"0 0 {width} {height}":
        fail(scene, "viewBox is not 0 0 width height", root.get("viewBox"))
    groups, paths = [], []
    for element in root:
        if element.tag != SVG + "g":
            fail(scene, "a top-level element is not a <g>", element.tag)
        group_id = element.get("id") or fail(scene, "a <g> has no id", ET.tostring(element)[:60])
        if group_id.startswith("anim-"):
            pivot = element.get("data-pivot") or fail(scene, "an anim group has no data-pivot", group_id)
            x, y = (number(scene, value) for value in pivot.split(","))
            groups.append((group_id, x, y))
            group_index = len(groups) - 1
        elif re.sub(r"-\d+$", "", group_id) in SLOTS:
            # slot-line-2: a second group of a slot, for the drawing order; each path names its own slot.
            if element.get("data-pivot") is not None:
                fail(scene, "a slot group has a pivot", group_id)
            group_index = -1
        else:
            fail(scene, "a <g> is neither a slot nor an anim group", group_id)
        if set(element.attrib) - {"id", "data-pivot"}:
            fail(scene, "a <g> has other attributes", sorted(element.attrib))
        for child in element:
            if child.tag != SVG + "path":
                fail(scene, "a group holds something other than <path>", child.tag)
            paths.append(read_path(scene, child, group_index))
    return int(width), int(height), groups, paths


def read_path(scene, element, group_index):
    attributes = element.attrib
    unknown = set(attributes) - PATH_ATTRIBUTES
    if unknown:
        fail(scene, "a path has attributes the format does not have", sorted(unknown))
    slot = SLOTS.get(attributes.get("class")) or fail(scene, "unknown slot", attributes.get("class"))
    paint = PAINTS.get(attributes.get("data-paint")) or fail(scene, "unknown data-paint", attributes.get("data-paint"))
    strokes = paint != "Fill"
    if (attributes.get("fill") == "none") != (paint == "Stroke"):
        fail(scene, 'fill="none" must mark exactly the stroke-only paths', attributes.get("d", "")[:40])
    if strokes != ("stroke-width" in attributes):
        fail(scene, "stroke-width must be given exactly on stroked paths", attributes.get("d", "")[:40])
    cap = CAPS.get(attributes.get("stroke-linecap", "butt")) or fail(
        scene, "unknown stroke-linecap", attributes.get("stroke-linecap"))
    join = JOINS.get(attributes.get("stroke-linejoin", "miter")) or fail(
        scene, "unknown stroke-linejoin", attributes.get("stroke-linejoin"))
    data = attributes.get("d") or fail(scene, "a path has no d", attributes.get("id"))
    return {
        "name": attributes.get("id"),
        "group": group_index,
        "slot": slot,
        "paint": paint,
        "stroke_width": number(scene, attributes["stroke-width"]) if strokes else 0.0,
        "cap": cap,
        "join": join,
        "fill_alpha": number(scene, attributes.get("fill-opacity", "1")),
        "stroke_alpha": number(scene, attributes.get("stroke-opacity", "1")),
        "data": data,
    }


def read_tracks(scene, spec, groups, paths):
    group_ids = [group[0] for group in groups]
    tracks = []
    for raw in spec["tracks"]:
        if set(raw) != {"ph", "g", "p", "v", "d", "dl", "e"}:
            fail(scene, "a track has other fields", sorted(raw))
        if raw["ph"] == "Entrance":
            phase = "Entrance"
        else:
            match = re.fullmatch(r"Loop ×(\d+) · (\d+) ms", raw["ph"])
            if not match or int(match.group(1)) != spec["loops"] or int(match.group(2)) != spec["loop_ms"]:
                fail(scene, "a loop phase that is not the scene's loop", raw["ph"])
            phase = "Loop"
        duration = millis(scene, raw["d"], signed=False)
        delay = millis(scene, raw["dl"], signed=phase == "Loop")
        limit = spec["entrance_ms"] if phase == "Entrance" else spec["loop_ms"]
        if delay + duration > limit:
            fail(scene, f"a track ends after its phase ({limit} ms)", f'{raw["g"]} {raw["dl"]} + {raw["d"]}')
        easing = EASINGS.get(raw["e"]) or fail(scene, "unknown easing", raw["e"])
        if easing == "Spring" and phase == "Loop":
            fail(scene, "a loop track cannot be a spring", raw["e"])
        names = [name.strip() for name in raw["p"].split(",")]
        unknown = [name for name in names if name not in PROPERTIES]
        if unknown:
            fail(scene, "unknown property", raw["p"])
        scalars = [scalar for name in names for scalar in PROPERTIES[name][0]]
        alpha = any(scalar.endswith("Alpha") for scalar in scalars)
        if alpha and len(names) > 1:
            fail(scene, "an alpha cannot be combined with other properties", raw["p"])
        targets = alpha_targets(scene, raw["g"], paths) if alpha else [transform_target(scene, raw["g"], group_ids)]
        keyframes = [keyframe(scene, text, names) for text in raw["v"].split(" → ")]
        if len(keyframes) < 2:
            fail(scene, "fewer than two keyframes", raw["v"])
        if phase == "Entrance" and (len(keyframes) != 2 or keyframes[-1] is not None):
            fail(scene, "an entrance must go from one value to rest", raw["v"])
        for target in targets:
            for index, scalar in enumerate(scalars):
                rest = paths[target]["fill_alpha" if scalar == "FillAlpha" else "stroke_alpha"] if alpha \
                    else TRANSFORM_REST[scalar]
                values = [rest if frame is None else frame[index] for frame in keyframes]
                if phase == "Loop" and (values[0] != rest or values[-1] != rest):
                    fail(scene, "a loop must start and end at rest", raw["v"])
                tracks.append((phase, target, scalar, values, duration, delay, easing))
    return tracks


def transform_target(scene, name, group_ids):
    if name not in group_ids:
        fail(scene, "a transform's group is not an anim group", name)
    return group_ids.index(name)


def alpha_targets(scene, name, paths):
    if name.endswith("*"):
        matches = [index for index, path in enumerate(paths) if (path["name"] or "").startswith(name[:-1])]
    else:
        matches = [index for index, path in enumerate(paths) if path["name"] == name]
    if not matches:
        fail(scene, "an alpha's path does not exist", name)
    return matches


def keyframe(scene, text, names):
    """A keyframe's scalars in the order of the properties, or None for rest."""
    text = text.strip()
    if text == "rest":
        return None
    parts = split_top_level(text)
    if len(parts) != len(names):
        fail(scene, f"a keyframe needs one value per property ({', '.join(names)})", text)
    values = []
    for part, name in zip(parts, names):
        scalars, kind = PROPERTIES[name]
        parsed = component(scene, kind, part)
        # "scaleX/Y" takes one number for both axes; a pair sets one scalar each.
        values += parsed * len(scalars) if len(parsed) == 1 else parsed
    return values


def non_mirrored(readme):
    match = re.search(r"autoMirror off:\s*(.+)", readme)
    if not match:
        raise GenerationError("README.txt: no 'autoMirror off:' line")
    ids = [part.strip() for part in match.group(1).split(",")]
    if not all(re.fullmatch(r"s\d+[a-c]?", scene) for scene in ids):
        raise GenerationError(f"README.txt: autoMirror off lists something other than scenes: {match.group(1)!r}")
    return set(ids)


def read_scenes():
    spec = json.loads((ART / "motion-spec.json").read_text(encoding="utf-8"))
    still = non_mirrored((ART / "README.txt").read_text(encoding="utf-8"))
    files = {re.fullmatch(r"pingogram-(s\d+[a-c]?)\.svg", path.name).group(1): path
             for path in ART.glob("pingogram-s*.svg")}
    if set(files) != set(spec):
        raise GenerationError(f"SVGs and motion-spec.json differ: {sorted(set(files) ^ set(spec))}")
    if not still <= set(spec):
        raise GenerationError(f"README.txt names scenes that do not exist: {sorted(still - set(spec))}")
    scenes = []
    for scene in sorted(spec, key=lambda key: (int(re.search(r"\d+", key).group()), key)):
        source = files[scene].read_bytes()
        if len(source) > MAX_SOURCE_BYTES:
            fail(scene, f"the SVG is over {MAX_SOURCE_BYTES} bytes", len(source))
        entry = spec[scene]
        width, height, groups, paths = read_svg(scene, files[scene])
        if [width, height] != entry["size"]:
            fail(scene, "the SVG's size is not the spec's", f"{width} x {height}")
        if len(paths) > MAX_PATHS:
            fail(scene, f"more than {MAX_PATHS} paths", len(paths))
        pivots = {name: [float(value) for value in pivot] for name, pivot in entry["pivots"].items()}
        if pivots != {group[0]: [group[1], group[2]] for group in groups}:
            fail(scene, "the spec's pivots are not the SVG's", entry["pivots"])
        scenes.append({
            "id": scene,
            "title": entry["title"],
            "width": width,
            "height": height,
            "mirrors": scene not in still,
            "entrance": entry["entrance_ms"],
            "loop": entry["loop_ms"],
            "loops": entry["loops"],
            "groups": groups,
            "paths": paths,
            "tracks": read_tracks(scene, entry, groups, paths),
        })
    return scenes


# Kotlin output, laid out as ktlint's official style formats it, so ktlintFormat changes nothing.

def kotlin_float(value):
    if value == int(value):
        return f"{int(value)}f"
    return f"{value!r}f"


def kotlin_string(value):
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def data_lines(data, indent):
    """The path data as one string literal, or as concatenated literals that keep each line within 120 characters."""
    # The continuation lines' indent, two quotes and " +".
    width = 120 - len(indent) - 4 - 4
    pieces, current = [], ""
    for token in re.findall(r"[A-Za-z][^A-Za-z]*", data):
        if len(token) > width:
            raise GenerationError(f"a path command is longer than a line: {token[:40]!r}")
        if current and len(current) + len(token) > width:
            pieces.append(current)
            current = ""
        current += token
    pieces.append(current)
    if len(pieces) == 1:
        return [f"{indent}{kotlin_string(pieces[0])},"]
    lines = [f"{indent}{kotlin_string(pieces[0])} +"]
    lines += [f"{indent}    {kotlin_string(piece)} +" for piece in pieces[1:-1]]
    lines.append(f"{indent}    {kotlin_string(pieces[-1])},")
    return lines


def scene_lines(scene):
    pad = " " * 8
    out = [f"/** {scene['id']}, \"{scene['title']}\". */", f"private val {scene['id']}Scene by lazy {{",
           "    IllustrationScene(",
           f"{pad}id = \"{scene['id']}\",",
           f"{pad}frame = Frame({scene['width']}, {scene['height']}, mirrors = {'true' if scene['mirrors'] else 'false'}),",
           f"{pad}timing = Timing({scene['entrance']}, {scene['loop']}, loops = {scene['loops']}),",
           f"{pad}groups =",
           f"{pad}    listOf("]
    for name, x, y in scene["groups"]:
        out.append(f"{pad}        Group({kotlin_string(name)}, {kotlin_float(x)}, {kotlin_float(y)}),")
    out += [f"{pad}    ),", f"{pad}paths =", f"{pad}    listOf("]
    inner = pad + " " * 8
    for path in scene["paths"]:
        name = "null" if path["name"] is None else kotlin_string(path["name"])
        ink = (f"Ink({path['slot']}, {path['paint']}, {kotlin_float(path['stroke_width'])}, "
               f"StrokeCap.{path['cap']}, StrokeJoin.{path['join']})")
        out += [
            f"{inner}PathSpec(",
            f"{inner}    name = {name},",
            f"{inner}    group = {path['group']},",
            f"{inner}    ink = {ink},",
            f"{inner}    alpha = Alpha({kotlin_float(path['fill_alpha'])}, {kotlin_float(path['stroke_alpha'])}),",
            f"{inner}    data =",
        ]
        out += data_lines(path["data"], inner + " " * 8)
        out.append(f"{inner}),")
    out += [f"{pad}    ),", f"{pad}tracks =", f"{pad}    listOf("]
    for phase, target, scalar, values, duration, delay, easing in scene["tracks"]:
        frames = ", ".join(kotlin_float(value) for value in values)
        window = f"Window({duration}, {delay}, {easing})"
        line = f"{inner}Track({phase}, {target}, {scalar}, floatArrayOf({frames}), {window}),"
        if len(line) <= 120:
            out.append(line)
        else:
            out += [f"{inner}Track(", f"{inner}    {phase},", f"{inner}    {target},", f"{inner}    {scalar},",
                    f"{inner}    floatArrayOf({frames}),", f"{inner}    {window},", f"{inner}),"]
    out += [f"{pad}    ),", "    )", "}"]
    return out


def render(scenes):
    nested_imports = sorted(
        {"Alpha", "Frame", "Group", "Ink", "PathSpec", "Timing", "Track", "Window"}
        | {f"Slot.{value}" for value in SLOTS.values()}
        | {f"Paint.{value}" for value in PAINTS.values()}
        | {f"EasingToken.{value}" for value in EASINGS.values()}
        | {f"Phase.{value}" for value in ("Entrance", "Loop")}
        | {f"Property.{scalar}" for value in PROPERTIES.values() for scalar in value[0]}
    )
    out = [
        "// Generated by tools/illustrations/generate.py from art/illustrations. Do not edit.",
        "// Change an SVG or motion-spec.json there and run `python3 tools/illustrations/generate.py`.",
        "",
        "package dev.kyralabs.pingogram.core.ui.illustration",
        "",
        "import androidx.compose.ui.graphics.StrokeCap",
        "import androidx.compose.ui.graphics.StrokeJoin",
    ]
    out += [f"import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.{name}" for name in nested_imports]
    out += [
        "",
        "/** The illustrations of `docs/adr/0046-illustrations.md`, by their number; each built the first time it is used. */",
        "object Illustrations {",
    ]
    for scene in scenes:
        out.append(f"    /** {scene['title']}. */")
        out.append(f"    val {scene['id']}: IllustrationScene get() = {scene['id']}Scene")
        out.append("")
    out += [
        "    /** Every scene, in their numbers' order. */",
        "    internal val all: List<IllustrationScene>",
        "        get() =",
        "            listOf(",
    ]
    out += [f"                {scene['id']}," for scene in scenes]
    out += ["            )", "}"]
    for scene in scenes:
        out.append("")
        out += scene_lines(scene)
    return "\n".join(out) + "\n"


def main():
    try:
        scenes = read_scenes()
    except GenerationError as error:
        sys.exit(f"generate.py: {error}")
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(render(scenes), encoding="utf-8")
    print(f"{OUTPUT.relative_to(ROOT)}: {len(scenes)} scenes, "
          f"{sum(len(scene['paths']) for scene in scenes)} paths, "
          f"{sum(len(scene['tracks']) for scene in scenes)} tracks")


if __name__ == "__main__":
    main()
