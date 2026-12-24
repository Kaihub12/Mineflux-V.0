#!/usr/bin/env python3
"""Generate the authored Meridiano Partido layout. Full solid vanilla blocks only."""
from pathlib import Path
import argparse, hashlib

ROOT=Path(__file__).resolve().parents[1]
TARGET=ROOT/'src/main/resources/data/mineflux/trial/voxels.tsv'
b={}
def cell(x,y,z,v):
    assert 0<=x<=31 and 62<=y<=77 and 0<=z<=63, (x,y,z)
    b[x,y,z]=v
def box(x0,x1,y0,y1,z0,z1,v):
    for x in range(x0,x1+1):
        for y in range(y0,y1+1):
            for z in range(z0,z1+1):
                cell(x,y,z,v)
# Two-layer stone support. No fluid, machinery, valuable/depletable props, moving blocks or doors.
box(0,31,63,63,0,63,'deepslate_bricks')
box(0,31,64,64,0,63,'polished_deepslate')
# Material gradients identify successive spaces without requiring color perception.
for z0,z1 in [(7,24),(27,42),(45,61)]:
    box(2,29,64,64,z0,z1,'deepslate_tiles')
# Continuous circulation, geometric inlay that looks carved into the flooring.
for x in (2,29):
    box(x,x,64,64,2,61,'calcite')
for x in (14,17):
    box(x,x,64,64,1,62,'waxed_weathered_cut_copper')
for z in (6,24,26,42,44,62):
    box(1,30,64,64,z,z,'calcite')
    for x in range(4,29,4): cell(x,64,z,'ochre_froglight')
# Void-safe perimeter, never a jump requirement: solid shoulder, tall pillar rails and lights.
for x0,x1,z0,z1 in [(0,0,0,63),(31,31,0,63),(1,30,0,0),(1,30,63,63)]:
    box(x0,x1,65,67,z0,z1,'deepslate_bricks')
    box(x0,x1,68,68,z0,z1,'polished_blackstone')
for z in range(3,62,7):
    for x in (0,31):
        box(x,x,65,70,z,z,'chiseled_deepslate')
        cell(x,69,z,'ochre_froglight')
for x in (4,27):
    for z in (0,63):
        box(x,x,65,70,z,z,'chiseled_deepslate')
        cell(x,69,z,'ochre_froglight')
# Three thresholds: broad monumental arches. Side wings shape the transitions,
# open windows deliberate rather than a flat unbroken corridor.
def gate(z):
    for x0,x1 in ((1,9),(22,30)):
        box(x0,x1,65,66,z,z+1,'deepslate_bricks')
        box(x0,x1,67,67,z,z+1,'calcite')
    for x in (9,10,21,22):
        box(x,x,65,71,z,z+1,'polished_deepslate')
        box(x,x,70,70,z,z+1,'waxed_oxidized_cut_copper')
    # Segmented arch with a real opening; rise increases across the three thresholds.
    apex={5:73,25:74,43:75}[z]
    box(9,12,71,71,z,z+1,'chiseled_deepslate')
    box(19,22,71,71,z,z+1,'chiseled_deepslate')
    box(11,14,72,72,z,z+1,'calcite')
    box(17,20,72,72,z,z+1,'calcite')
    box(13,14,73,apex,z,z+1,'polished_deepslate')
    box(17,18,73,apex,z,z+1,'polished_deepslate')
    box(13,18,apex,apex,z,z+1,'waxed_weathered_cut_copper')
    box(15,16,apex+1,apex+1,z,z+1,'calcite')
    box(15,16,apex-1,apex-1,z,z+1,'pearlescent_froglight')
gate(5)
gate(25)
gate(43)
# I: fractured stone meridian. Four articulated buttresses, open central cleft
# and staggered coronet. Every new vertical volume remains inside original footprint.
box(13,18,65,67,11,18,'polished_blackstone')
for x in (13,18):
    for z in (12,17):
        box(x,x,68,71,z,z,'chiseled_deepslate')
        cell(x,69,z,'waxed_oxidized_cut_copper')
        cell(x,71,z,'calcite')
    box(x,x,68,68,12,17,'deepslate_bricks')
    box(x,x,71,71,12,17,'calcite')
for x in (14,17):
    box(x,x,68,72,13,16,'polished_deepslate')
    for z in (13,16):
        box(x,x,69,71,z,z,'calcite')
    box(x,x,72,72,12,17,'waxed_oxidized_cut_copper')
