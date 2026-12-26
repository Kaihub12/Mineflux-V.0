"""Open Recanto da Nascente — virgin map blueprint only, no world access.
Two low stone/green banks frame a side mineral spring and open central court.
No fake fluids: prismarine inset is static glowing mineral, not flowing water."""
import math
def build(V,land,road,rand):
 def put(p,m):
  x,y,z=p
  if -79<=x<=-42 and -94<=z<=-60 and (x,z) in land and 65<=y<=78:V[p]=m
 def b(x,y,z,m):put((x,y,z),m)
 def ellipse(x,z,cx,cz,rx,rz):return ((x-cx)/rx)**2+((z-cz)/rz)**2
 # Flat continuous central walking plane. Resting court floor aligns with old
 # center/approach, open width >=7. A warm pale stone border frames entry.
 for x in range(-79,-41):
  for z in range(-94,-59):
   if (x,z) not in land:continue
   d=ellipse(x,z,-61,-76,11.8,12.0)
   # purposeful planting along sides/back, never at middle route x±4.
   if abs(x+61)<=4 or d<.65:
    m='andesite' if d<.44 or abs(x+61)<=2 else 'tuff_bricks'
   elif .65<=d<=.99:m='cream' if (abs(x+61)>4 or z<-84) else 'tuff_bricks'
   elif z<-65:m='moss2' if rand(x//3,65,z//3)>.4 else 'moss'
   else:m='tuff_bricks'
   b(x,65,z,m)
 # Low rear amphitheatre, asymmetrical naturally chipped curved levels. Wide
 # stairs/approach toward scene center. Max rear bank only 3 blocks above
 # standing floor, no tall facade across sightline.
 for x in range(-76,-45):
  for z in range(-92,-68):
   rd=math.hypot((x+61), (z+76)*1.1)
   # west and east shoulders cradle rear of open oval. Front half unobstructed.
   if z>-76 or abs(x+61)<4:continue
   if 10.8<=rd<=15.5:
    h=1 if rd<12.4 else 2 if rd<14.0 else 3
    for y in range(66,66+h):
     b(x,y,z,'tuff' if y<65+h else 'moss' if (x+z)%6 in (0,1) else 'tuff_bricks')
 # Broad continuous 6-block side steps at either shoulder, center remains flat.
 # One coherent west spring basin: crystalline mineral bed flush with the
 # court, not a liquid or waterlogged state. Curved rock mound behind it.
 for x in range(-75,-63):
  for z in range(-83,-70):
   d=ellipse(x,z,-69,-76,5.4,5.2)
   if d<=1.0:
    b(x,65,z,'prismarine' if d<.52 else 'green_copper' if d<.75 else 'tuff_bricks')
    if .77<d<1.0 and x<-67 and z<-72:b(x,66,z,'tuff')
 # Spring head (low side rock formation) with a vein of jade mineral threading
 # from upper ledges into the inset. No animated water claim.
 for x in range(-74,-66):
  for z in range(-85,-78):
   d=ellipse(x,z,-70,-82,4,3)
   if d>1:continue
   h=1+int(3*(1-d))
   for y in range(66,66+h):b(x,y,z,'tuff' if y<65+h else 'moss')
 for i,(x,y,z) in enumerate(((-70,68,-82),(-70,67,-81),(-69,67,-81),(-69,66,-80),(-69,66,-79),(-69,65,-78))):
  # Vein rests on the existing spring head or a rooted stone support.
  if (x,y-1,z) in V:b(x,y,z,'green_copper' if i%3 else 'prismarine')
 # One opposing seating terrace, integrated into moss and warm wood. The
 # shapes follow a circular bank, not a row of disconnected chairs.
 for z in range(-82,-68):
  x=-51+int(.035*(z+76)**2)
  for dx in (0,1):
   b(x+dx,66,z,'tuff_bricks')
   b(x+dx,67,z,'spruce' if dx==0 else 'moss')
 # Two small native canopy trees at outer edges; not new points or NPCs.
 # Supercover supported structure, leaf clusters on branches. Every cell
 # is rooted in the existing terrace. No tall roofs or giant fake fixtures.
 def tree(x,z,shift):
  if (x,z) not in land:return
  for y in range(66,73):
   xx=x+(1 if y>=70 and shift>0 else -1 if y>=70 else 0)
   if y==70:b(x,y,z,'bark')
   b(xx,y,z,'bark' if y%5 else 'woodlight')
  xx=x+shift
  for dx in range(-3,4):
   for dz in range(-3,4):
    for dy in range(-1,3):
     if dx*dx+dz*dz+dy*dy*3>11:continue
     p=(xx+dx,72+dy,z+dz)
     if V.get(p) in ('bark','woodlight'):continue
     put(p,'leafdark' if dy<0 else 'leafsun' if dy>0 and dx+dz>1 else 'leaf')
 tree(-73,-67,1)
 tree(-49,-86,-1)
 # Central spring terminus: the bridge reveals a destination, rather than
 # another blank facade or an empty horizon. Half enclosure follows the rock
 # at the far rim, with two clear pedestrian paths on either side.
 for x in range(-66,-55):
  for z in range(-89,-79):
   d=ellipse(x,z,-61,-84,5,4.8)
   if d>1:continue
   b(x,65,z,'prismarine' if d<.58 else 'green_copper' if d<.78 else 'cream')
 for x in range(-66,-54):
  for z in range(-93,-85):
   d=ellipse(x,z,-60,-90,5.6,4.1)
   if d>1:continue
   h=1+int((1-d)*5+max(0,math.sin(x*.5+z*.3))*.7)
   for y in range(66,66+h):b(x,y,z,'tuff' if y<65+h and (y+x)%5 else 'moss')
 # Part of the mineral spring winds down a supported rock cleft, not
 # suspended water/stone. Distinct warm and jade focal palette.
 for x,y,z in ((-61,70,-90),(-61,69,-89),(-60,68,-88),(-60,68,-87),(-60,67,-87),(-60,66,-86),(-60,65,-85)):
  if (x,y-1,z) in V:b(x,y,z,'prismarine' if y%3 else 'green_copper')
  else: continue
 # A single light tucked inside each ledge near the spring, flush at the
 # approach (previous tall posts looked like unrelated boxes on the bridge).
 for x,z in ((-66,-62),(-56,-62),(-72,-80),(-50,-79),(-65,-87),(-56,-89)):
  if (x,z) in land:b(x,65,z,'amber')
 # One rooted miniature tree behind the asymmetrical mound, using the same
 # native canopy vocabulary rather than a second monumental Yggdrasil.
 tree(-65,-91,1)
