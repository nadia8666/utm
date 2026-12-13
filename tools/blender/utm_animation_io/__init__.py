# this is ai.
# remember to zip both of these files before you install!
bl_info = {
    "name": "UTM Animation IO",
    "author": "utm",
    "version": (1, 0, 0),
    "blender": (4, 2, 0),
    "location": "3D Viewport > Sidebar > UTM",
    "description": "Import the Minecraft player rig and import or export baked UTM animations",
    "category": "Import-Export",
}

import json
import math
import re

import bmesh
import bpy
from bpy.props import BoolProperty, EnumProperty, FloatProperty, StringProperty
from bpy_extras.io_utils import ExportHelper, ImportHelper
from mathutils import Euler, Matrix, Quaternion, Vector

# minecraft model space is pixels, y down, character faces -z, parts rotate as rotationZYX(zRot, yRot, xRot)
# blender space is 1 unit per block, z up, character faces -y. one block is 16 pixels
PX = 1.0 / 16.0
PIVOT_Z = 1.501
EYE_Z = 1.62
FORMAT_VERSION = 1
IK_PROP = "utm_ik_part"
IK_ROLE_PROP = "utm_ik_role"
IK_PARTS = ("right_arm", "left_arm", "right_leg", "left_leg")
IK_BAKE_MAX_ITERATIONS = 12
IK_BAKE_POSITION_TOLERANCE = 1e-5
IK_BAKE_ROTATION_TOLERANCE = 1e-4
IK_BAKE_SCALE_TOLERANCE = 1e-4

# blender direction -> model direction. a proper rotation, so rotations convert as C @ R @ C^T
C = Matrix(((1, 0, 0), (0, 0, -1), (0, 1, 0)))
CT = C.transposed()
C4 = C.to_4x4()
CT4 = CT.to_4x4()

# pivot (model px), cube origin relative to pivot, cube size, bone head and tail offsets from the pivot
# the pivot is what the game rotates the part around, the bone itself can point either way
PARTS = {
    "head": {"pivot": (0, 0, 0), "origin": (-4, -8, -4), "size": (8, 8, 8), "bone": ((0, 0, 0), (0, -8, 0))},
    "body": {"pivot": (0, 0, 0), "origin": (-4, 0, -2), "size": (8, 12, 4), "bone": ((0, 12, 0), (0, 0, 0))},
    "right_arm": {"pivot": (-5, 2, 0), "origin": (-3, -2, -2), "size": (4, 12, 4), "bone": ((0, 0, 0), (0, 10, 0))},
    "left_arm": {"pivot": (5, 2, 0), "origin": (-1, -2, -2), "size": (4, 12, 4), "bone": ((0, 0, 0), (0, 10, 0))},
    "right_leg": {"pivot": (-1.9, 12, 0), "origin": (-2, 0, -2), "size": (4, 12, 4), "bone": ((0, 0, 0), (0, 12, 0))},
    "left_leg": {"pivot": (1.9, 12, 0), "origin": (-2, 0, -2), "size": (4, 12, 4), "bone": ((0, 0, 0), (0, 12, 0))},
}
ITEM_PIVOTS = {
    "right_item": {"pivot": (-5, 12, 0), "rest": (0, 10, 0), "bone": ((0, 0, 0), (0, 2, 0)), "parent": "right_arm"},
    "left_item": {"pivot": (5, 12, 0), "rest": (0, 10, 0), "bone": ((0, 0, 0), (0, 2, 0)), "parent": "left_arm"},
}
ALL_BONES = {**PARTS, **ITEM_PIVOTS}

PART_PROP = "utm_part"


def model_to_blender(p):
    return Vector((p[0] * PX, p[2] * PX, PIVOT_Z - p[1] * PX))


def add(a, b):
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


# rig import

def create_box(name, pivot, origin, size):
    low = add(pivot, origin)
    high = add(low, size)
    center = model_to_blender(((low[0] + high[0]) / 2, (low[1] + high[1]) / 2, (low[2] + high[2]) / 2))
    dims = Vector((size[0] * PX, size[2] * PX, size[1] * PX))

    mesh = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    bmesh.ops.scale(bm, vec=dims, verts=bm.verts)
    bmesh.ops.translate(bm, vec=center, verts=bm.verts)
    bm.to_mesh(mesh)
    bm.free()

    return bpy.data.objects.new(name, mesh)


def create_rig(context, with_meshes, with_camera):
    arm_data = bpy.data.armatures.new("UTM_Rig")
    arm_data.display_type = "OCTAHEDRAL"
    arm_obj = bpy.data.objects.new("UTM_Rig", arm_data)
    context.collection.objects.link(arm_obj)

    for obj in context.selected_objects:
        obj.select_set(False)
    context.view_layer.objects.active = arm_obj
    arm_obj.select_set(True)

    bpy.ops.object.mode_set(mode="EDIT")
    for name, part in PARTS.items():
        bone = arm_data.edit_bones.new(name)
        bone.head = model_to_blender(add(part["pivot"], part["bone"][0]))
        bone.tail = model_to_blender(add(part["pivot"], part["bone"][1]))
        bone.roll = 0.0
    for name, part in ITEM_PIVOTS.items():
        bone = arm_data.edit_bones.new(name)
        bone.head = model_to_blender(add(part["pivot"], part["bone"][0]))
        bone.tail = model_to_blender(add(part["pivot"], part["bone"][1]))
        bone.roll = 0.0
        bone.parent = arm_data.edit_bones[part["parent"]]
        bone.use_connect = False
        bone.use_deform = False
    bpy.ops.object.mode_set(mode="OBJECT")

    for name in ALL_BONES:
        arm_obj.pose.bones[name][PART_PROP] = name

    if with_meshes:
        for name, part in PARTS.items():
            box = create_box(name + "_mesh", part["pivot"], part["origin"], part["size"])
            context.collection.objects.link(box)
            box.parent = arm_obj

            group = box.vertex_groups.new(name=name)
            group.add(list(range(len(box.data.vertices))), 1.0, "REPLACE")

            modifier = box.modifiers.new("Armature", "ARMATURE")
            modifier.object = arm_obj

    if with_camera:
        cam_data = bpy.data.cameras.new("UTM_Camera")
        cam_data.sensor_fit = "VERTICAL"
        cam_data.lens_unit = "FOV"
        cam_data.angle = math.radians(90.0)
        cam_data.clip_start = 0.05

        cam_obj = bpy.data.objects.new("UTM_Camera", cam_data)
        context.collection.objects.link(cam_obj)

        cam_obj.parent = arm_obj
        cam_obj.parent_type = "BONE"
        cam_obj.parent_bone = "head"

        bone = arm_data.bones["head"]
        parent_matrix = arm_obj.matrix_world @ bone.matrix_local @ Matrix.Translation((0, bone.length, 0))
        cam_obj.matrix_parent_inverse = parent_matrix.inverted()
        # a blender camera looks down its local -z with +y up: tilt it level first, then turn it to face -y
        cam_obj.matrix_world = Matrix.Translation((0, 0, EYE_Z)) @ Matrix.Rotation(math.pi, 4, "Z") @ Matrix.Rotation(math.pi / 2, 4, "X")

        context.scene.camera = cam_obj
        context.scene.render.resolution_x = 1920
        context.scene.render.resolution_y = 1080

    arm_obj["utm_rig"] = True
    return arm_obj


class UTM_OT_import_rig(bpy.types.Operator):
    bl_idname = "utm.import_rig"
    bl_label = "Import Minecraft Rig"
    bl_description = "Create the vanilla player rig with exact pivots, item pivots, reference boxes and the first person camera"
    bl_options = {"REGISTER", "UNDO"}

    with_meshes: BoolProperty(name="Reference Boxes", default=True)
    with_camera: BoolProperty(name="Camera (FOV 90)", default=True)

    def execute(self, context):
        create_rig(context, self.with_meshes, self.with_camera)
        self.report({"INFO"}, "Created UTM rig")
        return {"FINISHED"}


