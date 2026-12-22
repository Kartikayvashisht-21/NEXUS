import os,json,pathlib,urllib.request,re,difflib
def change(source, edits):
    if type(edits)!=list or not 1<=len(edits)<=8: raise ValueError('Expected 1-8 edits')
    result=source
    for e in edits:
        a,b=e['old'],e['new']
        if not a.strip() or result.count(a)!=1 or a==b or len(b)>5000: raise ValueError('Ambiguous or invalid change')
        result=result.replace(a,b,1)
    if result==source: raise ValueError('Empty change')
    return result
def generate(source,task):
    model=os.environ['MODEL']
    if not re.fullmatch('gemini-[a-zA-Z0-9.-]+',model): raise ValueError('Invalid Gemini model')
    prompt='Edit only this Android Java 8 file. No new permissions, libraries, remote services, credential changes or shell commands. Return a JSON array of exact unique substring replacements, each with old and new strings. Keep edits small. Task: '+task+'\nSource:\n'+source
    data={'contents':[{'parts':[{'text':prompt}]}],'generationConfig':{'responseMimeType':'application/json'}}
    req=urllib.request.Request('https://generativelanguage.googleapis.com/v1beta/models/'+model+':generateContent',json.dumps(data).encode(),{'Content-Type':'application/json','x-goog-api-key':os.environ['GEMINI_API_KEY']})
    with urllib.request.urlopen(req,timeout=90) as r:
        return json.loads(json.load(r)['candidates'][0]['content']['parts'][0]['text'])
if __name__=='__main__':
    p=pathlib.Path('Main.java')
    source=p.read_text()
    edits=generate(source,os.environ['TASK']) if os.getenv('TASK','').strip() else [{'old':'NEXUS  /  Developer tools','new':'NEXUS  /  Test build'}]
    result=change(source,edits)
    pathlib.Path('review.patch').write_text(''.join(difflib.unified_diff(source.splitlines(True),result.splitlines(True),'a/aris-lite/Main.java','b/aris-lite/Main.java')))
    p.write_text(result)
