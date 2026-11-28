"""Experimental offline index and search. Outputs are not verified tax evidence."""
import argparse,json
from .knowledge import embedder,YEAR
from .hybrid import create_index,retrieve
p=argparse.ArgumentParser();p.add_argument('operation',choices=['index','search']);p.add_argument('--db',required=True);p.add_argument('--source');p.add_argument('--query');p.add_argument('--year',default=YEAR);p.add_argument('--method',choices=['dense','lexical','hybrid'],default='hybrid');a=p.parse_args()
m=embedder()
if a.operation=='index':
    if not a.source:p.error('--source required')
    print(json.dumps(create_index(a.source,a.db,m),ensure_ascii=False,indent=2))
else:
    if not a.query:p.error('--query required')
    print(json.dumps(retrieve(a.db,a.query,a.year,m,a.method),ensure_ascii=False,indent=2))
