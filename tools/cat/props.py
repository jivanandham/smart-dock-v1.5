import bpy, math, random, sys
from mathutils import Vector as V
OUT=sys.argv[1]; which=sys.argv[2]; random.seed(4)
bpy.ops.wm.read_factory_settings(use_empty=True); sc=bpy.context.scene; sc.render.engine='CYCLES'; sc.cycles.samples=48; sc.cycles.use_denoising=True; sc.render.film_transparent=True; sc.view_settings.view_transform='AgX'; sc.view_settings.look='AgX - Medium High Contrast'
sc.render.threads_mode='FIXED'; sc.render.threads=2
w=bpy.data.worlds.new('w'); sc.world=w; w.use_nodes=True; w.node_tree.nodes['Background'].inputs[0].default_value=(.75,.85,1,1); w.node_tree.nodes['Background'].inputs[1].default_value=.28
def mat(col,rough=.5,metal=0,emit=0,trans=0,coat=0,sheen=0):
    m=bpy.data.materials.new('m'); m.use_nodes=True; b=m.node_tree.nodes['Principled BSDF']; b.inputs['Base Color'].default_value=(*col,1); b.inputs['Roughness'].default_value=rough; b.inputs['Metallic'].default_value=metal
    b.inputs['Coat Weight'].default_value=coat; b.inputs['Transmission Weight'].default_value=trans; b.inputs['Sheen Weight'].default_value=sheen
    if emit: b.inputs['Emission Color'].default_value=(*col,1); b.inputs['Emission Strength'].default_value=emit
    return m
def fin(o,m,bev=0,smooth=True):
    o.data.materials.append(m)
    if bev: q=o.modifiers.new('b','BEVEL'); q.width=bev; q.segments=5; q.limit_method='ANGLE'
    if smooth:
        for p in o.data.polygons: p.use_smooth=True
    return o
def box(c,s,m,bev=.02,rot=(0,0,0)):
    bpy.ops.mesh.primitive_cube_add(size=1,location=c,rotation=rot); o=bpy.context.object; o.scale=s; bpy.ops.object.transform_apply(location=False,rotation=False,scale=True); return fin(o,m,bev)
def cyl(c,r,d,m,rot=(0,0,0),bev=.02,v=96):
    bpy.ops.mesh.primitive_cylinder_add(radius=r,depth=d,location=c,rotation=rot,vertices=v); return fin(bpy.context.object,m,bev)
def sph(c,r,m,s=(1,1,1),sub=48):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=r,location=c,segments=sub,ring_count=sub//2); o=bpy.context.object; o.scale=s; return fin(o,m)
def lathe(prof,m,n=128):
    vs=[];fs=[]
    for i in range(n):
        a=2*math.pi*i/n
        for r,z in prof: vs.append((r*math.cos(a),r*math.sin(a),z))
    k=len(prof)
    for i in range(n):
        for j in range(k-1): a=i*k+j;b=((i+1)%n)*k+j; fs.append((a,b,b+1,a+1))
    me=bpy.data.meshes.new('l'); me.from_pydata(vs,[],fs); me.update(); o=bpy.data.objects.new('l',me); sc.collection.objects.link(o); return fin(o,m)
def light(p,e,s,c=(1,1,1),t=(0,0,.5)):
    d=bpy.data.lights.new('a','AREA'); d.energy=e; d.size=s; d.color=c; o=bpy.data.objects.new('a',d); o.location=p; o.rotation_euler=(V(t)-V(p)).to_track_quat('-Z','Y').to_euler(); sc.collection.objects.link(o)
def cam(p,t,lens,wh):
    d=bpy.data.cameras.new('c'); d.lens=lens; o=bpy.data.objects.new('c',d); o.location=p; o.rotation_euler=(V(t)-V(p)).to_track_quat('-Z','Y').to_euler(); sc.collection.objects.link(o); sc.camera=o; sc.render.resolution_x,sc.render.resolution_y=wh
light((-3,-4,5),150,2.5,(1,.95,.88)); light((4,-2,3),40,3,(.8,.9,1)); light((1,4,4),110,2,(1,1,1))
if which=='laptop':   # seen from behind the lid, which faces the viewer; the cat looks at the screen
    al=mat((.60,.61,.64),.32,1); dk=mat((.03,.03,.035),.5)
    box((0,.75,.045),(3.1,2.1,.09),al,.04)
    t=math.radians(-14); box((0,-.30-.25,1.02),(3.1,.055,2.02),al,.03,(-t,0,0)); cyl((0,-.30,.08),.05,2.7,dk,(0,math.pi/2,0),.01)
    lg=mat((.85,.87,.9),.15,1)
    n=(0,-math.cos(t),math.sin(-t)); c=V((0,-.55,1.05))+V((0,-.030,-.008)); sph(c+V((0,0,0)),.15,lg,(1,.12,.85)); 
    for s in(-1,1): o=sph(c+V((s*.09,0,.14)),.06,lg,(.8,.2,1.2))
    cam((0.9,-9,2.1),(0,0,.95),80,(800,560))
