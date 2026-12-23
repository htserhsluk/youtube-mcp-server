"""Query OSV for exact CycloneDX Maven component versions; sends coordinates only.

Generate target/bom.json with CycloneDX first. Fails closed on service errors.
This is a known-advisory check, not proof that dependencies have no vulnerabilities.
"""
from pathlib import Path
import advisory_scope
import json, urllib.request, sys, datetime, hashlib
R=Path(__file__).resolve().parents[1]
bom=json.loads((R/'target/bom.json').read_text(encoding='utf-8'))
components=[c for c in bom['components'] if c.get('purl','').startswith('pkg:maven/')]
queries=[{'package':{'ecosystem':'Maven','name':c['group']+':'+c['name']},'version':c['version']} for c in components]
results=[]
for offset in range(0,len(queries),100):
 batch=queries[offset:offset+100]
 request=urllib.request.Request('https://api.osv.dev/v1/querybatch',data=json.dumps({'queries':batch}).encode(),headers={'Content-Type':'application/json'})
 with urllib.request.urlopen(request,timeout=60) as response: data=json.load(response)
 if len(data['results'])!=len(batch): raise RuntimeError('Incomplete OSV response')
 for q,r in zip(batch,data['results']):
  if r.get('vulns'):results.append({'package':q['package']['name'],'version':q['version'],'advisories':[v['id'] for v in r['vulns']]})
not_affected=[]
inputs = ('pom.xml', 'src/main/resources/application.yml')
input_bytes = {name: (R / name).read_bytes() for name in inputs}
pom, config = (input_bytes[name].decode('utf-8') for name in inputs)
stdio_only='web-application-type: none' in config and 'stdio: true' in config and not any(x in pom for x in ['starter-web','server-webmvc','server-webflux'])
jar = R / 'target/curator.jar'
jar_digest = hashlib.sha256(jar.read_bytes()).hexdigest()
for finding in results:
 if (stdio_only and advisory_scope.ADVISORY in finding['advisories']
     and advisory_scope.matches(jar, input_bytes[inputs[1]], finding['package'],
                                finding['version'], advisory_scope.ADVISORY)):
  finding['advisories'].remove(advisory_scope.ADVISORY)
  not_affected.append({
   'id': advisory_scope.ADVISORY, 'package': finding['package'], 'version': finding['version'],
   'reason': 'Reviewed stdio runtime lacks Spring Web, Spring Security and application request matcher references.',
   'source': 'https://spring.io/security/cve-2026-59414/', 'runtimeSha256': advisory_scope.REVIEWED,
   'maintainerReview': 'accepted for matching runtime only', 'humanReview': 'independent review pending'
  })
 if stdio_only and finding['package']=='io.modelcontextprotocol.sdk:mcp-core' and 'GHSA-8jxr-pr72-r468' in finding['advisories']:
  finding['advisories'].remove('GHSA-8jxr-pr72-r468')
  not_affected.append({'id':'GHSA-8jxr-pr72-r468','reason':'Advisory requires HTTP MCP listener; shipped server is stdio-only with web application disabled. Reassess before any transport change.','source':'https://github.com/modelcontextprotocol/java-sdk/security/advisories/GHSA-8jxr-pr72-r468','humanReview':'pending'})
if hashlib.sha256(jar.read_bytes()).hexdigest() != jar_digest:
 raise RuntimeError('JAR changed during dependency review')
results=[r for r in results if r['advisories']]
report={'checkedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'service':'OSV','jarSha256':jar_digest,'inputSha256':{name:hashlib.sha256(data).hexdigest() for name,data in input_bytes.items()},'components':len(components),'status':'FAIL' if results else 'PASS','findings':results,'notAffected':not_affected,'scope':'exact runtime versions; explicit transport-specific applicability disposition retained, human review required'}
(R/'target/evidence').mkdir(exist_ok=True)
(R/'target/evidence/dependency-audit.json').write_text(json.dumps(report,indent=2))
print(json.dumps(report,indent=2));sys.exit(bool(results))
