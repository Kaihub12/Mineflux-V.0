"""Only the native seam and thumb attachment; 20,502 dense Java fade poses."""
import numpy as np
import rig_qa as q
def from_csv(path):
    rows=[next(r for r in q.load_parts() if r[:2]==p) for p in ((14,109),(27,0),(27,1))]
    arr=np.loadtxt(path,delimiter=',',skiprows=1).reshape((-1,2,15))
    assert np.all(arr[:,:,2]==np.array([14,27]))
    m=arr[:,:,3:].reshape((-1,2,3,4))[:,[0,1,1]]
    R=m[:,:,:,:3];T=m[:,:,:,3]
    return arr[:,0,:2],np.einsum('fnij,nj->fni',R,np.stack([r[2] for r in rows]))+T,np.einsum('fnij,njk->fnik',R,np.stack([r[4] for r in rows])),np.stack([r[3] for r in rows])
ct,C,R,H=from_csv(q.D/'hinge-current.csv')
nt,N,Nr,Nh=from_csv(q.D/'hinge-native.csv')
assert np.array_equal(ct,nt) and np.array_equal(H,Nh)
curr=q.pair_sat(C,R,H,[(0,2)])[:,0];base=q.pair_sat(N,Nr,H,[(0,2)])[:,0]
diff=curr-np.minimum(base,0);worst=diff.argmin()
attach=q.pair_sat(C,R,H,[(0,1)])[:,0]
print('DENSE FADE',len(ct),'poses, 51 clocks/0.01tick; minimum same-clock native margin',float(diff[worst]),'t/clock',ct[worst],'; native min',float(base.min()),'; current min',float(curr.min()),'; maximum thumb-root separation SAT',float(attach.max()),flush=True)
assert diff.min()>=-.0001, 'extra penetration at native seam'
assert attach.max()<=-.15,'root attachment disconnected'
print('PASS targeted dense Java fade native comparison')