# animation export

def iter_fcurves(action, slot):
    layers = getattr(action, "layers", None)
    if layers is not None:
        for layer in layers:
            for strip in layer.strips:
                if strip.type != "KEYFRAME":
                    continue
                for channelbag in strip.channelbags:
                    if slot is None or channelbag.slot_handle == slot.handle:
                        yield from channelbag.fcurves
    else:
        yield from action.fcurves


def keyframe_frames(arm_obj):
    anim = arm_obj.animation_data
    if anim is None or anim.action is None:
        return []

    frames = set()
    for fcurve in iter_fcurves(anim.action, getattr(anim, "action_slot", None)):
        for point in fcurve.keyframe_points:
            frames.add(round(point.co.x, 4))
    return sorted(frames)


def find_part_bones(arm_obj):
    found = {}
    for pose_bone in arm_obj.pose.bones:
        part = pose_bone.get(PART_PROP) or (pose_bone.name if pose_bone.name in ALL_BONES else None)
        if part in ALL_BONES:
            found[part] = pose_bone
    return found


def near(a, b, eps=1e-4):
    return all(abs(x - y) <= eps for x, y in zip(a, b))


def bake(context, arm_obj, frames, fps, start):
    scene = context.scene
    original_frame = scene.frame_current
    original_subframe = scene.frame_subframe
    bones = find_part_bones(arm_obj)

    samples = {part: {"position": [], "rotation": [], "scale": []} for part in bones}
    previous_rotation = {}

    try:
        for frame in frames:
            whole = math.floor(frame)
            scene.frame_set(whole, subframe=frame - whole)
            graph = context.evaluated_depsgraph_get()
            evaluated = arm_obj.evaluated_get(graph)
            time = (frame - start) / fps

            for part, pose_bone in bones.items():
                posed = evaluated.pose.bones[pose_bone.name].matrix
                if part in ITEM_PIVOTS:
                    parent = pose_bone.parent
                    if parent is None or parent.name != ITEM_PIVOTS[part]["parent"]:
                        continue
                    parent_pose = evaluated.pose.bones[parent.name].matrix
                    parent_axes = parent.bone.matrix_local.copy()
                    parent_axes.translation = Vector((0, 0, 0))
                    delta = C4 @ parent_axes @ (parent_pose.inverted() @ posed) @ parent_axes.inverted() @ CT4
                    move, model_rotation, scale = delta.decompose()
                    scale_values = (scale.x, scale.y, scale.z)
                else:
                    rest = pose_bone.bone.matrix_local
                    delta = posed @ rest.inverted()
                    pivot = model_to_blender(PARTS[part]["pivot"])
                    move = C @ (delta @ pivot - pivot)
                    _, rotation, scale = delta.decompose()
                    model_rotation = (C @ rotation.to_matrix() @ CT).to_quaternion()
                    scale_values = (scale.x, scale.z, scale.y)

                move *= 16.0
                model_rotation.normalize()
                quaternion = (model_rotation.x, model_rotation.y, model_rotation.z, model_rotation.w)
                previous = previous_rotation.get(part)
                if previous is not None and quaternion_dot(quaternion, previous) < 0:
                    quaternion = tuple(-component for component in quaternion)
                previous_rotation[part] = quaternion

                samples[part]["position"].append((time, (move.x, move.y, move.z)))
                samples[part]["rotation"].append((time, quaternion))
                samples[part]["scale"].append((time, scale_values))
    finally:
        scene.frame_set(original_frame, subframe=original_subframe)

    return samples


def reduce_keys(keys, tolerance):
    # ramer-douglas-peucker over (time, value): drops keys that linear playback reproduces within the tolerance
    if len(keys) <= 2 or tolerance <= 0:
        return keys

    keep = [False] * len(keys)
    keep[0] = keep[-1] = True
    stack = [(0, len(keys) - 1)]

    while stack:
        a, b = stack.pop()
        t0, v0 = keys[a]
        t1, v1 = keys[b]
        worst, worst_index = -1.0, -1

        for i in range(a + 1, b):
            t, v = keys[i]
            alpha = (t - t0) / (t1 - t0) if t1 > t0 else 0.0
            error = max(abs(v[k] - (v0[k] + (v1[k] - v0[k]) * alpha)) for k in range(3))
            if error > worst:
                worst, worst_index = error, i

        if worst > tolerance:
            keep[worst_index] = True
            stack.append((a, worst_index))
            stack.append((worst_index, b))

    return [key for key, flag in zip(keys, keep) if flag]


def channel_json(keys, identity, tolerance):
    if all(near(value, keys[0][1]) for _, value in keys) and near(keys[0][1], identity):
        return None

    keys = reduce_keys(keys, tolerance)
    return [{"time": round(time, 5), "value": [round(v, 5) for v in value], "easing": "linear"} for time, value in keys]


def quaternion_dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def quaternion_normalize(value):
    length = math.sqrt(quaternion_dot(value, value))
    if not math.isfinite(length) or length <= 1e-8:
        raise ValueError("A rotation quaternion has zero or invalid length")
    return tuple(component / length for component in value)


def quaternion_slerp(a, b, alpha):
    a = quaternion_normalize(a)
    b = quaternion_normalize(b)
    dot = quaternion_dot(a, b)
    if dot < 0:
        b = tuple(-component for component in b)
        dot = -dot
    dot = max(-1.0, min(1.0, dot))
    if dot > 0.9995:
        return quaternion_normalize(tuple(x + (y - x) * alpha for x, y in zip(a, b)))
    angle = math.acos(dot)
    inverse_sine = 1 / math.sin(angle)
    a_weight = math.sin((1 - alpha) * angle) * inverse_sine
    b_weight = math.sin(alpha * angle) * inverse_sine
    return quaternion_normalize(tuple(x * a_weight + y * b_weight for x, y in zip(a, b)))


def quaternion_angle(a, b):
    dot = max(0.0, min(1.0, abs(quaternion_dot(quaternion_normalize(a), quaternion_normalize(b)))))
    return math.degrees(2 * math.acos(dot))


def reduce_quaternion_keys(keys, tolerance):
    if len(keys) <= 2 or tolerance <= 0:
        return keys

    keep = [False] * len(keys)
    keep[0] = keep[-1] = True
    stack = [(0, len(keys) - 1)]

    while stack:
        a, b = stack.pop()
        t0, q0 = keys[a]
        t1, q1 = keys[b]
        worst, worst_index = -1.0, -1
        for i in range(a + 1, b):
            time, actual = keys[i]
            alpha = (time - t0) / (t1 - t0) if t1 > t0 else 0.0
            error = quaternion_angle(actual, quaternion_slerp(q0, q1, alpha))
            if error > worst:
                worst, worst_index = error, i
        if worst > tolerance:
            keep[worst_index] = True
            stack.append((a, worst_index))
            stack.append((worst_index, b))

    return [key for key, flag in zip(keys, keep) if flag]


def quaternion_channel_json(keys, tolerance):
    identity = (0.0, 0.0, 0.0, 1.0)
    if all(quaternion_angle(value, identity) < 1e-6 for _, value in keys):
        return None

    keys = reduce_quaternion_keys(keys, tolerance)
    return [
        {"time": round(time, 5), "value": [round(v, 9) for v in value], "easing": "linear"}
        for time, value in keys
    ]