# Bridge side ribs meet in the crown only, leaving the split visible below.
box(13,15,72,73,12,13,'deepslate_bricks')
box(16,18,72,73,16,17,'deepslate_bricks')
box(14,17,74,74,13,16,'calcite')
box(14,17,73,73,13,16,'polished_deepslate')
box(15,16,75,76,14,15,'waxed_oxidized_cut_copper')
box(15,16,77,77,14,15,'pearlescent_froglight')
# Vertical luminous fault within the cleft, pendant supported by crown.
box(15,16,72,73,14,15,'waxed_weathered_cut_copper')
box(15,16,71,71,14,15,'pearlescent_froglight')
box(13,13,66,66,12,17,'waxed_weathered_cut_copper')
box(18,18,66,66,12,17,'waxed_weathered_cut_copper')
# Left straight line: simple direct route; east broken chevrons signal longer contour.
box(6,8,64,64,9,22,'polished_tuff')
box(22,24,64,64,9,22,'polished_tuff')
for z in range(10,23,3):
    cell(7,64,z,'calcite')
    cell(23,64,z,'waxed_oxidized_cut_copper')
    cell(24 if z%2 else 22,64,z,'calcite')
# B offers actual shelter and a slightly longer contour: screen beyond observation radius.
box(22,24,65,67,14,14,'deepslate_bricks')
box(22,24,67,67,14,14,'calcite')
cell(23,66,14,'waxed_oxidized_cut_copper')
# Side piers suggest corridor separation without occluding marker approaches.
for x,z in ((3,12),(3,20),(28,10),(28,19)):
    box(x,x,65,70,z,z,'deepslate_bricks')
    cell(x,68,z,'pearlescent_froglight')
    cell(x,70,z,'calcite')
# II resonance ring: radial inlay around the four physical node pedestals, flush at Y64.
for x in range(4,28):
    for z in range(28,42):
        r=(x-15.5)**2+(z-34.5)**2
        if 89<=r<=108 or 25<=r<=37: cell(x,64,z,'calcite')
        elif r<25: cell(x,64,z,'waxed_oxidized_cut_copper')
# Observatory side colonnade and two segmented transverse arches. Proper stepped
# overlap gives the observatory a recognisable curved silhouette instead of a box.
for x in (3,28):
    for z in (28,34,40):
        box(x,x,65,70,z,z,'polished_blackstone')
        cell(x,69,z,'pearlescent_froglight')
        box(x,x,70,70,z-1,z+1,'calcite')
    box(x,x,70,70,28,40,'calcite')
    # deepen the high longitudinal cornice without narrowing the player path
    box(x-1 if x>15 else x,x if x>15 else x+1,71,71,28,40,'deepslate_bricks')
for z0,z1 in ((28,29),(39,40)):
    for x0,x1,y in ((3,8,70),(7,11,71),(10,13,72),(12,15,73),
                    (14,17,74),(16,19,73),(18,21,72),(20,24,71),(23,28,70)):
        box(x0,x1,y,y,z0,z1,'deepslate_bricks')
        box(x0,x1,y+1,y+1,z0,z1,'calcite')
        if y>=73:box(x0,x1,y+1,y+1,z0,z1,'waxed_oxidized_cut_copper')
    box(14,17,76,76,z0,z1,'polished_deepslate')
    box(15,16,77,77,z0,z1,'pearlescent_froglight')
# Monumental vertical astrolabe in the central bay, with a real hole and a hanging heart.
# Two beams join the lower interrupted annulus to the central columns. No geometry at y<=67.
box(3,12,68,68,34,35,'deepslate_bricks')
box(19,28,68,68,34,35,'deepslate_bricks')
for x in (3,28):
    box(x,x,68,69,34,35,'polished_blackstone')
for x in range(10,22):
    for y in range(68,78):
        r=(x-15.5)**2+(y-72.5)**2
        if 14<=r<=30:
            box(x,x,y,y,34,35,'waxed_oxidized_cut_copper' if x in (10,11,20,21) else 'calcite')
