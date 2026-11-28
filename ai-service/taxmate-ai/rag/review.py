"""Trusted offline review workflow. Local filesystem access is the security boundary."""
import argparse,csv,datetime,hashlib,json,os,sqlite3,tempfile
from pathlib import Path
from .curated_evidence import validate_records
from .knowledge import MODEL,REVISION
from .guidance_candidates import prepare as prepare_guidance

FIELDS=['evidence_id','topic','official_source_url','page_or_section','original_excerpt','proposed_normalized_evidence','financial_year','taxpayer_conditions','exceptions','supplementary_sources','ai_review_findings','source_checksum','candidate_digest','financial_year_applicable','numerical_accuracy','conditions_exceptions_preserved','source_authority_assessment','reviewer_decision','reviewer_corrected_text','reviewer_comments','reviewer_identifier','review_date']
DECISIONS={'Pending','Approved','Correction required','Rejected'}

def digest(r):return hashlib.sha256(json.dumps(r,ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def load_candidates(path,source):
 records=json.loads(Path(path).read_text())
 if Path(path).name=='review_candidates_statutory_final.json':
  from .statutory_final import final_candidates
  base=load_candidates(Path(path).with_name('review_candidates_statutory.json'),source)
  expected=final_candidates(base.values())
  if records!=expected:raise ValueError('Final statutory candidates or sources changed; renew review')
  return {r['id']:r for r in records}
 if Path(path).name=='review_candidates_statutory.json':
  from .statutory import statutory_candidates
  base=load_candidates(Path(path).with_name('review_candidates_priority.json'),source)
  expected=statutory_candidates(base.values())
  if records!=expected:raise ValueError('Statutory candidates or sources changed; renew review')
  return {r['id']:r for r in records}
 if Path(path).name=='review_candidates_priority.json':
  from .priority import prioritized
  base=load_candidates(Path(path).with_name('review_candidates_corrected.json'),source)
  expected=prioritized(list(base.values()))
  if records!=expected:raise ValueError('Priority candidates or their original sources changed; renew review')
  return {r['id']:r for r in records}
 if Path(path).name=='review_candidates_corrected.json':
  from .corrections import corrected
  base=load_candidates(Path(path).with_name('review_candidates.json'),source)
  expected=list(corrected(base.values(),Path(source).parent))
  if records!=expected:raise ValueError('Corrected candidates, originals or supplementary sources changed; renew review')
  return {r['id']:r for r in records}
 pdf=[r for r in records if r.get('source_id')=='cbdt-itr1-ay2026-27-validation-v1']
 validate_records(pdf,source)
 guidance={r['id']:r for r in prepare_guidance(Path(source).parent/'ay-2026-27-salaried.html')}
 for r in records:
  if r.get('source_id')=='itd-ay2026-27-salaried':
   if guidance.get(r.get('id'))!=r:raise ValueError('Guidance candidate or source changed')
  elif r.get('source_id')!='cbdt-itr1-ay2026-27-validation-v1':raise ValueError('Unknown source')
 if len({r['id'] for r in records})!=len(records):raise ValueError('Duplicate evidence ID')
 return {r['id']:r for r in records}
def export_sheet(records,path):
 with open(path,'x',newline='',encoding='utf-8-sig') as f:
  w=csv.DictWriter(f,fieldnames=FIELDS);w.writeheader()
  for r in records.values():
   w.writerow({'evidence_id':r['id'],'topic':r['topic'],'official_source_url':r['url'],'page_or_section':(f"Page {r['page']}, " if r.get('page') else '')+r['section'],'original_excerpt':r['original_passage'],'proposed_normalized_evidence':r['normalized_text'],'financial_year':r['financial_year'],'taxpayer_conditions':r['taxpayer_conditions'],'exceptions':r['exceptions'],'supplementary_sources':json.dumps(r.get('additional_sources',[]),ensure_ascii=False,sort_keys=True),'ai_review_findings':r.get('ai_review_findings',''),'source_checksum':r['source_checksum'],'candidate_digest':digest(r),'reviewer_decision':'Pending'})
def load_reviews(path,records):
 with open(path,encoding='utf-8-sig',newline='') as f:
  reader=csv.DictReader(f)
  if reader.fieldnames!=FIELDS:raise ValueError('Unexpected worksheet columns')
  rows=list(reader)
 if len(rows)!=len(records):raise ValueError('Worksheet must contain exactly one row for each candidate')
 result={}
 for row in rows:
  if None in row:raise ValueError('Malformed extra CSV fields')
  ident=row['evidence_id'];r=records.get(ident)
  if r is None or ident in result:raise ValueError('Unknown or duplicate evidence ID')
  if row['candidate_digest']!=digest(r) or row['source_checksum']!=r['source_checksum']:raise ValueError('Candidate or source changed; export a new worksheet')
  fixed={'topic':r['topic'],'official_source_url':r['url'],'page_or_section':(f"Page {r['page']}, " if r.get('page') else '')+r['section'],'original_excerpt':r['original_passage'],'proposed_normalized_evidence':r['normalized_text'],'financial_year':r['financial_year'],'taxpayer_conditions':r['taxpayer_conditions'],'exceptions':r['exceptions'],'supplementary_sources':json.dumps(r.get('additional_sources',[]),ensure_ascii=False,sort_keys=True),'ai_review_findings':r.get('ai_review_findings','')}
  if any(row[k]!=v for k,v in fixed.items()):raise ValueError('Candidate fields were changed; put corrections in reviewer_corrected_text')
  decision=row['reviewer_decision'].strip()
  if decision not in DECISIONS:raise ValueError('Invalid decision')
  if decision!='Pending':
   if not row['reviewer_identifier'].strip() or not row['review_date'].strip():raise ValueError('Reviewer identifier and date required')
   try:day=datetime.date.fromisoformat(row['review_date'].strip())
   except ValueError as exc:raise ValueError('Review date must be YYYY-MM-DD') from exc
   if day>datetime.date.today():raise ValueError('Review date cannot be in the future')
  if decision=='Approved':
   if r['id'] in ('itr1-2026-row-111','itd-ay2026-table-24'):raise ValueError('Unresolved evidence cannot be approved until the source ambiguity is resolved')
   if r['id'].startswith('itd-ay2026-table-') and not row['reviewer_corrected_text'].strip():raise ValueError('Table references require reviewed normalized evidence')
   if any(row[k].strip()!='Yes' for k in ['financial_year_applicable','numerical_accuracy','conditions_exceptions_preserved','source_authority_assessment']):raise ValueError('Approval requires Yes for all four assessments')
   if row['reviewer_corrected_text'].strip() and not row['reviewer_comments'].strip():raise ValueError('A correction requires reviewer comments')
  result[ident]={'decision':decision,'reviewer':row['reviewer_identifier'].strip(),'date':row['review_date'].strip(),'comments':row['reviewer_comments'].strip(),'corrected_text':row['reviewer_corrected_text'].strip(),'candidate_digest':digest(r),'source_checksum':r['source_checksum']}
 return result

def atomic_json(path,value):
 path=Path(path);path.parent.mkdir(parents=True,exist_ok=True)
 fd,tmp=tempfile.mkstemp(dir=path.parent,prefix='.review-')
 try:
  with os.fdopen(fd,'w',encoding='utf8') as f:json.dump(value,f,ensure_ascii=False,indent=2);f.write('\n')
  os.replace(tmp,path)
 finally:
  if os.path.exists(tmp):os.unlink(tmp)

def approved(records,reviews):
 out=[]
 for ident,r in records.items():
  v=reviews.get(ident,{})
  if v.get('decision')=='Approved' and v.get('candidate_digest')==digest(r) and v.get('source_checksum')==r['source_checksum'] and v.get('reviewer') and v.get('date'):
   item=dict(r);item['review_status']='human_reviewed';item['normalized_text']=v.get('corrected_text') or r['normalized_text'];item['review']=v;out.append(item)
 return out

def rebuild(records,reviews,db,model):
 items=approved(records,reviews)
 for r in items:
  if len(model.tokenizer.encode(r['normalized_text'],add_special_tokens=True,truncation=False))>model.max_seq_length:raise ValueError('Reviewed evidence exceeds token limit')
 vectors=model.encode([r['normalized_text'] for r in items],normalize_embeddings=True,show_progress_bar=False) if items else []
 if len(vectors)!=len(items) or any(len(v)!=384 for v in vectors):raise ValueError('Invalid embedding dimension')
 with sqlite3.connect(db) as c:
  c.execute('CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY,value TEXT NOT NULL)')
  c.execute('CREATE TABLE IF NOT EXISTS evidence(id TEXT PRIMARY KEY,year TEXT,review_status TEXT,record TEXT,vector TEXT)')
  c.execute('CREATE VIRTUAL TABLE IF NOT EXISTS evidence_fts USING fts5(id UNINDEXED,text)')
  c.execute('DELETE FROM evidence');c.execute('DELETE FROM evidence_fts')
  c.execute('INSERT OR REPLACE INTO meta VALUES(?,?)',('model',MODEL+'@'+REVISION))
  for r,v in zip(items,vectors):
   c.execute('INSERT INTO evidence VALUES(?,?,?,?,?)',(r['id'],r['financial_year'],'human_reviewed',json.dumps(r,ensure_ascii=False),json.dumps([float(x) for x in v])))
   c.execute('INSERT INTO evidence_fts VALUES(?,?)',(r['id'],r['normalized_text']))
 return len(items)

def main():
 p=argparse.ArgumentParser();p.add_argument('operation',choices=['export','validate','import','coverage','rebuild']);p.add_argument('--candidates',default='rag/curated/review_candidates_priority.json');p.add_argument('--source',default='rag/data/itr1-ay2026-27-validation.pdf');p.add_argument('--csv');p.add_argument('--ledger');p.add_argument('--db');a=p.parse_args();records=load_candidates(a.candidates,a.source)
 if a.operation=='export':
  if not a.csv:p.error('--csv required')
  export_sheet(records,a.csv);print('Exported',len(records),'pending candidates')
 elif a.operation in ('validate','import'):
  if not a.csv:p.error('--csv required')
  reviews=load_reviews(a.csv,records)
  if a.operation=='import':
   if not a.ledger:p.error('--ledger required')
   if os.getenv('ASSISTANT_EVIDENCE_LOCK'):
    from .runtime_lock import evidence_lock
    with evidence_lock(exclusive=True):
     records=load_candidates(a.candidates,a.source);reviews=load_reviews(a.csv,records)
     atomic_json(a.ledger,{'schema':1,'reviews':reviews})
   else:atomic_json(a.ledger,{'schema':1,'reviews':reviews})
  print('Validated',len(reviews),'rows; approved',len(approved(records,reviews)))
 else:
  if not a.ledger:p.error('--ledger required')
  reviews=json.loads(Path(a.ledger).read_text())['reviews']
  # Revalidate ledger by requiring it was generated from a still-valid review worksheet at rebuild time.
  if not a.csv:p.error('--csv required to revalidate reviewer decisions')
  checked=load_reviews(a.csv,records)
  if reviews!=checked:raise ValueError('Ledger does not match validated worksheet')
  if a.operation=='coverage':
   items=approved(records,reviews);print(json.dumps({'approved_count':len(items),'topics':sorted(set(x['topic'] for x in items))}))
  else:
   if not a.db:p.error('--db required')
   from .knowledge import embedder
   if os.getenv('ASSISTANT_EVIDENCE_LOCK'):
    from .runtime_lock import evidence_lock
    with evidence_lock(exclusive=True):
     records=load_candidates(a.candidates,a.source);checked=load_reviews(a.csv,records)
     if json.loads(Path(a.ledger).read_text())['reviews']!=checked:raise ValueError('Ledger changed before rebuild')
     print('Indexed approved records:',rebuild(records,checked,a.db,embedder()))
   else:print('Indexed approved records:',rebuild(records,reviews,a.db,embedder()))
if __name__=='__main__':main()
