# this is ai.
# remember to zip both of these files before you install!
bl_info = {
    "name": "UTM Animation IO",
    "author": "utm",
    "version": (1, 0, 0),
    "blender": (4, 2, 0),
    "location": "3D Viewport > Sidebar > UTM",
    "description": "Import the Minecraft player rig and export baked keyframe data for the utm animation system",
    "category": "Import-Export",
}

import json
import math

import bmesh
import bpy
from bpy.props import BoolProperty, EnumProperty, FloatProperty
from bpy_extras.io_utils import ExportHelper
from mathutils import Matrix, Vector

# minecraft model space is pixels, y down, character faces -z, parts rotate as rotationZYX(zRot, yRot, xRot)
# blender space is 1 unit per block, z up, character faces -y. one block is 16 pixels
PX = 1.0 / 16.0
PIVOT_Z = 1.501
EYE_Z = 1.62
FORMAT_VERSION = 1

# blender direction -> model direction. a proper rotation, so rotations convert as C @ R @ C^T
C = Matrix(((1, 0, 0), (0, 0, -1), (0, 1, 0)))
CT = C.transposed()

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
    bmesh.operators.create_cube(bm, size=1.0)
    bmesh.operators.scale(bm, vec=dims, verts=bm.verts)
    bmesh.operators.translate(bm, vec=center, verts=bm.verts)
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

    bpy.operators.object.mode_set(mode="EDIT")
    for name, part in PARTS.items():
        bone = arm_data.edit_bones.new(name)
        bone.head = model_to_blender(add(part["pivot"], part["bone"][0]))
        bone.tail = model_to_blender(add(part["pivot"], part["bone"][1]))
        bone.roll = 0.0
    bpy.operators.object.mode_set(mode="OBJECT")

    for name in PARTS:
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
    bl_description = "Create the vanilla player rig: six part bones with exact pivots, reference boxes and the first person camera"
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
        part = pose_bone.get(PART_PROP) or (pose_bone.name if pose_bone.name in PARTS else None)
        if part in PARTS:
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
    previous = {}

    try:
        for frame in frames:
            whole = math.floor(frame)
            scene.frame_set(whole, subframe=frame - whole)
            graph = context.evaluated_depsgraph_get()
            evaluated = arm_obj.evaluated_get(graph)
            time = (frame - start) / fps

            for part, pose_bone in bones.items():
                posed = evaluated.pose.bones[pose_bone.name].matrix
                rest = pose_bone.bone.matrix_local
                delta = posed @ rest.inverted()
                pivot = model_to_blender(PARTS[part]["pivot"])

                move = (C @ (delta @ pivot - pivot)) * 16.0
                _, rotation, scale = delta.decompose()
                euler = (C @ rotation.to_matrix() @ CT).to_euler("XYZ", previous.get(part))
                previous[part] = euler

                samples[part]["position"].append((time, (move.x, move.y, move.z)))
                samples[part]["rotation"].append((time, (math.degrees(euler.x), math.degrees(euler.y), math.degrees(euler.z))))
                samples[part]["scale"].append((time, (scale.x, scale.z, scale.y)))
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

        if not find_part_bones(arm_obj):
            self.report({"ERROR"}, "No bones are named or tagged (custom property '%s') as minecraft parts" % PART_PROP)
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


class UTM_PT_panel(bpy.types.Panel):
    bl_label = "UTM Animation"
    bl_idname = "UTM_PT_panel"
    bl_space_type = "VIEW_3D"
    bl_region_type = "UI"
    bl_category = "UTM"

    def draw(self, context):
        layout = self.layout
        layout.operator(UTM_OT_import_rig.bl_idname, icon="ARMATURE_DATA")
        layout.operator(UTM_OT_export_keyframes.bl_idname, icon="EXPORT")

        layout.separator()
        box = layout.box()
        box.label(text="Export bones are found by name or by the")
        box.label(text="custom property '%s' on a pose bone." % PART_PROP)
        box.label(text="Everything else can be reparented freely.")


CLASSES = (UTM_OT_import_rig, UTM_OT_export_keyframes, UTM_PT_panel)


def register():
    for cls in CLASSES:
        bpy.utils.register_class(cls)


def unregister():
    for cls in reversed(CLASSES):
        bpy.utils.unregister_class(cls)
