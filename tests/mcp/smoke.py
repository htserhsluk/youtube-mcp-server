"""Small bounded protocol smoke probe. Full E2E uses the maintained Java MCP SDK."""
import json, os, queue, subprocess, threading, time
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]

def check_catalog(request, resources):
    expected = {"youtube-intelligence://" + key for key in
                ("about", "limitations", "ranking-method", "quota-policy", "playlist-policy")}
    if len(resources) != len(expected) or {r["uri"] for r in resources} != expected:
        raise AssertionError("Unexpected resource catalog")
    for i, uri in enumerate(sorted(expected), start=5):
        contents = request(i, "resources/read", {"uri": uri}).get("contents", [])
        if not contents or contents[0].get("uri") != uri or not contents[0].get("text", "").strip():
            raise AssertionError("Missing or mismatched resource")
    name = "video_to_playlist_guidance"
    prompts = request(10, "prompts/list", {})["prompts"]
    if [p["name"] for p in prompts] != [name]:
        raise AssertionError("Unexpected prompt catalog")
    messages = request(11, "prompts/get", {"name": name, "arguments": {}})["messages"]
    if not messages or "human CLI approval" not in messages[0]["content"].get("text", ""):
        raise AssertionError("Missing approval instruction in playlist prompt")

def smoke(command=None, timeout=45):
    jdk=next((ROOT/'.tools').glob('jdk-21*'),None)
    java=str(jdk/'bin/java.exe') if jdk else str(Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name=='nt' else 'java'))
    env=dict(os.environ, CURATOR_MODE='fixture')
    if not env.get('DB_PASSWORD'):
        env['DB_PASSWORD']=(ROOT/'.local/db-password').read_text().strip()
    events=queue.Queue()
    stderr=[]
    launch=command or [java,'-Djdk.net.unixdomain.tmpdir='+os.environ.get('CURATOR_SOCKET_DIR',str(ROOT/'target')),'-jar',str(ROOT/'target/curator.jar'),'mcp']
    process=subprocess.Popen(launch,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True,encoding='utf-8',env=env,cwd=ROOT)
    def stdout():
        for line in process.stdout: events.put(line)
        events.put(None)
    def diagnostics():
        for line in process.stderr: stderr.append(line)
    readers=[threading.Thread(target=fn,daemon=True) for fn in (stdout,diagnostics)]
    for thread in readers: thread.start()
    def send(data): process.stdin.write(json.dumps(data)+'\n');process.stdin.flush()
    def request(i,method,params):
        send({'jsonrpc':'2.0','id':i,'method':method,'params':params})
        until=time.monotonic()+timeout
        while time.monotonic()<until:
            try: line=events.get(timeout=max(.1,until-time.monotonic()))
            except queue.Empty: raise TimeoutError(method) from None
            if line is None: raise RuntimeError("MCP server exited during "+method)
            result=json.loads(line)  # any non-protocol stdout is a failing test
            if result.get('id')==i:
                if 'error' in result: raise AssertionError(result['error'])
                return result['result']
        raise TimeoutError(method)
    try:
        init=request(1,'initialize',{'protocolVersion':'2025-06-18','capabilities':{},'clientInfo':{'name':'local-check-smoke','version':'1.0'}})
        send({'jsonrpc':'2.0','method':'notifications/initialized'})
        tools=request(2,'tools/list',{})
        assert 'get_quota_status' in [t['name'] for t in tools['tools']]
        resources=request(3,'resources/list',{})
        check_catalog(request, resources['resources'])
        result=request(4,'tools/call',{'name':'get_quota_status','arguments':{}})
        assert not result.get('isError'), result
        data=json.loads(result['content'][0]['text'])
        assert data['status']=='ok' and data['fixture'] is True
        process.stdin.close()
        assert process.wait(timeout=8)==0, 'MCP server did not exit successfully after stdin EOF'
        return {'status':'PASS','startServer':'PASS','initialize':'PASS','readOnlyTool':'PASS','protocolVersion':init['protocolVersion'],'tools':[t['name'] for t in tools['tools']],'resources':len(resources['resources']),'resourceReads':5,'approvalPrompt':'PASS','fixture':True}
    except Exception:
        safe=''.join(stderr).replace(env.get('DB_PASSWORD','unavailable'),'<redacted>')
        (ROOT/'target/smoke-stderr.txt').write_text(safe,encoding='utf-8')
        raise
    finally:
        try: process.stdin.close()
        except BrokenPipeError: pass
        if process.poll() is None: process.terminate()
        try: process.wait(timeout=5)
        except subprocess.TimeoutExpired: process.kill();process.wait(timeout=5)
        for thread in readers: thread.join(timeout=2)
        process.stdout.close()
        process.stderr.close()
if __name__=='__main__':
    result=smoke(); (ROOT/'target/evidence').mkdir(parents=True,exist_ok=True)
    (ROOT/'target/evidence/smoke.json').write_text(json.dumps(result,indent=2))
    print(json.dumps(result,indent=2))
