"""Source-linked evidence staging and research-only indexing; not legal review."""
import hashlib,json,math,re,sqlite3
from pathlib import Path
from .knowledge import MODEL,REVISION,YEAR
from .hybrid import inspect_pdf,tokens

SOURCE_ID='cbdt-itr1-ay2026-27-validation-v1'
URL='https://www.incometax.gov.in/iec/foportal/sites/default/files/2026-05/CBDT_e-Filing_ITR%201_Validation%20Rules_AY%202026-27.pdf'
CHECKSUM='fd0e447af6c0a6ed43c29697722c4d469f42d5e7a0bad54e21bd4600803a100a'
SPEC=[(10,104,'prepaid'),(10,110,'advance_tax'),(10,111,'self_assessment'),(10,112,'old_standard_deduction'),(10,113,'tds'),(14,189,'regime_election'),(14,190,'regime_election'),(14,192,'old_87a'),(16,215,'new_standard_deduction')]

def normalize(s):return ' '.join(s.split())

def prepare(path):
 raw=Path(path).read_bytes()
 if hashlib.sha256(raw).hexdigest()!=CHECKSUM:raise ValueError('Source checksum does not match curated source')
 pages=inspect_pdf(path);out=[]
 for page,no,topic in SPEC:
  text=pages[page-1]['text'];m=re.search(r'(?<!\d)'+str(no)+r'\.\s*(.*?)(?=\s*'+str(no+1)+r'\.)',text,re.S)
  if not m:raise ValueError(f'Cannot locate complete row {no}')
  original=normalize(m.group(1))
  out.append({'id':f'itr1-2026-row-{no}','source_id':SOURCE_ID,'title':'ITR 1 – Validation Rules for AY 2026-27, Version 1.0','authority':'Central Board of Direct Taxes, e-Filing Project','url':URL,'source_type':'filing validation guidance','publication_date':'2026-05-15','effective_dates':None,'financial_year':YEAR,'assessment_year':'2026-27','page':page,'section':f'Validation rule {no}','provision':{'old_standard_deduction':'16(ia)','new_standard_deduction':'16(ia)','old_87a':'87A','regime_election':'139'}.get(topic),'topic':topic,'original_passage':original,'normalized_text':original,'extraction_method':'pdf text extraction with AI visual inspection; no human review','review_status':'pending_human_review','source_checksum':CHECKSUM,'retrieved_date':'2026-11-26','taxpayer_conditions':'See the cited validation row; complete eligibility requires independent review.','exceptions':'Not independently established; check the underlying legislation and guidance.'})
 return out

def validate_records(records, source_path):
 original={x['id']:x for x in prepare(source_path)};seen=set()
 for r in records:
  if r.get('id') in seen:raise ValueError('Duplicate evidence ID')
  seen.add(r.get('id'))
  expected=original.get(r.get('id'))
  if not expected or any(r.get(k)!=v for k,v in expected.items()):raise ValueError('Evidence does not match source or review status')
 return records

def index_records(records,source_path,db,model):
 validate_records(records,source_path)
 for r in records:
  if len(model.tokenizer.encode(r['normalized_text'],add_special_tokens=True,truncation=False))>model.max_seq_length:raise ValueError('Evidence exceeds embedding limit')
 vectors=model.encode([r['normalized_text'] for r in records],normalize_embeddings=True,show_progress_bar=False)
 if len(vectors)!=len(records) or any(len(v)!=384 or not all(math.isfinite(float(x)) for x in v) for v in vectors):raise ValueError('Invalid embedding')
 with sqlite3.connect(db) as c:
  c.execute('CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY,value TEXT NOT NULL)')
  c.execute('CREATE TABLE IF NOT EXISTS evidence(id TEXT PRIMARY KEY,year TEXT,review_status TEXT,record TEXT,vector TEXT)')
  c.execute('CREATE VIRTUAL TABLE IF NOT EXISTS evidence_fts USING fts5(id UNINDEXED,text)')
  meta=dict(c.execute('select key,value from meta'));version=MODEL+'@'+REVISION
  if meta and meta.get('model')!=version:raise ValueError('Embedding model mismatch')
  for r,v in zip(records,vectors):
   c.execute('INSERT OR REPLACE INTO evidence VALUES(?,?,?,?,?)',(r['id'],r['financial_year'],r['review_status'],json.dumps(r),json.dumps([float(x) for x in v])))
   c.execute('DELETE FROM evidence_fts WHERE id=?',(r['id'],))
   c.execute('INSERT INTO evidence_fts VALUES(?,?)',(r['id'],r['normalized_text']))
  c.execute('INSERT OR REPLACE INTO meta VALUES(?,?)',('model',version))
 return len(records)

def retrieve(db,query,year,model,method='hybrid',research_pending=False,k=5):
 if year!=YEAR:return {'status':'unsupported_year','evidence':[]}
 if not query or not tokens(query) or re.fullmatch(r'\s*what\s+is\s+my\s+tax\s*[?!.]*\s*',query,re.I):return {'status':'ambiguous','evidence':[]}
 if method not in ('dense','lexical','hybrid') or not 1<=k<=20:raise ValueError('Invalid retrieval options')
 if not Path(db).is_file():return {'status':'no_evidence','evidence':[]}
 with sqlite3.connect(db) as c:
  if dict(c.execute('SELECT key,value FROM meta')).get('model')!=MODEL+'@'+REVISION:raise ValueError('Embedding model mismatch')
  # Pending records are visible only to an explicit offline research experiment.
  rows=c.execute('SELECT id,record,vector FROM evidence WHERE year=? AND (? OR review_status=?)',(year,int(research_pending),'human_reviewed')).fetchall()
  expression=' OR '.join('"'+x+'"' for x in dict.fromkeys(tokens(query)))
  lex=c.execute('SELECT f.id,bm25(evidence_fts) FROM evidence_fts f JOIN evidence e ON e.id=f.id WHERE evidence_fts MATCH ? AND e.year=? AND (? OR e.review_status=?) ORDER BY bm25(evidence_fts)',(expression,year,int(research_pending),'human_reviewed')).fetchall()
 if not rows:return {'status':'insufficient_evidence','evidence':[]}
 dense=[]
 if method!='lexical':
  q=model.encode([query],normalize_embeddings=True)[0]
  if len(q)!=384:raise ValueError('Embedding dimension mismatch')
  for id,record,v in rows:
   v=json.loads(v)
   if len(v)!=384:raise ValueError('Embedding dimension mismatch')
   dense.append((id,sum(float(a)*float(b) for a,b in zip(q,v))))
  dense.sort(key=lambda x:(-x[1],x[0]))
 scores={};rankings=[dense] if method=='dense' else [lex] if method=='lexical' else [dense,lex]
 for ranking in rankings:
  for rank,(id,_) in enumerate(ranking,1):scores[id]=scores.get(id,0)+1/(60+rank)
 data={id:json.loads(rec) for id,rec,_ in rows};ranked=sorted(scores,key=lambda id:(-scores[id],id))[:k]
 return {'status':'insufficient_evidence','evidence':[dict(data[id],rank=i+1,ranking_score=scores[id]) for i,id in enumerate(ranked)],'notice':'Research evidence is pending human review and is not generation-ready.'}
