"""Narrow exception: only an exact earned-claim entry point, with all original Profile codec bytes equal."""
from pathlib import Path
import hashlib, subprocess, sys
base=sys.argv[1]
directory=Path("src/main/java/br/com/mineflux/player")
def original(name):
    return subprocess.check_output(["git","show",base+":"+str(directory/name)])
p=(directory/"Profile.java").read_bytes()
helper=b"""    /** Server-validated migration source; never expose source or claim id as arbitrary reward payload. */
    public static br.com.mineflux.core.world.DiscoveryMigrationLedger.Result claimNexusDiscovery(
            ServerPlayer player,br.com.mineflux.core.world.DiscoveryMigrationLedger.Source source,int id)throws java.io.IOException {
        var result=ProfileStore.claimDiscovery(player,source,id);
        if(result.writes())sync(player);
        return result;
    }

"""
if p!=original("Profile.java"):
    assert p.count(helper)==1 and p.replace(helper,b"",1)==original("Profile.java"),"historical Profile CODEC or gameplay semantics changed"
assert hashlib.sha256(original("ProfileStore.java")).hexdigest()=="698f6cb8bf76cccd4f000f5d44bc5dc11f0599cce9387ef1e698287c9ce2052f","unrecognized historic writer"
# Additional lock, not a substitute for the old executable fixture's full NBT oracle, actual sale/reopen and CI.
expected={
 "ProfileStore.java":"fa3b4a612b620b3bfb23ca1ce6efbef754ce92103954d1b636aa437fe8f3701f",
 "VerifiedProfileFile.java":"1279dd7d23171b1df21511335df84b8f5d71bec8d7fc986eb46b09528c18aa98",
 "ProfileBoundary.java":"b103e1fc6faaac3004a996c76ce421a3a44f4344a5585e8d1fcbc5f78ed3e1d2",
 "ProfileAdmission.java":"b5cc3fe54a6ae307bb7fdff9fc97a08a113aa6415c062f24b39c336014f07f74",
}
for name,value in expected.items():
    assert hashlib.sha256((directory/name).read_bytes()).hexdigest()==value,"unreviewed change to "+name
print("Historical Profile schema, codec, public operations and balance verified; actual sale/reopen still required.")
