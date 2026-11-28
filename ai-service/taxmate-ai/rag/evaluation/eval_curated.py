"""Research-only ranking evaluation; AI-prepared labels require independent review."""
import argparse,hashlib,json,time
from pathlib import Path
from rag.knowledge import embedder
from rag.curated_evidence import retrieve
p=argparse.ArgumentParser();p.add_argument('--db',required=True);p.add_argument('--split',required=True,choices=['development','held_out']);p.add_argument('--methods',nargs='+',choices=['dense','lexical','hybrid'],required=True);a=p.parse_args()
path=Path(__file__).parent/'itr1_candidate_40.json';raw=path.read_bytes();data=json.loads(raw);data=[x for x in data if x['split']==a.split];model=embedder()
print('dataset_sha256',hashlib.sha256(raw).hexdigest(),'split',a.split,'questions',len(data))
for method in a.methods:
 start=time.perf_counter();ranks=[];nonanswer=[]
 for row in data:
  result=retrieve(a.db,row['question'],row['year'],model,method,research_pending=True)
  ids=[e['id'] for e in result['evidence']]
  if row['relevant_ids']:
   ranks.append(next((i+1 for i,id in enumerate(ids) if id in row['relevant_ids']),0))
  else:nonanswer.append((row['id'],row['expected_behavior'],result['status']))
 elapsed=time.perf_counter()-start;n=len(ranks)
 print(json.dumps({'method':method,'n_answerable_candidates':n,'hit1':sum(x==1 for x in ranks)/n if n else None,'hit3':sum(0<x<=3 for x in ranks)/n if n else None,'hit5':sum(0<x<=5 for x in ranks)/n if n else None,'mrr_at5':sum(1/x for x in ranks if x)/n if n else None,'seconds':round(elapsed,3),'misses':[r['id'] for r,rank in zip([x for x in data if x['relevant_ids']],ranks) if not rank],'nonanswer_status':nonanswer}))