class UTM_OT_export_keyframes(bpy.types.Operator, ExportHelper):
    bl_idname = "utm.export_keyframes"
    bl_label = "Export UTM Keyframes"
    bl_description = "Bake the active armature's final evaluated pose on every frame into utm keyframe data"
    filename_ext = ".json"

    range_mode: EnumProperty(
        name="Frame Range",
        items=(
            ("SCENE", "Scene Range", "Bake the scene's start to end frame"),
            ("ACTION", "Action Range", "Bake the active action's frame range"),
        ),
        default="SCENE",
    )
    step: FloatProperty(
        name="Sample Step",
        description="Frames between samples, 1 bakes every frame",
        default=1.0,
        min=0.05,
    )
    reduce: BoolProperty(
        name="Reduce Keys",
        description="Drop samples that linear playback reproduces within the tolerance, keeps files small",
        default=True,
    )
    tolerance: FloatProperty(
        name="Tolerance",
        description="Largest allowed error, in pixels for position and degrees for rotation",
        default=0.005,
        min=0.0,
    )

    @classmethod
    def poll(cls, context):
        obj = context.active_object
        return obj is not None and obj.type == "ARMATURE"

    def execute(self, context):
        arm_obj = context.active_object
        scene = context.scene
        fps = scene.render.fps / scene.render.fps_base

        part_bones = find_part_bones(arm_obj)
        if not part_bones:
            self.report({"ERROR"}, "No bones are named or tagged (custom property '%s') as minecraft parts" % PART_PROP)
            return {"CANCELLED"}
        invalid_pivots = [
            part
            for part, definition in ITEM_PIVOTS.items()
            if part in part_bones and (
                part_bones[part].parent is None
                or part_bones[part].parent.name != definition["parent"]
            )
        ]
        if invalid_pivots:
            self.report({"ERROR"}, "Item pivot bones must be parented to their matching arm: %s" % ", ".join(invalid_pivots))
            return {"CANCELLED"}

        start, end = float(scene.frame_start), float(scene.frame_end)
        if self.range_mode == "ACTION":
            anim = arm_obj.animation_data
            if anim is None or anim.action is None:
                self.report({"ERROR"}, "The armature has no active action to take a range from")
                return {"CANCELLED"}
            start, end = float(anim.action.frame_range[0]), float(anim.action.frame_range[1])

        if end <= start:
            self.report({"ERROR"}, "The frame range is empty")
            return {"CANCELLED"}

        # every evaluated frame, so per axis interpolation, parent switches, constraints and IK are all included
        frames = []
        frame = start
        while frame < end - 1e-6:
            frames.append(round(frame, 4))
            frame += self.step
        frames.append(end)

        samples = bake(context, arm_obj, frames, fps, start)
        tolerance = self.tolerance if self.reduce else 0.0

        bones = {}
        for part, channels in samples.items():
            entry = {}
            for channel, identity in (("position", (0, 0, 0)), ("rotation", (0, 0, 0)), ("scale", (1, 1, 1))):
                if channel == "rotation":
                    keys = quaternion_channel_json(channels[channel], tolerance)
                else:
                    keys = channel_json(channels[channel], identity, tolerance)
                if keys is not None:
                    entry[channel] = keys
            if entry:
                bones[part] = entry

        data = {
            "format_version": FORMAT_VERSION,
            "length": round((end - start) / fps, 5),
            "bones": bones,
            "markers": [
                {"time": round((marker.frame - start) / fps, 5), "name": marker.name}
                for marker in scene.timeline_markers
                if start <= marker.frame <= end
            ],
        }

        with open(self.filepath, "w", encoding="utf-8") as handle:
            json.dump(data, handle, indent=2)

        self.report({"INFO"}, "Baked %d frames over %.2fs" % (len(frames), data["length"]))
        return {"FINISHED"}


def easing_value(name, alpha):
    easing = (name or "linear").lower().replace("_", "")
    if easing in ("step", "constant"):
        return 0.0
    if easing in ("easein",):
        return alpha ** 3
    if easing in ("easeout",):
        return 1 - (1 - alpha) ** 3
    if easing in ("easeinout", "smooth"):
        return alpha * alpha * (3 - 2 * alpha)
    return alpha


def sample_channel(keys, time, rotation=False):
    if not keys:
        return None
    if time <= keys[0]["time"]:
        return keys[0]["value"]
    if time >= keys[-1]["time"]:
        return keys[-1]["value"]

    for index in range(len(keys) - 1):
        start, end = keys[index], keys[index + 1]
        if start["time"] <= time <= end["time"]:
            span = end["time"] - start["time"]
            alpha = (time - start["time"]) / span if span > 0 else 0.0
            alpha = easing_value(start.get("easing"), alpha)
            if rotation and len(start["value"]) == 4:
                return quaternion_slerp(start["value"], end["value"], alpha)
            return [
                a + (b - a) * alpha
                for a, b in zip(start["value"], end["value"])
            ]
    return keys[-1]["value"]


def validate_animation(data):
    if not isinstance(data, dict):
        raise ValueError("JSON root must be an object")
    if data.get("format_version") != FORMAT_VERSION:
        raise ValueError("Unsupported UTM animation format version")
    length = data.get("length")
    if not isinstance(length, (int, float)) or not math.isfinite(length) or length <= 0:
        raise ValueError("Animation length must be a positive finite number")
    bones = data.get("bones")
    if not isinstance(bones, dict):
        raise ValueError("Animation must contain a bones object")

    for part, channels in bones.items():
        if part not in ALL_BONES:
            raise ValueError("Unknown UTM bone: %s" % part)
        if not isinstance(channels, dict):
            raise ValueError("Channels for %s must be an object" % part)
        for channel, component_count in (("position", 3), ("scale", 3)):
            validate_channel(part, channel, channels.get(channel), component_count)
        rotation = channels.get("rotation")
        if rotation is not None:
            if not isinstance(rotation, list) or not rotation:
                raise ValueError("Rotation channel for %s must be a non-empty array" % part)
            count = len(rotation[0].get("value", [])) if isinstance(rotation[0], dict) else 0
            if count not in (3, 4):
                raise ValueError("Rotation for %s must use 3 Euler values or 4 XYZW values" % part)
            validate_channel(part, "rotation", rotation, count)
            if count == 4 and any(sum(component * component for component in row["value"]) <= 1e-16 for row in rotation):
                raise ValueError("Rotation quaternion for %s has zero length" % part)

    markers = data.get("markers", [])
    if not isinstance(markers, list):
        raise ValueError("Markers must be an array")
    for marker in markers:
        if not isinstance(marker, dict) or not isinstance(marker.get("name"), str):
            raise ValueError("Each marker must contain a name")
        time = marker.get("time")
        if not isinstance(time, (int, float)) or not math.isfinite(time):
            raise ValueError("Each marker must contain a finite time")
    return float(length)


def validate_channel(part, name, keys, component_count):
    if keys is None:
        return
    if not isinstance(keys, list) or not keys:
        raise ValueError("%s channel for %s must be a non-empty array" % (name, part))
    previous_time = -math.inf
    for row in keys:
        if not isinstance(row, dict):
            raise ValueError("Invalid key in %s channel for %s" % (name, part))
        time = row.get("time")
        value = row.get("value")
        if not isinstance(time, (int, float)) or not math.isfinite(time) or time < 0:
            raise ValueError("Invalid key time in %s channel for %s" % (name, part))
        if time <= previous_time:
            raise ValueError("Key times in %s channel for %s must increase" % (name, part))
        if not isinstance(value, list) or len(value) != component_count:
            raise ValueError("Invalid key value in %s channel for %s" % (name, part))
        if any(not isinstance(component, (int, float)) or not math.isfinite(component) for component in value):
            raise ValueError("Non-finite value in %s channel for %s" % (name, part))
        previous_time = time


