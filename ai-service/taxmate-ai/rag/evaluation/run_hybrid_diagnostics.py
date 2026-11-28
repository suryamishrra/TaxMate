"""Exploratory literal matches only; not independent relevance judgments."""
import json,sys,time
from pathlib import Path
from rag.knowledge import YEAR,embedder
from rag.hybrid import retrieve
rows=json.loads((Path(__file__).parent/'tuning.json').read_text());model=embedder()
for method in ('dense','lexical','hybrid'):
 start=time.perf_counter();hit=0
 for row in rows:
  r=retrieve(sys.argv[1],row['question'],YEAR,model,method)
  ranks=[i+1 for i,e in enumerate(r['evidence']) if row['expected_literal'] in e['text'].lower()]
  hit+=bool(ranks);print(method,row['id'],ranks[0] if ranks else 'MISS')
 print(method,'literal-hit@5',hit,'/',len(rows),'elapsed_seconds',round(time.perf_counter()-start,3))
print('unsupported-year',retrieve(sys.argv[1],'section 87A','FY_2024_25',model)['status'])
