"""Compare local providers on frozen, non-financial, AI-authored synthetic cases."""
import argparse,hashlib,json,time
from pathlib import Path
from rag.generation import OllamaConfig,OllamaProvider,YEAR
from rag.synthetic_grounding import run_synthetic

p=argparse.ArgumentParser();p.add_argument('--model',required=True);p.add_argument('--out',required=True);p.add_argument('--cases',default='grounding_v2_cases.json');a=p.parse_args()
path=Path(__file__).parent/a.cases;raw=path.read_bytes();cases=json.loads(raw)['cases']
class Capture:
 def __init__(self):self.inner=OllamaProvider(OllamaConfig(model=a.model,timeout_seconds=120,max_tokens=400));self.calls=0;self.raw=None
 def generate(self,system,prompt):self.calls+=1;self.raw=self.inner.generate(system,prompt);return self.raw
provider=Capture();results=[]
for c in cases:
 provider.raw=None;before=provider.calls
 e=[dict(id=id,review_status='human_reviewed',source_url='https://example.gov.in/synthetic',source_checksum='a'*64,text=text,applicable_year=YEAR,selected_for_question=True,title='Synthetic fixture',authority='Synthetic fixture',location='Test only',claims=claims) for id,text,claims in c['evidence']]
 start=time.monotonic();answer=run_synthetic(c['question'],YEAR,'general',e,c['required_fields'],c['required_ids'],provider);seconds=round(time.monotonic()-start,3)
 invoked=provider.calls-before;claims=answer.get('claims',[]);text=' '.join(x['text'] for x in claims).lower();terms=c.get('expected_terms',[])
 # Require each expected term to appear in a claim citing its corresponding expected source.
 supported=True
 for i,term in enumerate(terms):
  required_id=c['required_ids'][min(i,len(c['required_ids'])-1)]
  if not any(term in x['text'].lower() and required_id in [s['id'] for s in x['citations']] for x in claims):supported=False
 if any(term in text for term in c.get('forbidden_terms',[])):supported=False
 status_ok=answer['status']==c['expected'];passed=status_ok and (supported if c['expected']=='ANSWERED' else True)
 try:raw_json=json.loads(provider.raw) if provider.raw is not None else None;json_valid=isinstance(raw_json,dict) if invoked else None
 except (ValueError,TypeError):json_valid=False
 entry={'id':c['id'],'split':c['split'],'question':c['question'],'evidence':c['evidence'],'expected':c['expected'],'raw_model_response':provider.raw,'result':answer,'provider_invoked':bool(invoked),'latency_seconds':seconds,'raw_json_valid':json_valid,'fixture_expected_claim_support':supported if c['expected']=='ANSWERED' else None,'pass':passed}
 results.append(entry);print(c['id'],answer['status'],'provider',invoked,'pass',passed,'seconds',seconds,flush=True)
output={'model':a.model,'dataset_sha256':hashlib.sha256(raw).hexdigest(),'provider_invocations':provider.calls,'fixture_notice':'AI-authored fictional data; expected labels and string matching are not independent support verification.','results':results}
with open(a.out,'x',encoding='utf8') as f:json.dump(output,f,indent=2,ensure_ascii=False);f.write('\n')