def resolve_ik_part(pose_bone, part_bones):
    name_matches = [
        part for part in IK_PARTS
        if pose_bone.name == part or pose_bone.name.startswith(part + "_")
    ]
    if len(name_matches) == 1:
        return name_matches[0]

    related_parts = set()
    for candidate, part_bone in part_bones.items():
        bone = part_bone
        while bone is not None:
            if bone == pose_bone:
                related_parts.add(candidate)
                break
            bone = bone.parent
        bone = pose_bone
        while bone is not None:
            if bone == part_bone:
                related_parts.add(candidate)
                break
            bone = bone.parent
    return next(iter(related_parts)) if len(related_parts) == 1 else None


def find_ik_control_bones(arm_obj, part_bones):
    controls = {}
    constraints_by_part = {}
    drivers_by_part = {}

    def add_control(part, pose_bone, role):
        if pose_bone is None:
            return
        part_controls = controls.setdefault(part, {"foot": [], "hip": [], "pole": [], "other": []})
        for existing_role, role_controls in part_controls.items():
            for existing in role_controls:
                if existing.name == pose_bone.name:
                    if existing_role == "other" and role != "other":
                        role_controls.remove(existing)
                        break
                    return
        part_controls[role].append(pose_bone)

    for pose_bone in arm_obj.pose.bones:
        part = pose_bone.get(IK_PROP)
        if part in IK_PARTS:
            role = pose_bone.get(IK_ROLE_PROP)
            add_control(part, pose_bone, role if role in ("foot", "hip", "pole") else "other")

    for pose_bone in arm_obj.pose.bones:
        for constraint in pose_bone.constraints:
            if constraint.type != "IK" or constraint.target != arm_obj:
                continue

            part = resolve_ik_part(pose_bone, part_bones)
            if part is None:
                continue

            add_control(part, arm_obj.pose.bones.get(constraint.subtarget), "foot")
            add_control(part, arm_obj.pose.bones.get(constraint.pole_subtarget), "pole")
            root_bone = pose_bone
            for _ in range(max(0, constraint.chain_count - 1)):
                if root_bone.parent is None:
                    break
                root_bone = root_bone.parent
            add_control(part, root_bone, "hip")
            part_constraints = constraints_by_part.setdefault(part, [])
            if all(existing != constraint for _, existing in part_constraints):
                part_constraints.append((pose_bone, constraint))

    for pose_bone in arm_obj.pose.bones:
        part = resolve_ik_part(pose_bone, part_bones)
        if part not in constraints_by_part:
            continue
        for constraint in pose_bone.constraints:
            if constraint.type != "CHILD_OF" or constraint.target != arm_obj:
                continue
            part_constraints = constraints_by_part[part]
            if all(existing != constraint for _, existing in part_constraints):
                part_constraints.append((pose_bone, constraint))

    if arm_obj.animation_data is not None:
        drivers = {curve.data_path: curve for curve in arm_obj.animation_data.drivers}
        for part, constraints in constraints_by_part.items():
            for pose_bone, constraint in constraints:
                driver = drivers.get(constraint.path_from_id("influence"))
                if driver is not None:
                    drivers_by_part.setdefault(part, []).append((pose_bone, constraint, driver))

    return controls, constraints_by_part, drivers_by_part


def driver_transform_sources(arm_obj, driver):
    sources = []
    for variable in driver.driver.variables:
        if variable.type != "TRANSFORMS":
            continue
        for target in variable.targets:
            if target.id != arm_obj or not target.bone_target:
                continue
            pose_bone = arm_obj.pose.bones.get(target.bone_target)
            transform = target.transform_type
            axis = transform[-1].lower() if transform.startswith("LOC_") else None
            sources.append((pose_bone, axis, variable.name))
    return sources


def driver_input_for_full_influence(expression, variable):
    compact = re.sub(r"\s+", "", expression)
    name = re.escape(variable)
    if compact in (variable, "round(%s)" % variable):
        return 1.0
    match = re.fullmatch(r"round\(%s\*([0-9]+(?:\.[0-9]+)?)\)" % name, compact)
    if match is None:
        match = re.fullmatch(r"%s\*([0-9]+(?:\.[0-9]+)?)" % name, compact)
    if match is None:
        raise ValueError(
            "Unsupported IK switch driver expression '%s'; expected var or round(var * factor)"
            % expression
        )
    factor = float(match.group(1))
    if factor <= 0:
        raise ValueError("IK switch driver factor must be positive")
    return 1.0 / factor


def ik_switch_assignments(arm_obj, mode, controls, constraints_by_part, drivers_by_part):
    drivers = {
        constraint.path_from_id("influence"): driver
        for entries in drivers_by_part.values()
        for _, constraint, driver in entries
    }
    assignments = {}
    static_constraints = []
    for part, constraints in constraints_by_part.items():
        part_controls = controls.get(part, {})
        has_controls = bool(part_controls.get("foot")) and bool(part_controls.get("hip"))
        has_ik_constraint = any(constraint.type == "IK" for _, constraint in constraints)
        for pose_bone, constraint in constraints:
            if constraint.type == "IK":
                enable = mode == "IK" and has_controls and has_ik_constraint
            elif constraint.type == "CHILD_OF":
                enable = mode == "IK" and has_controls and has_ik_constraint
            else:
                continue
            driver = drivers.get(constraint.path_from_id("influence"))
            if driver is None:
                static_constraints.append((constraint, 1.0 if enable else 0.0))
                continue

            if mode != "IK" and constraint.type != "IK":
                continue
            sources = driver_transform_sources(arm_obj, driver)
            if not sources:
                raise ValueError(
                    "Cannot map the driver for %s on %s to a pose-bone location control"
                    % (constraint.name, pose_bone.name)
                )
            for switch_bone, axis, variable in sources:
                if switch_bone is None or axis not in ("x", "y", "z"):
                    raise ValueError("IK switch drivers must target a pose-bone LOC_X, LOC_Y, or LOC_Z transform")
                value = driver_input_for_full_influence(driver.driver.expression, variable) if enable else 0.0
                key = (switch_bone.name, axis)
                existing = assignments.get(key)
                if existing is not None and abs(existing[1] - value) > 1e-8:
                    raise ValueError("Conflicting IK switch values for %s.%s" % key)
                assignments[key] = (switch_bone, value)
    return assignments, static_constraints


def sample_times(length, fps):
    frames = []
    full_frames = int(math.floor(length * fps + 1e-8))
    for index in range(full_frames + 1):
        frames.append((index / fps, index))
    if length * fps - full_frames > 1e-6:
        frames.append((length, length * fps))
    return frames


def pose_delta(part, bone, channels, time):
    position = sample_channel(channels.get("position"), time) or (0.0, 0.0, 0.0)
    rotation_values = sample_channel(channels.get("rotation"), time, rotation=True)
    scale_values = sample_channel(channels.get("scale"), time) or (1.0, 1.0, 1.0)

    if rotation_values is None:
        rotation_model = Quaternion()
    elif len(rotation_values) == 4:
        x, y, z, w = quaternion_normalize(rotation_values)
        rotation_model = Quaternion((w, x, y, z))
    else:
        rotation_model = Euler(tuple(math.radians(value) for value in rotation_values), "ZYX").to_quaternion()

    rotation_blender = (CT @ rotation_model.to_matrix() @ C).to_quaternion()
    rotation_blender.normalize()
    scale_blender = Vector((scale_values[0], scale_values[2], scale_values[1]))
    move_blender = (CT @ Vector(position)) * PX
    pivot = model_to_blender(ALL_BONES[part]["pivot"])

    rotation_scale = Matrix.LocRotScale(Vector((0, 0, 0)), rotation_blender, scale_blender)
    translation = move_blender - (rotation_scale @ pivot - pivot)
    delta = Matrix.LocRotScale(translation, rotation_blender, scale_blender)
    return delta @ bone.bone.matrix_local


