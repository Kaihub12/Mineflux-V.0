from trace import typed,changes,terrain_fields,region_diff,report
from struct import pack
def t(x):return (3,pack('>i',x))
def paths(c):return {q[0] for q in c}
a=typed((10,{b'P/@':(9,(3,[t(1),t(2)])),b'k':(10,{b'field':t(9)})}))
b=typed((10,{b'P/@':(9,(3,[t(2),t(1)])),b'k':(10,{b'field':(2,pack('>h',9)),b'new':t(2)})}))
d=changes(a,b);assert any('element_type' not in p and 'items/0' in p for p in paths(d)) and any('/new' in p for p in paths(d)) and any('/type' in p for p in paths(d))
assert any(v.get('missing') for _,u,v in changes(b,a))
assert typed((5,bytes.fromhex('80000000')))!=typed((5,bytes(4))) and typed((1,b'\xff'))['value']==-1
for n in ([1,2],[2,1],[1,2,1]):
 c={b'block_ticks':(9,(10,[(10,{b't':t(j)}) for j in n]))}
 q=terrain_fields(c)['block_ticks'];assert [j['fields']['t']['value'] for j in q['items']]==n
def f(h,cs):return {'hub.mca':{'sha256':h,'chunks':cs}}
def ck(s,last):return {'semantic_sha256':str(s),'sem':{'a':s},'last_update':last}
a=f('0',{'0,0':ck('s',100),'9,9':ck('r',1)});b=f('1',{'0,0':ck('s',99),'1,0':ck('x',110)});c=f('2',{'0,0':ck('different',99),'1,0':ck('x',110)})
r=report(a,b,c,{},{},{},{'test':1});base=r['comparisons']['source_to_passive']['regions']['hub.mca'];comp=r['comparisons']['passive_to_probe']['regions']['hub.mca']
assert base['0,0']['LastUpdate']==[100,99] and base['1,0']['exists']==[False,True] and base['9,9']['exists']==[True,False] and 'semantic' in comp['0,0']
print('focused typed trace tests passed (no native execution or gate waiver)')

import trace as tr
old=tr.CAP_BYTES
try:
 tr.CAP_BYTES=1
 try:typed((10,{b'long key':(8,b'')}));raise AssertionError('forensic cap missed')
 except ValueError as e:assert 'incomplete' in str(e)
finally:tr.CAP_BYTES=old
