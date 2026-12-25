#!/usr/bin/env python3
"""Non-attesting JFR capture reader. Strict shape/provenance, not a gameplay or safety gate."""
import argparse, datetime as dt, hashlib, json, math, re, subprocess, sys
from pathlib import Path
from decimal import Decimal, InvalidOperation
from uuid import UUID
NATIVE="minecraft.ServerTickTime"
HEAP="jdk.GCHeapSummary"
EXACT="mineflux.QATick"
N=6000
LONG_MAX=2**63-1
INT_MAX=2**31-1
HEX64=re.compile(r"[a-f0-9]{64}\Z")
HEX40=re.compile(r"[a-f0-9]{40}\Z")
BASE="bade9a55c2094cd6e631218a58c297f440b3e143"
# Exact deterministic native-proof/quiet schedule; controller also verifies raw settle.done.
FIXED_SETTLE_SHA256=hashlib.sha256(json.dumps({"nativeReleaseTicks":list(range(201,301)),"quietTicks":list(range(301,401))},sort_keys=True,separators=(",",":")).encode()).hexdigest()

def number(value,maximum=LONG_MAX,minimum=0):
    if type(value) is not int or not minimum<=value<=maximum:
        raise ValueError("invalid bounded integer")
    return value
def identifier(value):
    if not isinstance(value,str):raise ValueError("UUID must be text")
    key=UUID(value)
    if str(key)!=value or key.int==0:raise ValueError("noncanonical/null UUID")
    return value
def digest(value,pattern=HEX64):
    if not isinstance(value,str) or not pattern.fullmatch(value) or not any(c!="0" for c in value):raise ValueError("invalid/null digest")
    return value
def nonempty(value):
    if not isinstance(value,str) or not value or len(value)>4096:raise ValueError("invalid metadata string")
    return value
def nanos(value):
    # JFR JSON durations use ISO 8601. Bounds are Java's signed long nanoseconds.
    if not isinstance(value,str) or len(value)>64:raise ValueError("ambiguous/oversized duration")
    m=re.fullmatch(r"PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)(?:\.(\d{1,9}))?S)?",value)
    if not m or not any(m.groups()):raise ValueError("malformed duration")
    h,mi,s,frac=(x or "0" for x in m.groups())
    ns=(int(h)*3600+int(mi)*60+int(s))*10**9+int(frac.ljust(9,"0"))
    return number(ns)
def millis(value):return nanos(value)/10**6
def timestamp(v):
    if not isinstance(v,str):raise ValueError("JFR timestamp not text")
    m=re.fullmatch(r"(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d{1,9}))?(Z|[+-]\d\d:\d\d)",v)
    if not m:raise ValueError("invalid offset timestamp")
    stamp=dt.datetime.fromisoformat(m[1]+m[3])
    delta=stamp-dt.datetime(1970,1,1,tzinfo=dt.timezone.utc)
    return (delta.days*86400+delta.seconds)*10**9+int((m[2] or "").ljust(9,"0"))
def stats(vals):
    if not vals:return {"n":0,"available":False}
    vals=sorted(vals)
    if any(isinstance(v,float) and not math.isfinite(v) for v in vals):raise ValueError("nonfinite measure")
    def p(q):return vals[max(0,math.ceil(q*len(vals))-1)]
    return {"n":len(vals),"available":True,"p50":p(.50),"p95":p(.95),"p99":p(.99),"max":vals[-1]}
