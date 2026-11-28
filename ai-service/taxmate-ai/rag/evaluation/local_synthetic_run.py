"""Real local-model diagnostic with fictional fixtures. Never used by application runtime."""
import argparse, json, time
from pathlib import Path
from rag.generation import (OllamaConfig,OllamaProvider,ProviderError,SYSTEM,_format_prompt,_parse_answer)

p=argparse.ArgumentParser();p.add_argument('--model',required=True);p.add_argument('--out',required=True);p.add_argument('--timeout',type=float,default=120);a=p.parse_args()
cases=json.loads((Path(__file__).parent/'local_synthetic_cases.json').read_text());provider=OllamaProvider(OllamaConfig(model=a.model,timeout_seconds=a.timeout,max_tokens=400));result=[]
for case in cases:
 records=[{'id':id,'review_status':'human_reviewed','source_url':'https://example.gov.in/synthetic','source_checksum':'a'*64,'text':text,'applicable_year':'FY_2025_26','selected_for_question':True,'title':'Fictional test fixture','authority':'Synthetic test only','location':'Test fixture'} for id,text in case['evidence']]
 start=time.monotonic();raw=None;parsed=None;error=None
 try:
  raw=provider.generate(SYSTEM,_format_prompt(case['question'],records))
  parsed=_parse_answer(raw,records)
  if parsed is None:parsed={'status':'insufficient_evidence','answer':None,'citations':[]}
 except ProviderError as exc:error=exc.code
 elapsed=round(time.monotonic()-start,3)
 item=dict(case,raw_model_response=raw,parsed_response=parsed,error=error,latency_seconds=elapsed)
 result.append(item);print(case['id'],json.dumps({'latency_seconds':elapsed,'raw':raw,'status':parsed.get('status') if parsed else error},ensure_ascii=False),flush=True)
Path(a.out).write_text(json.dumps({'model':a.model,'fixture_notice':'All evidence is fictional, isolated and not an approved source.','results':result},ensure_ascii=False,indent=2)+'\n')