def pose_item_pivot(part, parent_bone, bone, channels, time):
    if not any(channels.get(key) for key in ("position", "rotation", "scale")):
        return parent_bone.bone.matrix_local.inverted() @ bone.bone.matrix_local

    position = sample_channel(channels.get("position"), time) or ITEM_PIVOTS[part]["rest"]
    rotation_values = sample_channel(channels.get("rotation"), time, rotation=True)
    scale_values = sample_channel(channels.get("scale"), time) or (1.0, 1.0, 1.0)

    if rotation_values is None:
        rotation_model = Quaternion()
    elif len(rotation_values) == 4:
        x, y, z, w = quaternion_normalize(rotation_values)
        rotation_model = Quaternion((w, x, y, z))
    else:
        rotation_model = Euler(tuple(math.radians(value) for value in rotation_values), "ZYX").to_quaternion()

    rotation_blender = (CT @ rotation_model.to_matrix() @ C).to_quaternion()
    rotation_blender.normalize()
    scale_blender = Vector((scale_values[0], scale_values[2], scale_values[1]))
    move_blender = (CT @ Vector(position)) * PX
    pose_model = Matrix.LocRotScale(move_blender, rotation_blender, scale_blender)
    parent_axes = parent_bone.bone.matrix_local.copy()
    parent_axes.translation = Vector((0, 0, 0))
    return parent_axes.inverted() @ pose_model @ parent_axes


def pose_bone_depth(pose_bone):
    depth = 0
    parent = pose_bone.parent
    while parent is not None:
        depth += 1
        parent = parent.parent
    return depth


def set_pose_matrices(context, matrices):
    ordered = sorted(matrices, key=lambda item: pose_bone_depth(item[0]))
    depth = None
    for pose_bone, matrix in ordered:
        current_depth = pose_bone_depth(pose_bone)
        if depth is not None and current_depth != depth:
            context.view_layer.update()
        pose_bone.rotation_mode = "QUATERNION"
        pose_bone.matrix = matrix
        depth = current_depth
    context.view_layer.update()


def correct_pose_bone_positions(context, targets):
    for pose_bone, target in sorted(targets, key=lambda item: pose_bone_depth(item[0])):
        if pose_bone.parent is None:
            basis_to_armature = pose_bone.bone.matrix_local.to_3x3()
        else:
            basis_to_armature = (
                pose_bone.parent.matrix.to_3x3()
                @ pose_bone.parent.bone.matrix_local.to_3x3().inverted()
                @ pose_bone.bone.matrix_local.to_3x3()
            )
        offset = basis_to_armature.inverted() @ (target - pose_bone.matrix.translation)
        pose_bone.location += offset
        context.view_layer.update()


def set_pose_bone_global_matrix(arm_obj, pose_bone, matrix):
    world_matrix = arm_obj.matrix_world @ matrix
    child_of_constraints = [
        constraint
        for constraint in pose_bone.constraints
        if constraint.type == "CHILD_OF" and not constraint.mute and constraint.influence > 1e-6
    ]
    if len(child_of_constraints) > 1:
        raise ValueError(
            "IK control %s has multiple active Child Of constraints; its global matrix cannot be baked unambiguously"
            % pose_bone.name
        )
    if child_of_constraints:
        constraint = child_of_constraints[0]
        if constraint.influence < 1.0 - 1e-6:
            raise ValueError(
                "IK control %s has a partially active Child Of constraint"
                % pose_bone.name
            )
        target_matrix = constraint.target.matrix_world.copy()
        if constraint.subtarget:
            target_pose = getattr(constraint.target, "pose", None)
            target_bone = target_pose.bones.get(constraint.subtarget) if target_pose else None
            if target_bone is None:
                raise ValueError(
                    "Child Of target bone %s for %s is missing"
                    % (constraint.subtarget, pose_bone.name)
                )
            target_matrix @= target_bone.matrix
        try:
            world_matrix = constraint.inverse_matrix.inverted() @ target_matrix.inverted() @ world_matrix
        except ValueError as error:
            raise ValueError(
                "Child Of constraint on %s has a singular inverse matrix" % pose_bone.name
            ) from error

    pose_matrix = arm_obj.matrix_world.inverted() @ world_matrix
    if pose_bone.parent is None:
        basis_to_armature = pose_bone.bone.matrix_local
    else:
        basis_to_armature = (
            pose_bone.parent.matrix
            @ pose_bone.parent.bone.matrix_local.inverted()
            @ pose_bone.bone.matrix_local
        )
    pose_bone.matrix_basis = basis_to_armature.inverted() @ pose_matrix


def fit_ik_controls_to_pose(context, arm_obj, part_bone, desired, controls):
    foot_controls = controls.get("foot", [])
    hip_controls = controls.get("hip", [])
    if not foot_controls or not hip_controls:
        raise ValueError("IK baking for %s requires both a foot target and a hip control" % part_bone.name)

    desired_head = desired.translation.copy()
    desired_tail = desired @ Vector((0, part_bone.bone.length, 0))
    foot_matrices = []
    for control in foot_controls:
        matrix = desired.copy()
        matrix.translation = desired_tail
        foot_matrices.append((control, matrix))
    hip_matrices = []
    for control in hip_controls:
        matrix = control.bone.matrix_local.copy()
        matrix.translation = desired_head
        hip_matrices.append((control, matrix))

    def apply_controls():
        for control, matrix in foot_matrices:
            set_pose_bone_global_matrix(arm_obj, control, matrix)
        for control, matrix in hip_matrices:
            set_pose_bone_global_matrix(arm_obj, control, matrix)
        context.view_layer.update()

    def pose_error():
        actual = part_bone.matrix
        actual_tail = actual @ Vector((0, part_bone.bone.length, 0))
        head_error = desired_head - actual.translation
        tail_error = desired_tail - actual_tail
        rotation_error = actual.to_quaternion().rotation_difference(desired.to_quaternion()).angle
        actual_scale = actual.to_scale()
        desired_scale = desired.to_scale()
        scale_error = max(abs(actual_scale[index] - desired_scale[index]) for index in range(3))
        return head_error, tail_error, rotation_error, scale_error

    for _ in range(IK_BAKE_MAX_ITERATIONS):
        apply_controls()
        head_error, tail_error, rotation_error, scale_error = pose_error()
        if (
            head_error.length <= IK_BAKE_POSITION_TOLERANCE
            and tail_error.length <= IK_BAKE_POSITION_TOLERANCE
            and rotation_error <= IK_BAKE_ROTATION_TOLERANCE
            and scale_error <= IK_BAKE_SCALE_TOLERANCE
        ):
            return
        # Correct the controls against the evaluated deform bone, including its rest offsets.
        for _, matrix in hip_matrices:
            matrix.translation += head_error
        for _, matrix in foot_matrices:
            matrix.translation += tail_error

    apply_controls()
    head_error, tail_error, rotation_error, scale_error = pose_error()
    if (
        head_error.length > IK_BAKE_POSITION_TOLERANCE
        or tail_error.length > IK_BAKE_POSITION_TOLERANCE
        or rotation_error > IK_BAKE_ROTATION_TOLERANCE
        or scale_error > IK_BAKE_SCALE_TOLERANCE
    ):
        raise ValueError(
            "IK bake for %s could not match the FK pose (head %.6f, tail %.6f, rotation %.4f degrees)"
            % (
                part_bone.name,
                head_error.length,
                tail_error.length,
                math.degrees(rotation_error),
            )
        )