# Join ring to supports and add external high ribs to echo the astronomical mechanism.
box(12,13,68,69,34,35,'waxed_weathered_cut_copper')
box(18,19,68,69,34,35,'waxed_weathered_cut_copper')
box(10,11,72,73,33,36,'chiseled_deepslate')
box(20,21,72,73,33,36,'chiseled_deepslate')
# The heart hangs from the crown: central narrow copper shaft + softly lit 2x2 focus.
box(15,16,74,76,34,35,'waxed_weathered_cut_copper')
box(15,16,72,73,34,35,'pearlescent_froglight')
# III galleries: distinct quiet refuges with cantilevered stone lintels; center deliberately open.
for x in (7,23):
    for z in (49,55):
        box(x-2,x+2,64,64,z-2,z+2,'polished_tuff')
        for dx,dz in ((-2,-2),(2,-2),(-2,2),(2,2)):
            cell(x+dx,64,z+dz,'ochre_froglight')
        # Two columns on the outside of the 5x5 clear shelter footprint; support the roofs.
        outer=x-3 if x==7 else x+3
        inner_col=x+3 if x==7 else x-3
        # Shared columns at z46/52/58 make each bay independent.
        for bx in (outer,inner_col):
            for bz in (z-3,z+3):
                box(bx,bx,65,69,bz,bz,'polished_deepslate')
                cell(bx,68,bz,'ochre_froglight')
        for edge in (z-3,z+3):
            box(x-3,x+3,69,69,edge,edge,'deepslate_bricks')
        for bx in (x-3,x+3):
            box(bx,bx,69,69,z-3,z+3,'deepslate_bricks')
        box(x-2,x+2,69,69,z-2,z+2,'deepslate_bricks')
        mat='waxed_weathered_cut_copper' if x==7 else 'waxed_oxidized_cut_copper'
        box(x-2,x+2,70,70,z-2,z+2,mat)
        # Shelter roof profiles differ by branch and by depth into the final chamber.
        if x==7:
            box(x-1,x+1,71,71,z-1,z+1,'calcite')
            box(x,x,72,72,z-1,z+1,mat)
        else:
            box(x-1,x+1,71,71,z-2,z+2,'calcite')
            box(x-1,x+1,72,72,z-1,z+1,mat)
            box(x,x,73,73,z-1,z+1,'polished_deepslate')
            if z==55:cell(x,74,z,'ochre_froglight')
        # Cornices and capitals connect visibly to the supporting columns.
        for bx in (outer,inner_col):
            for bz in (z-3,z+3):
                box(bx,bx,70,70,bz,bz,'calcite')
        box(x-3,x-3,70,70,z-1,z+1,mat)
        box(x+3,x+3,70,70,z-1,z+1,mat)
        box(x-3,x+3,70,70,z-3,z-3,'calcite')
        box(x-3,x+3,70,70,z+3,z+3,'calcite')
# Quiet finale: open meridian framing the final convergence, recessed rays in the floor.
for x in range(4,28):
    for z in range(45,62):
        if abs(x-15)*2+abs(z-59)*3 in (8,9,15,16):
            cell(x,64,z,'calcite')
# Each functional plate has a 3x3 solid collar and a luminous identifiable center.
actions={(15,7):'pearlescent_froglight',(7,16):'ochre_froglight',(23,16):'verdant_froglight',
         (15,23):'pearlescent_froglight',(7,31):'ochre_froglight',(23,31):'verdant_froglight',
         (7,37):'pearlescent_froglight',(23,37):'ochre_froglight',(15,41):'pearlescent_froglight',
         (7,49):'ochre_froglight',(7,55):'ochre_froglight',(23,49):'verdant_froglight',
         (23,55):'verdant_froglight',(15,60):'pearlescent_froglight'}
# ENTRY has a different inlay (not a click).
box(14,16,64,64,3,4,'calcite')
cell(15,64,4,'waxed_oxidized_cut_copper')
for (x,z),block in actions.items():
    box(x-1,x+1,64,64,z-1,z+1,'polished_blackstone')
    cell(x,64,z,block)
# Additional flush lights follow outer edges so every corridor reads even without particles.
for x in (2,29):
    for z in range(3,62,4): cell(x,64,z,'ochre_froglight')
# Never put goals on non-solid/non-full blocks. All geometry is a deterministic asset,
# and no block or block entity needs to change during play.
payload=''.join(f'{x}\t{y}\t{z}\t{v}\n' for (x,y,z),v in sorted(b.items(),key=lambda a:(a[0][1],a[0][2],a[0][0])))
p=argparse.ArgumentParser();p.add_argument('--check',action='store_true');args=p.parse_args()
if args.check:
    assert TARGET.read_text()==payload,'authored layout drift'
else: TARGET.write_text(payload)
print(f'Meridiano Partido: {len(b)} blocks, content sha256 {hashlib.sha256(payload.encode()).hexdigest()}')