def expectations(e):
    if not isinstance(e,dict):raise ValueError("expectation must be an object")
    if e.get("schema")!="mineflux-nexus-perf-window/v4" or e.get("baseCommit")!=BASE:raise ValueError("unexpected schema/base")
    for k in ("campaignId","runId","windowId"):identifier(e[k])
    for k in ("jarSha256","sourceTreeSha256","cloneTreeSha256","postReopenJournalSha256","planSha256","workloadSpecSha256","residentLayoutSha256","jvmConfigSha256","hostFingerprintSha256","jfrConfigSha256"):digest(e[k])
    for k in ("liveJvm","rawJvmSha256","calibrationSha256","fixtureTreeSha256"):digest(e[k])
    digest(e["settleSha256"])
    if digest(e["settleFixedSha256"])!=FIXED_SETTLE_SHA256:raise ValueError("unmatched fixed native settling digest")
    number(e["clockToleranceNs"],100000,2000)
    digest(e["qaCommit"],HEX40)
    if e["sourceTreeSha256"]!=e["cloneTreeSha256"]:raise ValueError("clone source mismatch")
    if e["arm"] not in ("A","B") or e["phase"] not in ("idle","probe"):raise ValueError("invalid arm/phase")
    if type(e["firstAbsoluteTick"]) is not int or e["firstAbsoluteTick"]!=(1600 if e["phase"]=="idle" else 8800):raise ValueError("invalid fixed absolute tick")
    if e["activeWorld"]!="mineflux:hub" or e["selectedWorld"]!=("mineflux:hub" if e["arm"]=="A" else "mineflux:nexus_v2"):raise ValueError("unexpected rollout/selection")
    if (e["warmupTicks"],e["measuredTicks"],e["lookupsPerTick"])!=(1200,N,96 if e["phase"]=="probe" else 0):raise ValueError("unexpected workload counters")
    for k,minimum,maximum in (("warmupTicks",1200,1200),("measuredTicks",N,N),("lookupsPerTick",0,96),("firstAbsoluteTick",0,INT_MAX-N),("javaThreadId",1,LONG_MAX),("osThreadId",1,LONG_MAX),("heapMaxBytes",1,LONG_MAX)):number(e[k],maximum,minimum)
    # Require an expectation issued by the external runner before the window,
    # and a separately supplied digest of exact captured raw bytes. This tool
    # binds inputs; it does not authenticate the producer or measure safety.
    for k in ("javaThreadName","runReference","seed"):nonempty(e[k])
    t=timestamp(e["notBefore"])
    return t

def parse(events,expected=N,strict=False,expectation=None):
    if not isinstance(events,list):raise ValueError("JFR recording.events missing/not list")
    number(expected,1000000,1)
    if strict and expected!=N:raise ValueError("strict mode requires 6000 samples")
    not_before=expectations(expectation) if strict else None
    averages=[]; heap=[]; ticks=[]; ids=set()
    last_time=last_jfr_end=last_ns_end=first_when=first_lo=first_hi=None
    for e in events:
        if not isinstance(e,dict):raise ValueError("invalid event")
        typ=e["type"]; v=e["values"]
        if not isinstance(v,dict):raise ValueError("invalid event values")
        if typ==NATIVE:averages.append(millis(v["averageTickDuration"]))
        elif typ==HEAP and v.get("when")=="After GC":heap.append(number(v["heapUsed"]))
        elif typ==EXACT:
            key=identifier(v["window"]); ids.add(key)
            idx=number(v["index"],expected,1)
            dur=nanos(v["tickDuration"]); used=number(v["heapUsed"])
            if not dur>0:raise ValueError("not a positive tick duration")
            # No sorting/recovering impossible order from an invalid raw input.
            if idx!=len(ticks)+1:raise ValueError("out-of-order, duplicate or missing index")
            if strict:
                if key!=expectation["windowId"] or v["phase"]!=expectation["phase"]:raise ValueError("unexpected nonce/phase")
                absolute=number(v["absoluteTick"],INT_MAX)
                if absolute!=expectation["firstAbsoluteTick"]+idx-1:raise ValueError("absolute tick discontinuity")
                when=timestamp(v["startTime"])
                if when<not_before or (last_time is not None and when<=last_time):raise ValueError("impossible timestamp order")
                start=number(v["monoStart"],LONG_MAX,-LONG_MAX-1)
                end=number(v["monoEnd"],LONG_MAX,-LONG_MAX-1)
                span=nanos(v["duration"])
                outer_start=number(v["outerStart"],LONG_MAX,-LONG_MAX-1)
                outer_end=number(v["outerEnd"],LONG_MAX,-LONG_MAX-1)
                tol=number(expectation["clockToleranceNs"],100000,2000)
                if not outer_start<=start<end<=outer_end or not dur-tol<=span<=outer_end-outer_start+tol:
                    raise ValueError("cross-clock span disagrees with correlated brackets")
                if first_when is None:first_when,first_lo,first_hi=when,outer_start,start
                # Wall / monotonic frequency tolerance: conservative policy cap (200 ppm),
                # not a measured drift claim. Refuse unstable clocks instead of correcting data.
                elapsed=when-first_when;g=tol*2+abs(elapsed)//5000
                if elapsed<outer_start-first_hi-g or elapsed>start-first_lo+g:
                    raise ValueError("cross-clock cadence mismatch")
                if end<=start or end-start!=dur or last_ns_end is not None and start<last_ns_end:
                    raise ValueError("overlapping/invalid monotonic HEAD-RETURN interval")
                if span<=0 or last_jfr_end is not None and when<last_jfr_end:
                    raise ValueError("overlapping/invalid JFR begin-end interval")
                last_ns_end=end;last_jfr_end=when+span
                last_time=when
                thread=v["eventThread"]
                if not isinstance(thread,dict):raise ValueError("thread metadata absent")
                if number(thread["javaThreadId"],LONG_MAX,1)!=expectation["javaThreadId"] or number(thread["osThreadId"],LONG_MAX,1)!=expectation["osThreadId"] or thread["javaName"]!=expectation["javaThreadName"] or thread.get("virtual") is not False:raise ValueError("unexpected server thread")
                if used>expectation["heapMaxBytes"]:raise ValueError("heap beyond pinned VM limit")
            ticks.append((idx,dur/10**6,used))
    if strict and (len(ids)!=1 or len(ticks)!=N):raise ValueError("missing/mixed/partial strict window")
    # Diagnostic output never presents individual tick quantiles as attributed to
    # the requested run unless the complete, externally pinned check succeeds.
    diag_count=len(ticks)
    if not strict:
        return {"mode":"diagnostic_only","captureShape":"unverified","exactEventCountSeen":diag_count,
          "periodicMeanTickMsDistribution":stats(averages),"afterGcUsedHeapBytesDistribution":stats(heap),
          "measuredWholeTickMs":{"n":0,"available":False},"measuredUsedHeapBytesPerTick":{"n":0,"available":False},
          "quantiles":"nearest-rank","performanceGate":"not evaluated","safetyGate":"not evaluated"}
    return {"mode":"strict_shape_validated","captureShape":"pinned complete window; producer attestation separate",
       "periodicMeanTickMsDistribution":stats(averages),"afterGcUsedHeapBytesDistribution":stats(heap),
       "measuredWholeTickMs":stats([x[1] for x in ticks]),"measuredUsedHeapBytesPerTick":stats([x[2] for x in ticks]),
       "expectation":expectation,"quantiles":"nearest-rank","performanceGate":"not evaluated","safetyGate":"not evaluated"}

