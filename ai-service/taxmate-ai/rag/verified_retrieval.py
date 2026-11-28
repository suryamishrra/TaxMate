"""Ledger-bound retrieval wrappers. Research-only stores must not be used directly at runtime."""
import json,sqlite3
from .review import load_candidates,load_reviews,approved

def current_approved(candidates,source,worksheet,ledger):
 records=load_candidates(candidates,source);reviews=load_reviews(worksheet,records)
 with open(ledger,encoding='utf-8') as f:data=json.load(f)
 if data.get('schema')!=1 or data.get('reviews')!=reviews:raise ValueError('Ledger does not match validated worksheet')
 return {r['id']:r for r in approved(records,reviews)}

def _check(rows,expected):
 if len(rows)!=len(expected):raise ValueError('Stale index')
 seen=set()
 for ident,year,status,record in rows:
  if ident in seen or ident not in expected:raise ValueError('Stale index')
  seen.add(ident)
  if isinstance(record,str):record=json.loads(record)
  if status!='human_reviewed' or year!=expected[ident]['financial_year'] or record!=expected[ident]:raise ValueError('Stale or modified record')
 if seen!=set(expected):raise ValueError('Stale index')

def check_postgres_manifest(conn,expected):
 from .pgvector_store import evidence_version,MODEL_VERSION
 row=conn.execute('SELECT version,model,evidence_count FROM taxmate_rag.authorization_manifest WHERE singleton=true').fetchone()
 version=evidence_version(list(expected.values()))
 if not row or row!=(version,MODEL_VERSION,len(expected)):raise ValueError('Stale or corrupted evidence manifest')
 return version

def sqlite_retrieve(db,query,year,model,*,candidates,source,worksheet,ledger,method='hybrid',k=5):
 from .curated_evidence import retrieve
 try:
  expected=current_approved(candidates,source,worksheet,ledger)
  with sqlite3.connect('file:'+str(db)+'?mode=ro',uri=True) as c: rows=c.execute('SELECT id,year,review_status,record FROM evidence').fetchall()
  _check(rows,expected)
  result=retrieve(db,query,year,model,method=method,k=k)
  for r in result.get('evidence',[]):
   clean={k:v for k,v in r.items() if k not in ('rank','ranking_score')}
   if clean!=expected.get(r.get('id')):raise ValueError('Modified retrieval result')
  if current_approved(candidates,source,worksheet,ledger)!=expected:raise ValueError('Ledger changed during retrieval')
  return result
 except (OSError,ValueError,KeyError,TypeError,sqlite3.Error,json.JSONDecodeError):return {'status':'invalid_or_stale_evidence','evidence':[]}

def postgres_retrieve(conn,query,year,model,*,candidates,source,worksheet,ledger,method='hybrid',k=5):
 from .pgvector_store import retrieve
 try:
  expected=current_approved(candidates,source,worksheet,ledger)
  rows=conn.execute('SELECT id,year,status,record FROM taxmate_rag.evidence').fetchall();_check(rows,expected);check_postgres_manifest(conn,expected)
  result=retrieve(conn,query,year,model,method=method,k=k)
  for r in result.get('evidence',[]):
   clean={k:v for k,v in r.items() if k not in ('rank','ranking_score')}
   if clean!=expected.get(r.get('id')):raise ValueError('Modified retrieval result')
  if current_approved(candidates,source,worksheet,ledger)!=expected:raise ValueError('Ledger changed during retrieval')
  return result
 except Exception:return {'status':'invalid_or_stale_evidence','evidence':[]}
