"""Summarize synthetic results; fixture string checks are not semantic verification."""
import json,sys
from statistics import mean

def summary(path):
 data=json.load(open(path));allrows=data['results'];out={}
 for split in sorted({x['split'] for x in allrows}):
  rows=[r for r in allrows if r['split']==split];called=[r for r in rows if r['provider_invoked']];answered=[r for r in rows if r['result']['status']=='ANSWERED'];abstain=[r for r in rows if r['expected']!='ANSWERED']
  syntax=sum(r['raw_json_valid'] is True for r in called);valid=sum(r['result']['origin']=='provider' for r in called)
  citation_valid=0
  for r in called:
   try:
    payload=json.loads(r['raw_model_response']);known={x[0] for x in r['evidence']};claims=payload.get('claims',[])
    if claims and all(isinstance(c.get('evidence_ids'),list) and c['evidence_ids'] and set(c['evidence_ids'])<=known for c in claims):citation_valid+=1
   except (ValueError,TypeError,AttributeError,KeyError):pass
  out[split]={'n':len(rows),'provider_invocations':len(called),'raw_json_valid':f'{syntax}/{len(called)}','contract_accepted':f'{valid}/{len(called)}','known_citation_ids_on_raw_claims':f'{citation_valid}/{len(called)}','fixture_expected_behavior_pass':f"{sum(r['pass'] for r in rows)}/{len(rows)}",'correct_expected_abstention':f"{sum(r['result']['status']==r['expected'] for r in abstain)}/{len(abstain)}",'incorrect_returned_answers_by_fixture_checks':f"{sum(not r['pass'] for r in answered)}/{len(answered)}",'first_invocation_seconds':called[0]['latency_seconds'] if called else None,'subsequent_mean_seconds':round(mean(r['latency_seconds'] for r in called[1:]),3) if len(called)>1 else None}
 return {'model':data['model'],'dataset_sha256':data['dataset_sha256'],'splits':out}
for path in sys.argv[1:]:print(json.dumps(summary(path),ensure_ascii=False))