def check_path(p):
    if not p.is_file() or p.resolve(strict=True)!=p.absolute():raise ValueError("use regular non-symlink absolute/relative canonical path")
    return p
def sha_file(p):
    with check_path(p).open("rb") as f:return hashlib.file_digest(f,"sha256").hexdigest()
def strict_json(path,sha):
    data=check_path(path).read_bytes()
    if hashlib.sha256(data).hexdigest()!=digest(sha):raise ValueError("expectation digest mismatch")
    def unique(pairs):
        out={}
        for k,v in pairs:
            if k in out:raise ValueError("duplicate JSON key")
            out[k]=v
        return out
    return json.loads(data,object_pairs_hook=unique,parse_constant=lambda v: (_ for _ in ()).throw(ValueError("nonfinite JSON constant")))
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("path",type=Path);p.add_argument("--json",action="store_true");p.add_argument("--strict",action="store_true")
    p.add_argument("--expectation",type=Path);p.add_argument("--expectation-sha256");p.add_argument("--raw-sha256")
    # jfr is standard JDK executable; the JVM module fallback is only for an
    # incomplete JRE and must be compared during QA if ever used for evidence.
    p.add_argument("--expected",type=int,default=N)
    a=p.parse_args()
    if a.strict:
        if a.json or not all([a.expectation,a.expectation_sha256,a.raw_sha256]):raise ValueError("strict requires raw .jfr + external expectation hash + raw hash, never pre-decoded JSON")
        if a.expected!=N:raise ValueError("strict requires exactly 6000 events")
        if check_path(a.path).suffix!=".jfr" or sha_file(a.path)!=digest(a.raw_sha256):raise ValueError("raw JFR hash mismatch")
        e=strict_json(a.expectation,a.expectation_sha256);expectations(e)
    elif any([a.expectation,a.expectation_sha256,a.raw_sha256]):raise ValueError("external pins only accepted in strict mode")
    if a.json: obj=json.loads(check_path(a.path).read_text())
    else: obj=json.loads(subprocess.check_output(["jfr","print","--json","--events",",".join([NATIVE,HEAP,EXACT]),str(check_path(a.path).resolve())]))
    out=parse(obj["recording"]["events"],a.expected,a.strict,e if a.strict else None)
    if a.strict:
        if sha_file(a.path)!=a.raw_sha256:raise ValueError("raw JFR changed during decoding")
        out["rawSha256"]=a.raw_sha256;out["expectationSha256"]=a.expectation_sha256
    print(json.dumps(out,indent=2,allow_nan=False))
if __name__=="__main__":
    try: main()
    except (KeyError,ValueError,TypeError,AttributeError,OverflowError,OSError,InvalidOperation,subprocess.CalledProcessError) as e:
        print("INVALID CAPTURE:",e,file=sys.stderr);sys.exit(2)
