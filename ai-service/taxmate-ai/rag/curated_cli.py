"""Offline pending-review evidence staging and research index."""
import argparse,json
from pathlib import Path
from .curated_evidence import prepare,index_records,retrieve
from .knowledge import embedder
p=argparse.ArgumentParser();p.add_argument('operation',choices=['stage','index','search']);p.add_argument('--source',default='rag/data/itr1-ay2026-27-validation.pdf');p.add_argument('--records',default='rag/curated/itr1_pending.json');p.add_argument('--db');p.add_argument('--query');p.add_argument('--year',default='FY_2025_26');p.add_argument('--research-pending',action='store_true');p.add_argument('--method',choices=['dense','lexical','hybrid'],default='dense');a=p.parse_args()
if a.operation=='stage':
 print(json.dumps(prepare(a.source),ensure_ascii=False,indent=2))
elif a.operation=='index':
 if not a.db:p.error('--db required')
 print(json.dumps({'indexed':index_records(json.loads(Path(a.records).read_text()),a.source,a.db,embedder())}))
else:
 if not a.db or not a.query:p.error('--db and --query required')
 print(json.dumps(retrieve(a.db,a.query,a.year,embedder(),a.method,a.research_pending),ensure_ascii=False,indent=2))
