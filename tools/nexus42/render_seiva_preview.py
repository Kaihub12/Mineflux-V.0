import bpy,math,numpy as np,json,pathlib
from mathutils import Vector
P=pathlib.Path(__file__).resolve().parent
bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
doc=json.loads((P/'materials.json').read_text());N=doc['names'];M=doc['palette']
mesh=bpy.data.meshes.new('CONCEPT - surface voxels');a=np.load(P/'mesh.npz')
mesh.from_pydata(a['verts'].tolist(),[],a['faces'].tolist());mesh.update()
ob=bpy.data.objects.new('Nexus concept - not a Minecraft save',mesh);bpy.context.collection.objects.link(ob)
def lin(u):return u/12.92 if u<=.04045 else ((u+.055)/1.055)**2.4
def rgb(hex):
 return tuple(lin(v/255) for v in bytes.fromhex(hex[1:]))
for m in N:
 mat=bpy.data.materials.new(m+' | '+M[m][1]);base=rgb(M[m][0]);mat.diffuse_color=(*base,1)
 mat.use_nodes=True;n=mat.node_tree.nodes;l=mat.node_tree.links;b=n.get('Principled BSDF')
 b.inputs['Base Color'].default_value=(*base,1);b.inputs['Roughness'].default_value=.91 if 'copper' not in m else .69
 if 'copper' in m or m=='iron':b.inputs['Metallic'].default_value=.15
 if m=='water':b.inputs['Roughness'].default_value=.31;b.inputs['Metallic'].default_value=.1
 if m in ('amber','pearl','seiva_light'):
  b.inputs['Emission Color'].default_value=(*base,1);b.inputs['Emission Strength'].default_value=.35
 else:
  geom=n.new('ShaderNodeNewGeometry');snap=n.new('ShaderNodeVectorMath');snap.operation='SNAP';snap.inputs[1].default_value=(.105,.105,.105);l.new(geom.outputs['Position'],snap.inputs[0]);tex=n.new('ShaderNodeTexNoise');tex.inputs['Scale'].default_value=12;tex.inputs['Detail'].default_value=1.5;l.new(snap.outputs[0],tex.inputs['Vector']);r=n.new('ShaderNodeValToRGB');r.color_ramp.elements[0].position=.1;r.color_ramp.elements[0].color=(*(v*.82 for v in base),1);r.color_ramp.elements[1].position=.93;r.color_ramp.elements[1].color=(*(min(1,v*1.13+.008) for v in base),1);l.new(tex.outputs['Fac'],r.inputs[0]);l.new(r.outputs[0],b.inputs['Base Color'])
  if m in ('tuff_bricks','stone_bricks','andesite','cream','oak','spruce','copper','copperdark','green_copper'):
   # Render original per-block seams: evaluate two in-plane coordinates; never outline all faces black.
   pos=n.new('ShaderNodeSeparateXYZ');normal=n.new('ShaderNodeSeparateXYZ')
   l.new(geom.outputs['Position'],pos.inputs[0]);l.new(geom.outputs['Normal'],normal.inputs[0])
   edges=[]
   def calc(op,a=None,b=None):
    v=n.new('ShaderNodeMath');v.operation=op
    for i,u in enumerate((a,b)):
     if u is None:continue
     if isinstance(u,(float,int)):v.inputs[i].default_value=u
     else:l.new(u,v.inputs[i])
    return v.outputs[0]
   for i in range(3):
    t=calc('FRACT',pos.outputs[i]);dist=calc('MINIMUM',t,calc('SUBTRACT',1,t))
    edges.append(calc('ADD',dist,calc('ABSOLUTE',normal.outputs[i])))
   dd=calc('MINIMUM',calc('MINIMUM',edges[0],edges[1]),edges[2])
   fac=calc('MINIMUM',1,calc('MULTIPLY',dd,23.0))
   mix=n.new('ShaderNodeMixRGB');mix.blend_type='MIX';mix.inputs[1].default_value=(*(v*.63 for v in base),1)
   l.new(fac,mix.inputs[0]);l.new(r.outputs[0],mix.inputs[2]);l.new(mix.outputs[0],b.inputs['Base Color'])

 mesh.materials.append(mat)
mesh.polygons.foreach_set('material_index',a['mids'].astype(np.int32))
# Ambient daylight, warm directional sunlight, physically grounded shadows. No fake game/HUD.
sc=bpy.context.scene;sc.render.engine='CYCLES';sc.cycles.device='CPU';sc.cycles.samples=48;sc.cycles.use_denoising=False
sc.cycles.max_bounces=3;sc.cycles.diffuse_bounces=2;sc.render.film_transparent=True
sc.render.threads_mode='FIXED';sc.render.threads=8
sc.world=bpy.data.worlds.new('Aurora concept');sc.world.use_nodes=True
sc.world.node_tree.nodes.get('Background').inputs[0].default_value=(.54,.65,.73,1);sc.world.node_tree.nodes.get('Background').inputs[1].default_value=.57
bpy.ops.object.light_add(type='SUN', location=(60,-100,170));sun=bpy.context.object;sun.data.energy=1.9;sun.data.color=(1,.84,.67);sun.data.angle=math.radians(5)
sun.rotation_euler=Vector((-0.43,.57,-.80)).to_track_quat('-Z','Y').to_euler()
sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';sc.view_settings.exposure=.05
sc.render.image_settings.file_format='PNG';sc.render.image_settings.color_mode='RGBA'
def camera(loc,target,type,lens=None,oscale=None):
 bpy.ops.object.camera_add(location=loc);cam=bpy.context.object;cam.rotation_euler=(Vector(target)-cam.location).to_track_quat('-Z','Y').to_euler();cam.data.type=type;cam.data.clip_end=1000
 if lens:cam.data.lens=lens
 if oscale:cam.data.ortho_scale=oscale
 sc.camera=cam
# Only comparison cameras requested in this art slice.
sc.cycles.samples=20
sc.cycles.use_denoising=False
sc.render.resolution_x=1200;sc.render.resolution_y=770
sc.render.resolution_percentage=100
sc.render.film_transparent=False
for name,xyz,target,lens in [
 ('whole',(13.5,-21.5,66.62),(32.5,16,85),18),
 ('arrival',(.5,-34.5,66.62),(18,4,78),22),
 ('near',(26.5,5.5,66.62),(32.5,15.5,79.5),22)
]:
 camera(xyz,target,'PERSP',lens=lens);sc.render.filepath=str(P/('seiva_'+name+'.png'));bpy.ops.render.render(write_still=True)

# Overhead local composition shows crown scale relative to Fenda, portals,
# approach path and adjoining terraces. Exact same voxel data, not concepts.
camera((125,-132,178),(24,8,77),'ORTHO',oscale=143)
sc.render.resolution_x=1300;sc.render.resolution_y=850
sc.render.filepath=str(P/'seiva_overhead.png');bpy.ops.render.render(write_still=True)
