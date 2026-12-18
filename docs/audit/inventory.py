#!/usr/bin/env python3
"""Generate reproducible Phase 0 inventory from an untouched pinned checkout.
Usage: python3 inventory.py /path/to/OpenPhoneUse /path/to/output.tsv
"""
import csv, sys, pathlib, subprocess, re, collections
root=pathlib.Path(sys.argv[1]).resolve()
out=pathlib.Path(sys.argv[2])
prefix="app/src/main/java/com/phoneuse/"
excluded={'assist','connectors','files','mcp','memory','phone','proactive','routine','today','understand','voice','widget'}
direct={'model','security','screen','i18n','risk'}
agent_keep={'ActionFact','DeviceController','MarkLayout','ModelRetry','PointRisk','RiskJudge','ScreenJournal','ScreenWatch','StepObservations','StepTimings','ToolArgs','ToolModule','ToolSchema','TwoFingerGesture','UserGate'}
agent_exclude={'ConnectorTools','ControlsModule','DeviceInfoModule','FileModule','FixedSend','MemoryModule','MessagingModule','PeopleModule','PhoneModule','PhoneToolSpecs','RouteRecorder','RouteReplay','RoutineModule'}
def classify(path):
    if path.startswith(prefix):
        tail=path[len(prefix):]; area=tail.split('/')[0]; stem=pathlib.Path(path).stem
        if area in direct:return 'retain-candidate', 'existing '+area+' infrastructure; verify dependencies'
        if area in excluded:return 'exclude-from-MVP', 'unrelated or broader data/action surface; keep baseline history'
        if area=='agent':
            if stem in agent_keep:return 'retain-candidate','existing UI agent mechanics'
            if stem in agent_exclude:return 'exclude-from-MVP','noncoding tool or route feature'
        if area=='app' and stem in {'ModelBackend','ModelProviders','ModelUpgrade','CompatibleEndpoints','PlanPause','RunSlot'}:return 'retain-candidate','existing model/run infrastructure'
        if area=='ui' and tail.startswith('ui/theme/'):return 'adapt','theme with original branding'
        return 'adapt','scope, dependency, identity or lifecycle review'
    if path.startswith('app/src/test/'):return 'retain-test','baseline suite; adapt assertions if intentionally changing behavior'
    if path.startswith('app/src/main/res/'):
        if any(x in path for x in ('ic_launcher','ic_stat_phoneuse','widget_','launcher_touch')):return 'exclude-from-MVP','upstream branding/widget assets; replace independently'
        return 'adapt','review resource usage, permissions and branding'
    if path in ('LICENSE','CITATION.cff'):return 'retain-notice','preserve attribution'
    if path.startswith('gradle/') or path in ('gradlew','gradlew.bat','settings.gradle.kts','build.gradle.kts','gradle.properties','app/build.gradle.kts','app/proguard-rules.pro','app/src/main/AndroidManifest.xml'):return 'adapt','preserve baseline then review toolchain or permissions'
    if path.startswith('docs/') or path.startswith('bench/') or path.startswith('.github/') or path.startswith('README'):return 'exclude-from-MVP','upstream documentation, CI, benchmark or promo; not product source'
    return 'review','metadata; preserve history, no automatic import'
rows=[]; summary=collections.Counter(); ploc=collections.Counter(); tloc=collections.Counter(); pcounts=collections.Counter(); test_files=0; annotations=0
for raw in subprocess.check_output(['git','ls-files','--stage','-z'],cwd=root).split(b'\0'):
    if not raw:continue
    meta, rawpath=raw.split(b'\t',1); mode,sha,stage=meta.decode().split(); name=rawpath.decode()
    data=(root/name).read_bytes(); cat,why=classify(name)
    src=name.endswith(('.kt','.kts','.py','.java'))
    iskt=name.endswith('.kt')
    lines=len(data.splitlines()) if src else 0
    text=data.decode('utf-8',errors='replace') if src else ''
    nonblank=sum(bool(x.strip()) for x in text.splitlines()) if src else 0
    deps=sorted(set(re.findall(r'^import com\.phoneuse\.([A-Za-z_][\w]*)',text,re.M)))
    rows.append([name,sha,len(data),lines if src else '',nonblank if src else '',cat,','.join(deps),why])
    summary[cat]+=1
    if name.startswith(prefix) and iskt:ploc[cat]+=lines;pcounts[cat]+=1
    if name.startswith('app/src/test/') and iskt:tloc[cat]+=lines;test_files+=1;annotations+=len(re.findall(r'(?m)^\s*@Test\b',text))
with out.open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f,delimiter='\t',lineterminator='\n');w.writerow(['path','git_blob_sha','bytes','physical_source_lines','nonblank_source_lines','candidate_disposition','internal_import_packages','reason']);w.writerows(rows)
print('Tracked files:',len(rows))
print('All-file categories:',dict(summary))
print('Production Kotlin files:',dict(pcounts),'total',sum(pcounts.values()))
print('Production Kotlin physical lines:',dict(ploc),'total',sum(ploc.values()))
print('Test Kotlin files:',test_files,'physical lines:',sum(tloc.values()),'@Test annotations (lexical):',annotations)
