import argparse
import json
from .knowledge import embedder, index, search, YEAR

parser = argparse.ArgumentParser(description='Offline, local-development tax knowledge indexing and retrieval')
parser.add_argument('operation', choices=['index','search'])
parser.add_argument('--db', required=True)
parser.add_argument('--source')
parser.add_argument('--query')
parser.add_argument('--year', default=YEAR)
args = parser.parse_args()
model = embedder()
if args.operation == 'index':
    if not args.source: parser.error('--source is required')
    print(json.dumps({'chunks':index(args.source,args.db,model)}))
else:
    if not args.query: parser.error('--query is required')
    print(json.dumps(search(args.db,args.query,args.year,model),ensure_ascii=False,indent=2))