def reset_pose_bones(pose_bones):
    for pose_bone in pose_bones:
        pose_bone.rotation_mode = "QUATERNION"
        pose_bone.location = (0, 0, 0)
        pose_bone.rotation_quaternion = (1, 0, 0, 0)
        pose_bone.scale = (1, 1, 1)


def capture_pose_bones(pose_bones):
    return {
        pose_bone.name: (
            tuple(pose_bone.location),
            tuple(pose_bone.rotation_quaternion),
            tuple(pose_bone.scale),
        )
        for pose_bone in pose_bones
    }


def key_pose_bones(pose_bones, frame, values, excluded_names=()):
    excluded_names = set(excluded_names)
    for pose_bone in pose_bones:
        if pose_bone.name in excluded_names:
            continue
        location, rotation, scale = values[pose_bone.name]
        pose_bone.rotation_mode = "QUATERNION"
        pose_bone.location = location
        pose_bone.rotation_quaternion = rotation
        pose_bone.scale = scale
        for channel in ("location", "rotation_quaternion", "scale"):
            pose_bone.keyframe_insert(data_path=channel, frame=frame, group=pose_bone.name)


def clear_action_keys(action, slot, paths, start, end):
    for curve in iter_fcurves(action, slot):
        if curve.data_path not in paths:
            continue
        points = curve.keyframe_points
        for index in range(len(points) - 1, -1, -1):
            if start <= points[index].co.x <= end:
                points.remove(points[index], fast=True)
        curve.update()


def fit_cubic_segment(samples, start, end, first, last):
    dimension = len(first)
    sum_aa = sum_ab = sum_bb = 0.0
    sum_ay = [0.0] * dimension
    sum_by = [0.0] * dimension
    duration = end - start

    for time, values in samples:
        u = (time - start) / duration
        if u <= 0.0 or u >= 1.0:
            continue
        one_minus_u = 1.0 - u
        a = 3.0 * one_minus_u * one_minus_u * u
        b = 3.0 * one_minus_u * u * u
        base_start = one_minus_u * one_minus_u * one_minus_u
        base_end = u * u * u
        sum_aa += a * a
        sum_ab += a * b
        sum_bb += b * b
        for component in range(dimension):
            residual = values[component] - base_start * first[component] - base_end * last[component]
            sum_ay[component] += a * residual
            sum_by[component] += b * residual

    determinant = sum_aa * sum_bb - sum_ab * sum_ab
    if determinant <= 1e-15:
        return (
            tuple((2.0 * first[i] + last[i]) / 3.0 for i in range(dimension)),
            tuple((first[i] + 2.0 * last[i]) / 3.0 for i in range(dimension)),
        )

    handle_1 = []
    handle_2 = []
    for component in range(dimension):
        handle_1.append((sum_ay[component] * sum_bb - sum_by[component] * sum_ab) / determinant)
        handle_2.append((sum_by[component] * sum_aa - sum_ay[component] * sum_ab) / determinant)
    return tuple(handle_1), tuple(handle_2)


def cubic_bezier_value(first, handle_1, handle_2, last, u):
    one_minus_u = 1.0 - u
    return (
        one_minus_u * one_minus_u * one_minus_u * first
        + 3.0 * one_minus_u * one_minus_u * u * handle_1
        + 3.0 * one_minus_u * u * u * handle_2
        + u * u * u * last
    )


def quaternion_angle_between(first, second):
    first_length = math.sqrt(sum(component * component for component in first))
    second_length = math.sqrt(sum(component * component for component in second))
    if first_length <= 1e-12 or second_length <= 1e-12:
        return math.pi
    dot = abs(sum(a * b for a, b in zip(first, second)) / (first_length * second_length))
    return 2.0 * math.acos(min(1.0, dot))


def segment_pose_error(samples, start, end, first, last, handles, channel, bone_length):
    handle_1, handle_2 = handles
    worst_error = 0.0
    worst_time = (start + end) / 2.0
    duration = end - start
    scale = max(bone_length, 1e-3)

    for time, values in samples:
        u = (time - start) / duration
        predicted = tuple(
            cubic_bezier_value(first[i], handle_1[i], handle_2[i], last[i], u)
            for i in range(len(first))
        )
        if channel == "rotation_quaternion":
            error = quaternion_angle_between(values, predicted) * scale
        else:
            error = math.sqrt(sum((a - b) ** 2 for a, b in zip(values, predicted)))
            if channel == "scale":
                error *= scale
        if error > worst_error:
            worst_error = error
            worst_time = time
    return worst_error, worst_time


def reduce_curve_group(curves, channel, bone_length, start, end, tolerance):
    dimension = {"location": 3, "rotation_quaternion": 4, "scale": 3}[channel]
    curve_by_index = {curve.array_index: curve for curve in curves}
    if len(curve_by_index) != dimension or set(curve_by_index) != set(range(dimension)):
        return 0

    key_times = sorted({
        point.co.x
        for curve in curves
        for point in curve.keyframe_points
        if start <= point.co.x <= end
    })
    if len(key_times) <= 2:
        return 0

    sample_times = set(key_times)
    for first_time, last_time in zip(key_times, key_times[1:]):
        duration = last_time - first_time
        for fraction in (0.25, 0.5, 0.75):
            sample_times.add(first_time + duration * fraction)
    samples = [
        (time, tuple(curve_by_index[index].evaluate(time) for index in range(dimension)))
        for time in sorted(sample_times)
    ]

    segment_cache = {}

    def fit(start_index, end_index):
        key = (start_index, end_index)
        if key in segment_cache:
            return segment_cache[key]
        start_time = key_times[start_index]
        end_time = key_times[end_index]
        interval_samples = [
            (time, values)
            for time, values in samples
            if start_time <= time <= end_time
        ]
        first = interval_samples[0][1]
        last = interval_samples[-1][1]
        handles = fit_cubic_segment(interval_samples, start_time, end_time, first, last)
        error, worst_time = segment_pose_error(
            interval_samples,
            start_time,
            end_time,
            first,
            last,
            handles,
            channel,
            bone_length,
        )
        segment_cache[key] = (handles, error, worst_time)
        return segment_cache[key]

    segments = []

    def split_segment(start_index, end_index):
        handles, error, worst_time = fit(start_index, end_index)
        if error <= tolerance:
            segments.append((start_index, end_index, handles))
            return
        if end_index == start_index + 1:
            segments.append((start_index, end_index, None))
            return
        split_index = min(
            range(start_index + 1, end_index),
            key=lambda index: abs(key_times[index] - worst_time),
        )
        split_segment(start_index, split_index)
        split_segment(split_index, end_index)

    split_segment(0, len(key_times) - 1)

    index = 0
    while index < len(segments) - 1:
        merged_start = segments[index][0]
        merged_end = segments[index + 1][1]
        handles, error, _ = fit(merged_start, merged_end)
        if error <= tolerance:
            segments[index:index + 2] = [(merged_start, merged_end, handles)]
        else:
            index += 1

    retained_indices = {segments[0][0], segments[-1][1]}
    for segment_start, segment_end, _ in segments:
        retained_indices.add(segment_start)
        retained_indices.add(segment_end)
    retained_times = [key_times[index] for index in sorted(retained_indices)]
    before_count = sum(
        1
        for curve in curves
        for point in curve.keyframe_points
        if start <= point.co.x <= end
    )

    for curve in curves:
        for point in reversed(list(curve.keyframe_points)):
            if start <= point.co.x <= end and all(abs(point.co.x - time) > 1e-5 for time in retained_times):
                curve.keyframe_points.remove(point, fast=True)

    def find_point(curve, time):
        return min(curve.keyframe_points, key=lambda point: abs(point.co.x - time))

    for segment_start, segment_end, handles in segments:
        first_time = key_times[segment_start]
        last_time = key_times[segment_end]
        for curve in curves:
            component = curve.array_index
            first_point = find_point(curve, first_time)
            last_point = find_point(curve, last_time)
            if handles is None:
                first_point.interpolation = "LINEAR"
                continue
            first_point.interpolation = "BEZIER"
            first_point.handle_right_type = "FREE"
            last_point.handle_left_type = "FREE"
            first_point.handle_right = (
                first_time + (last_time - first_time) / 3.0,
                handles[0][component],
            )
            last_point.handle_left = (
                first_time + 2.0 * (last_time - first_time) / 3.0,
                handles[1][component],
            )

    for curve in curves:
        curve.update()
    after_count = sum(
        1
        for curve in curves
        for point in curve.keyframe_points
        if start <= point.co.x <= end
    )
    return before_count - after_count


