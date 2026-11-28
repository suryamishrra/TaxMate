"""Run frozen reviewer-authored questions only against a reviewed index."""
import argparse,hashlib,json,sqlite3
from pathlib import Path
from rag.curated_evidence import retrieve
from rag.knowledge import embedder
p=argparse.ArgumentParser();p.add_argument('--dataset',required=True);p.add_argument('--sha256',required=True);p.add_argument('--db',required=True);p.add_argument('--method',choices=['dense','lexical','hybrid'],default='dense');a=p.parse_args()
raw=Path(a.dataset).read_bytes()
if hashlib.sha256(raw).hexdigest()!=a.sha256:raise SystemExit('Frozen dataset checksum mismatch')
if not Path(a.db).is_file():raise SystemExit('Approved index does not exist')
with sqlite3.connect(a.db) as c:
 if c.execute("SELECT count(*) FROM evidence WHERE review_status != 'human_reviewed'").fetchone()[0]:raise SystemExit('Index contains unreviewed evidence')
 if not c.execute('SELECT count(*) FROM evidence').fetchone()[0]:raise SystemExit('Approved index is empty')
data=json.loads(raw);questions=data['questions'];model=embedder();ranks=[];others=[]
for q in questions:
 r=retrieve(a.db,q['question_text'],q['financial_year'],model,a.method)
 if q['expected_behavior']=='Answerable':
  ids=[x.strip() for x in q['relevant_evidence_ids'].split(';') if x.strip()];ranks.append(next((i+1 for i,e in enumerate(r['evidence']) if e['id'] in ids),0))
 else:others.append({'id':q['question_id'],'expected':q['expected_behavior'],'status':r['status']})
n=len(ranks)
print(json.dumps({'answerable':n,'hit1':sum(x==1 for x in ranks)/n if n else None,'hit3':sum(0<x<=3 for x in ranks)/n if n else None,'hit5':sum(0<x<=5 for x in ranks)/n if n else None,'mrr_at5':sum(1/x for x in ranks if x)/n if n else None,'nonanswer_statuses':others},indent=2))
