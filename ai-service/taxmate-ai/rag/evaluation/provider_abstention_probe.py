"""Provider-only synthetic abstention probe; no application runtime access."""
import argparse,json,time
from rag.generation import OllamaProvider,OllamaConfig,ProviderError
from rag.synthetic_grounding import SYSTEM_V2,parse_v2
p=argparse.ArgumentParser();p.add_argument('--model',required=True);p.add_argument('--out',required=True);a=p.parse_args()
e={'id':'fixture','title':'Synthetic fixture','authority':'Synthetic','source_url':'https://example.gov.in/test','location':'Synthetic'}
provider=OllamaProvider(OllamaConfig(model=a.model,timeout_seconds=120));start=time.monotonic();raw=provider.generate(SYSTEM_V2,json.dumps({'question':'What is the kite maker name?','evidence':[{'id':'fixture','text':'The paper kite is blue. The maker name is not known.'}]}));elapsed=round(time.monotonic()-start,3)
try:result=parse_v2(raw,[e])
except ProviderError as ex:result={'status':ex.code}
output={'model':a.model,'question':'What is the kite maker name?','evidence':'The paper kite is blue. The maker name is not known.','raw':raw,'result':result,'latency_seconds':elapsed,'note':'Provider-only synthetic probe; deterministic gate would normally block this question.'}
with open(a.out,'x',encoding='utf8') as f:json.dump(output,f,indent=2);f.write('\n')
print(json.dumps({'model':a.model,'status':result['status'],'seconds':elapsed}))