def reduce_action_keyframes(action, slot, pose_bones, start, end, tolerance):
    paths = {}
    for pose_bone in pose_bones:
        for channel in ("location", "rotation_quaternion", "scale"):
            paths[pose_bone.path_from_id(channel)] = (channel, pose_bone.bone.length)

    curves_by_path = {}
    for curve in iter_fcurves(action, slot):
        if curve.data_path in paths:
            curves_by_path.setdefault(curve.data_path, []).append(curve)

    removed = 0
    for path, curves in curves_by_path.items():
        channel, bone_length = paths[path]
        removed += reduce_curve_group(curves, channel, bone_length, start, end, tolerance)
    return removed


def capture_pose_matrices(pose_bones):
    return {pose_bone.name: pose_bone.matrix.copy() for pose_bone in pose_bones}


def pose_matrix_deviation(reference, pose_bones):
    deviation = 0.0
    for pose_bone in pose_bones:
        expected = reference[pose_bone.name]
        actual = pose_bone.matrix
        length = max(pose_bone.bone.length, 1e-3)
        expected_tail = expected @ Vector((0, pose_bone.bone.length, 0))
        actual_tail = actual @ Vector((0, pose_bone.bone.length, 0))
        deviation = max(
            deviation,
            (expected.translation - actual.translation).length,
            (expected_tail - actual_tail).length,
            expected.to_quaternion().rotation_difference(actual.to_quaternion()).angle * length,
        )
        expected_scale = expected.to_scale()
        actual_scale = actual.to_scale()
        scale_error = math.sqrt(sum((expected_scale[i] - actual_scale[i]) ** 2 for i in range(3))) * length
        deviation = max(deviation, scale_error)
    return deviation


def write_baked_samples(
    context,
    scene,
    action,
    slot,
    pose_bones,
    keyed_paths,
    clear_paths,
    start,
    end,
    original_frame,
    original_subframe,
    baked_samples,
    skipped_names,
):
    scene.frame_set(original_frame, subframe=original_subframe)
    context.view_layer.update()
    clear_action_keys(action, slot, clear_paths, start, end)
    for frame, values in baked_samples:
        scene.frame_set(math.floor(frame), subframe=frame % 1)
        context.view_layer.update()
        key_pose_bones(pose_bones, frame, values, skipped_names)
    if skipped_names:
        neutral_values = {
            name: ((0, 0, 0), (1, 0, 0, 0), (1, 1, 1))
            for name in skipped_names
        }
        skipped_bones = [
            pose_bone for pose_bone in pose_bones
            if pose_bone.name in skipped_names
        ]
        for frame in sorted({start, end}):
            scene.frame_set(math.floor(frame), subframe=frame % 1)
            context.view_layer.update()
            key_pose_bones(skipped_bones, frame, neutral_values)

    for curve in iter_fcurves(action, slot):
        if curve.data_path in keyed_paths:
            for key in curve.keyframe_points:
                if start <= key.co.x <= end:
                    key.interpolation = "LINEAR"