if which in('bowl','water'):
    cer=mat((.10,.26,.42),.12,0,coat=1); inn=mat((.90,.88,.83),.2,0,coat=1); kb=[mat((.30,.13,.05),.75),mat((.40,.19,.07),.75),mat((.24,.10,.04),.8)]
    lathe([(0,0),(1.28,0),(1.33,.05),(1.18,.35),(1.24,.75),(1.38,1.02),(1.38,1.08),(1.31,1.10)],cer); lathe([(1.32,1.10),(1.26,1.06),(1.12,.75),(.9,.55),(0,.5)],inn)
    if which=='water': cyl((0,0,.98),1.2,.02,mat((.35,.55,.62),.03,0,coat=1),bev=0)
    for i in range(420 if which=='bowl' else 0):
        r=1.10*math.sqrt(random.random()); a=random.random()*6.283; z=.84+.26*(1-(r/1.1)**2)+random.random()*.07
        bpy.ops.mesh.primitive_torus_add(major_radius=.055,minor_radius=.04,major_segments=12,minor_segments=8,location=(r*math.cos(a),r*math.sin(a),z),rotation=(random.random()*3,random.random()*3,0)); fin(bpy.context.object,random.choice(kb))
    cam((0,-9,3.0),(0,0,.52),88,(800,480))
if which=='yarn':
    m=mat((.52,.05,.07),.85,sheen=.6); sph((0,0,1),.93,m)
    for k in range(34):
        ax=V((random.gauss(0,1),random.gauss(0,1),random.gauss(0,1))).normalized(); q=V((0,0,1)).rotation_difference(ax)
        cu=bpy.data.curves.new('y','CURVE'); cu.dimensions='3D'; cu.bevel_depth=.027; cu.bevel_resolution=3
        for j in range(7):
            off=(j-3)*.052; R=math.sqrt(1-off*off)*(.965+.02*random.random()); s=cu.splines.new('POLY'); s.points.add(71); s.use_cyclic_u=True
            for i in range(72): a=i/72*6.2832; v=q@V((R*math.cos(a),R*math.sin(a),off)); s.points[i].co=(v.x,v.y,v.z+1,1)
        o=bpy.data.objects.new('y',cu); sc.collection.objects.link(o); cu.materials.append(m)
    cam((0,-9,1.6),(0,0,1),135,(480,480))
if which=='clock':
    red=mat((.55,.03,.03),.18,0,coat=1); ch=mat((.8,.8,.82),.12,1); wh=mat((.92,.90,.85),.5); bk=mat((.02,.02,.02),.4); R=(math.pi/2,0,0)
    cyl((0,0,1.15),1,.62,red,R,.08); bpy.ops.mesh.primitive_torus_add(major_radius=.93,minor_radius=.07,location=(0,-.32,1.15),rotation=R,major_segments=96); fin(bpy.context.object,ch); cyl((0,-.30,1.15),.9,.05,wh,R,0)
    for i in range(12):
        a=i*math.pi/6; box((.74*math.sin(a),-.335,1.15+.74*math.cos(a)),(.045 if i%3 else .07,.01,.15 if i%3 else .22),bk,0,(0,a,0))
    for a,l,wd in((math.radians(-60),.45,.075),(math.radians(0),.66,.05)): box((l/2*math.sin(a),-.35,1.15+l/2*math.cos(a)),(wd,.015,l),bk,0,(0,a,0))
    cyl((0,-.36,1.15),.06,.03,ch,R,0)
    for s in(-1,1):
        o=sph((s*.52,0,2.17),.42,ch,(1,1,.62)); o.rotation_euler=(0,s*.5,0); cyl((s*.62,0,.16),.085,.5,ch,(0,-s*.45,0),.02)
    cyl((0,0,2.32),.035,.45,ch); sph((0,0,2.52),.10,ch)
    cam((.9,-9,2.0),(0,0,1.28),92,(560,600))
sc.render.image_settings.file_format='PNG'; sc.render.image_settings.color_mode='RGBA'; sc.render.filepath=OUT; bpy.ops.render.render(write_still=True)