class UTM_OT_import_keyframes(bpy.types.Operator, ImportHelper):
    bl_idname = "utm.import_keyframes"
    bl_label = "Import UTM Keyframes"
    bl_description = "Import a UTM JSON animation onto the selected armature, baking every frame"
    bl_options = {"REGISTER", "UNDO"}

    filename_ext = ".json"
    filter_glob: StringProperty(default="*.json", options={"HIDDEN"})
    import_mode: EnumProperty(
        name="Rig Mode",
        items=(
            ("FK", "FK Bones", "Bake global transforms directly onto the tagged UTM bones"),
            ("IK", "IK Controls", "Solve detected IK controls to match the FK-baked pose"),
        ),
        default="FK",
    )
    reduce_keyframes: BoolProperty(
        name="Reduce Keyframes",
        description="Remove duplicate samples and fit cubic Bezier segments within the pose error tolerance",
        default=True,
    )
    max_pose_deviation: FloatProperty(
        name="Max Pose Deviation",
        description="Maximum geometric error allowed when simplifying the baked animation",
        default=0.001,
        min=0.00001,
        max=0.1,
        precision=4,
        unit="LENGTH",
    )

    @classmethod
    def poll(cls, context):
        obj = context.active_object
        return obj is not None and obj.type == "ARMATURE"

    def execute(self, context):
        arm_obj = context.active_object
        try:
            with open(self.filepath, "r", encoding="utf-8") as handle:
                data = json.load(handle)
            length = validate_animation(data)
            part_bones = find_part_bones(arm_obj)
            missing_parts = sorted(set(PARTS) - set(part_bones))
            if missing_parts:
                raise ValueError("Selected rig is missing UTM part bones: %s" % ", ".join(missing_parts))
            invalid_pivots = [
                part
                for part, definition in ITEM_PIVOTS.items()
                if part in part_bones and (
                    part_bones[part].parent is None
                    or part_bones[part].parent.name != definition["parent"]
                )
            ]
            if invalid_pivots:
                raise ValueError("Item pivot bones must be parented to their matching arm: %s" % ", ".join(invalid_pivots))
            ik_controls, ik_constraints, ik_drivers = find_ik_control_bones(arm_obj, part_bones)
            switch_assignments, static_constraints = ik_switch_assignments(
                arm_obj,
                self.import_mode,
                ik_controls,
                ik_constraints,
                ik_drivers,
            )
        except (OSError, json.JSONDecodeError, ValueError, TypeError) as error:
            self.report({"ERROR"}, str(error))
            return {"CANCELLED"}

        scene = context.scene
        fps = scene.render.fps / scene.render.fps_base
        if fps <= 0:
            self.report({"ERROR"}, "Scene frame rate must be greater than zero")
            return {"CANCELLED"}
        original_frame = scene.frame_current
        original_subframe = scene.frame_subframe
        start_frame = original_frame + original_subframe
        frames = sample_times(length, fps)
        pose_bones = list(arm_obj.pose.bones)
        animation_data = arm_obj.animation_data_create()
        action = animation_data.action
        if action is None:
            action_name = self.filepath.rsplit("/", 1)[-1].rsplit("\\", 1)[-1].rsplit(".", 1)[0]
            action = bpy.data.actions.new(action_name or "UTM Animation")
            animation_data.action = action
        if hasattr(action, "slots") and hasattr(animation_data, "action_slot"):
            if animation_data.action_slot is None:
                animation_data.action_slot = action.slots.new(id_type="OBJECT", name=arm_obj.name)

        keyed_paths = {
            pose_bone.path_from_id(channel)
            for pose_bone in pose_bones
            for channel in ("location", "rotation_quaternion", "scale")
        }
        clear_paths = {
            pose_bone.path_from_id(channel)
            for pose_bone in pose_bones
            for channel in (
                "location",
                "rotation_quaternion",
                "rotation_euler",
                "rotation_axis_angle",
                "scale",
            )
        }
        for switch_bone, _ in switch_assignments.values():
            clear_paths.add(switch_bone.path_from_id("location"))
        end_frame = start_frame + length * fps
        slot = getattr(animation_data, "action_slot", None)
        ik_baked_parts = set()
        if self.import_mode == "IK":
            for part in IK_PARTS:
                controls = ik_controls.get(part, {})
                has_ik_constraint = any(
                    constraint.type == "IK"
                    for _, constraint in ik_constraints.get(part, [])
                )
                if has_ik_constraint and controls.get("foot") and controls.get("hip"):
                    ik_baked_parts.add(part)

        skipped_fk_bones = {
            part_bones[part].name
            for part in ik_baked_parts
        }
        original_static_influences = [
            (constraint, constraint.influence)
            for constraint, _ in static_constraints
        ]
        baked_samples = []
        try:
            for time, frame_offset in frames:
                frame = start_frame + frame_offset
                scene.frame_set(math.floor(frame), subframe=frame % 1)
                reset_pose_bones(pose_bones)
                desired = {
                    part: pose_delta(part, bone, data["bones"].get(part, {}), time)
                    for part, bone in part_bones.items()
                    if part not in ITEM_PIVOTS
                }
                item_pivot_poses = {
                    part: pose_item_pivot(
                        part,
                        part_bones[definition["parent"]],
                        part_bones[part],
                        data["bones"].get(part, {}),
                        time,
                    )
                    for part, definition in ITEM_PIVOTS.items()
                    if part in part_bones
                }
                for constraint, influence in static_constraints:
                    constraint.influence = influence
                for (_, axis), (switch_bone, value) in switch_assignments.items():
                    switch_bone.location["xyz".index(axis)] = value
                context.view_layer.update()

                targets = [(part_bones[part], desired[part]) for part in ("body", "head")]
                position_targets = [
                    (part_bones[part], desired[part].translation.copy())
                    for part in ("body", "head")
                ]
                other_controls = []
                if self.import_mode == "FK":
                    for part in ("right_arm", "left_arm", "right_leg", "left_leg"):
                        targets.append((part_bones[part], desired[part]))
                        position_targets.append((part_bones[part], desired[part].translation.copy()))
                else:
                    for part in IK_PARTS:
                        limb = part_bones[part]
                        if part not in ik_baked_parts:
                            targets.append((limb, desired[part]))
                            position_targets.append((limb, desired[part].translation.copy()))
                            continue
                        limb_delta = desired[part] @ limb.bone.matrix_local.inverted()
                        other_controls.extend(
                            (control, limb_delta @ control.bone.matrix_local)
                            for control in ik_controls[part]["other"]
                        )

                set_pose_matrices(context, targets)
                correct_pose_bone_positions(context, position_targets)
                for control, matrix in other_controls:
                    set_pose_bone_global_matrix(arm_obj, control, matrix)
                    context.view_layer.update()

                for part in ik_baked_parts:
                    fit_ik_controls_to_pose(
                        context,
                        arm_obj,
                        part_bones[part],
                        desired[part],
                        ik_controls[part],
                    )
                for part, local_pose in item_pivot_poses.items():
                    definition = ITEM_PIVOTS[part]
                    parent_pose = arm_obj.pose.bones[definition["parent"]].matrix
                    set_pose_bone_global_matrix(arm_obj, part_bones[part], parent_pose @ local_pose)
                    context.view_layer.update()
                baked_samples.append((frame, capture_pose_bones(pose_bones)))
        except (ValueError, RuntimeError) as error:
            for constraint, influence in original_static_influences:
                constraint.influence = influence
            scene.frame_set(original_frame, subframe=original_subframe)
            context.view_layer.update()
            self.report({"ERROR"}, str(error))
            return {"CANCELLED"}

        write_baked_samples(
            context,
            scene,
            action,
            slot,
            pose_bones,
            keyed_paths,
            clear_paths,
            start_frame,
            end_frame,
            original_frame,
            original_subframe,
            baked_samples,
            skipped_fk_bones,
        )
        removed_keys = 0
        reduction_skipped = False
        if self.reduce_keyframes:
            sample_frames = [frame for frame, _ in baked_samples]
            validation_frames = set(sample_frames)
            for first, last in zip(sample_frames, sample_frames[1:]):
                validation_frames.update(
                    first + (last - first) * fraction
                    for fraction in (0.25, 0.5, 0.75)
                )
            reference = {}
            for frame in sorted(validation_frames):
                scene.frame_set(math.floor(frame), subframe=frame % 1)
                context.view_layer.update()
                reference[frame] = capture_pose_matrices(pose_bones)

            tolerance = self.max_pose_deviation
            for attempt in range(8):
                if attempt:
                    write_baked_samples(
                        context,
                        scene,
                        action,
                        slot,
                        pose_bones,
                        keyed_paths,
                        clear_paths,
                        start_frame,
                        end_frame,
                        original_frame,
                        original_subframe,
                        baked_samples,
                        skipped_fk_bones,
                    )
                removed_keys = reduce_action_keyframes(
                    action,
                    slot,
                    pose_bones,
                    start_frame,
                    end_frame,
                    tolerance,
                )
                max_error = 0.0
                for frame in sorted(validation_frames):
                    scene.frame_set(math.floor(frame), subframe=frame % 1)
                    context.view_layer.update()
                    max_error = max(
                        max_error,
                        pose_matrix_deviation(reference[frame], pose_bones),
                    )
                if max_error <= self.max_pose_deviation:
                    break
                if removed_keys == 0 or attempt == 7:
                    write_baked_samples(
                        context,
                        scene,
                        action,
                        slot,
                        pose_bones,
                        keyed_paths,
                        clear_paths,
                        start_frame,
                        end_frame,
                        original_frame,
                        original_subframe,
                        baked_samples,
                        skipped_fk_bones,
                    )
                    removed_keys = 0
                    reduction_skipped = True
                    break
                tolerance *= 0.5

        scene.frame_set(original_frame, subframe=original_subframe)
        context.view_layer.update()

        for marker in data.get("markers", []):
            scene.timeline_markers.new(
                marker["name"],
                frame=round(start_frame + marker["time"] * fps),
            )

        message = "Imported and baked %d frames into current action %s" % (len(frames), action.name)
        if self.reduce_keyframes:
            if reduction_skipped:
                message += "; keyframe reduction skipped to preserve the pose tolerance"
            else:
                message += "; removed %d redundant F-curve keys" % removed_keys
        self.report({"INFO"}, message)
        return {"FINISHED"}


class UTM_PT_panel(bpy.types.Panel):
    bl_label = "UTM Animation"
    bl_idname = "UTM_PT_panel"
    bl_space_type = "VIEW_3D"
    bl_region_type = "UI"
    bl_category = "UTM"

    def draw(self, context):
        layout = self.layout
        layout.operator(UTM_OT_import_rig.bl_idname, icon="ARMATURE_DATA")
        layout.operator(UTM_OT_import_keyframes.bl_idname, icon="IMPORT")
        layout.operator(UTM_OT_export_keyframes.bl_idname, icon="EXPORT")

        layout.separator()
        box = layout.box()
        box.label(text="Export bones are found by name or by the")
        box.label(text="custom property '%s' on a pose bone." % PART_PROP)
        box.label(text="IK targets and chain roots are detected; poles stay parented.")
        box.label(text="Tag extra controls with '%s' = a limb name." % IK_PROP)
        box.label(text="Optional '%s': foot or hip." % IK_ROLE_PROP)
        box.label(text="Multiple controls per limb are supported.")


CLASSES = (UTM_OT_import_rig, UTM_OT_import_keyframes, UTM_OT_export_keyframes, UTM_PT_panel)


def register():
    for cls in CLASSES:
        bpy.utils.register_class(cls)


def unregister():
    for cls in reversed(CLASSES):
        bpy.utils.unregister_class(cls)
