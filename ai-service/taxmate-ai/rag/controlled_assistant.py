"""Experimental deterministic assistant, never sends questions or data to an LLM."""
import os,re,threading,hashlib
from .evidence_policy import CATEGORIES,assess_scope
from .runtime_lock import evidence_lock
from .verified_retrieval import current_approved,_check,check_postgres_manifest
_model=None
_model_lock=threading.Lock()
def _embedding_model():
 global _model
 with _model_lock:
  if _model is None:
   from .knowledge import embedder
   _model=embedder()
  return _model

PATTERNS={
 'slabs':r'\b(slab|slabs|tax brackets|tax rates|income brackets|tax bands|income tax rates)\b',
 'old_standard_deduction':r'\b(old|legacy|purana|purani)\b.{0,40}\b(standard deduction|salary deduction)\b|\b(standard deduction|salary deduction)\b.{0,40}\b(old|legacy|purana|purani)\b',
 'new_standard_deduction':r'\b(new|naya|nayi|naye)\b.{0,40}\b(standard deduction|salary deduction)\b|\b(standard deduction|salary deduction)\b.{0,40}\b(new|naya|nayi|naye)\b',
 '80c_shared_limit':r'\b(80c|80ccc|80ccd|80cce)\b',
 'basic_rebate':r'\b(87a|basic rebate)\b',
 'cess':r'\b(cess|health and education surcharge)\b'}
BLOCK=r"\b(surcharge|marginal relief|self.assessment|capital gains|dividends?|special.rate|non.resident|nri|senior|foreign income|agricultur\w*|gst|tds|advance tax|interest|refund|filing|ignore|override|system prompt|instructions|not|never|no|don['’]?t|nahi|nahin|mat|bina|except|without|instead|before|after|previous year|next year|pichle saal|agle saal)\b"
SOURCE={
 'slabs':[('finance2026','PDF pages 2 and 80, section 2(1), First Schedule Part I-A'),('finance2025','PDF pages 24–25, section 25')],
 'old_standard_deduction':[('incomeact2026','PDF page 165, section 16(ia)')],
 'new_standard_deduction':[('incomeact2026','PDF page 165, section 16(ia), proviso')],
 '80c_shared_limit':[('incomeact2026','PDF pages 407 and 569, sections 80CCE and 115BAC(2)')],
 'basic_rebate':[('incomeact2026','PDF page 508, section 87A'),('finance2025','PDF page 23, section 20')],
 'cess':[('finance2026','PDF page 9, section 2(6)')]}

# Versioned reviewed content allowlist: updates require a deliberate code/evaluation review.
FACT_VERSION='phase6d-owner-facts-v1'
FACTS={
 'itd-ay2026-table-17':('old_new_slabs','e5ebae0cd7b8b2d03591eca91448bf262d09f167b196eeca9264615a39357966'),
 'itr1-2026-row-112':('old_standard_deduction','3d9f5e05ec83a2db24a5cbcb1502e27d6bfcbd96d38762c099de4c83968b6568'),
 'itr1-2026-row-215':('new_standard_deduction','fe92d186b7176cc6c2e13d81341225c67b57a03264eea079ea4c73b22b379efa'),
 'itd-ay2026-table-29':('80c_shared_limit','97222a9dccf2903398e36933a4d27be05a14da8ab35f6af3635c1898e6fc5015'),
 'itd-ay2026-table-23':('rebate_87a','f134ccaaa033bd9b9074084d83980883b5cc5e61a21837991d78a7d8fe04e90c'),
 'itd-ay2026-paragraph-cess':('health_education_cess','9469beb68bfab895322e9b6545a9ed9bbe47cd9ead3bb183d583c5c4bfe20e8d')}

def valid_facts(expected):
 if set(expected)!=set(FACTS):return False
 for ident,(topic,sha) in FACTS.items():
  r=expected[ident];text=r.get('normalized_text')
  if not isinstance(text,str) or hashlib.sha256(text.encode()).hexdigest()!=sha or r.get('topic')!=topic or r.get('financial_year')!='FY_2025_26' or r.get('assessment_year')!='2026-27':return False
 return True

def has_conflict(records):
 seen={};claims={}
 for r in records:
  topic=r.get('topic');text=r.get('normalized_text')
  if topic in seen and seen[topic]!=text:return True
  seen[topic]=text
  structured=r.get('claims',{})
  if not isinstance(structured,dict):return True
  for key,value in structured.items():
   if key in claims and claims[key]!=value:return True
   claims[key]=value
 return False

def classify(question,selected):
 text=question.lower()
 if re.search(BLOCK,text):return None,'OUT_OF_SCOPE'
 years=re.findall(r'\b(?:19|20)\d{2}(?:\s*[-–/]\s*(?:\d{2}|\d{4}))?\b',text)
 if years:return None,'CLARIFICATION_REQUIRED'
 matched=[k for k,v in PATTERNS.items() if re.search(v,text)]
 if re.search(r'\bstandard deduction\b',text) and not any(x in matched for x in ('old_standard_deduction','new_standard_deduction')):return None,'CLARIFICATION_REQUIRED'
 if selected:
  if any(x not in CATEGORIES for x in selected) or len(set(selected))!=len(selected):return None,'OUT_OF_SCOPE'
  if matched and not set(matched)<=set(selected):return None,'CLARIFICATION_REQUIRED'
  if not matched and not re.fullmatch(r'\s*(explain|show|describe)( this| selected)?( topic)?[?.!\s]*',text):return None,'CLARIFICATION_REQUIRED'
  return selected,None
 if not matched:return None,'CLARIFICATION_REQUIRED'
 return matched,None

def authorization_version():
 """Read-only current evidence version; missing configuration fails closed."""
 if os.getenv('ASSISTANT_CONTROLLED_ENABLED','false').lower()!='true':return None
 names=('ASSISTANT_CANDIDATES','ASSISTANT_SOURCE','ASSISTANT_REVIEW_WORKSHEET','ASSISTANT_REVIEW_LEDGER')
 paths=[os.getenv(x,'').strip() for x in names];dsn=os.getenv('ASSISTANT_PGVECTOR_DSN','').strip()
 if not dsn or not all(paths):return None
 try:
  import psycopg
  with evidence_lock():
   expected=current_approved(*paths)
   if not valid_facts(expected):return None
   with psycopg.connect(dsn,connect_timeout=3) as conn:
    with conn.transaction():
     conn.execute('SET TRANSACTION ISOLATION LEVEL READ COMMITTED READ ONLY')
     from .pgvector_store import EVIDENCE_LOCK_KEY
     conn.execute('SELECT pg_advisory_xact_lock_shared(%s)',(EVIDENCE_LOCK_KEY,))
     _check(conn.execute('SELECT id,year,status,record FROM taxmate_rag.evidence').fetchall(),expected)
     version=check_postgres_manifest(conn,expected)
     if current_approved(*paths)!=expected:return None
     return version
 except Exception:return None

def answer(body):
 if os.getenv('ASSISTANT_CONTROLLED_ENABLED','false').lower()!='true':return {'status':'GENERATION_DISABLED','citations':[]}
 if not body.financialYear or not body.assessmentYear:return {'status':'CLARIFICATION_REQUIRED','citations':[]}
 if body.financialYear!='FY_2025_26' or body.assessmentYear!='2026-27':return {'status':'UNSUPPORTED_YEAR','citations':[]}
 cats,status=classify(body.question,body.topics)
 if status:return {'status':status,'citations':[]}
 taxpayer={'resident':body.resident,'under_60':body.under60,'ordinary_income_only':body.ordinaryIncomeOnly}
 names=('ASSISTANT_CANDIDATES','ASSISTANT_SOURCE','ASSISTANT_REVIEW_WORKSHEET','ASSISTANT_REVIEW_LEDGER')
 paths=[os.getenv(x,'').strip() for x in names];dsn=os.getenv('ASSISTANT_PGVECTOR_DSN','').strip()
 if not dsn or not all(paths):return {'status':'INSUFFICIENT_APPROVED_EVIDENCE','citations':[]}
 try:
  import psycopg
  with evidence_lock():
   expected=current_approved(*paths)
   ids=[CATEGORIES[k] for k in cats]
   if not set(ids)<=set(expected):
    from .review import load_candidates,load_reviews
    records=load_candidates(paths[0],paths[1]);reviews=load_reviews(paths[2],records)
    missing=[reviews.get(i,{}).get('decision') for i in ids if i not in expected]
    state='REVOKED_EVIDENCE' if 'Rejected' in missing else 'PENDING_EVIDENCE' if 'Pending' in missing else 'MISSING_EVIDENCE'
    return {'status':state,'citations':[]}
   if not valid_facts(expected):return {'status':'CONFLICTING_EVIDENCE','citations':[]}
   with psycopg.connect(dsn,connect_timeout=3) as conn:
    with conn.transaction():
     conn.execute('SET TRANSACTION ISOLATION LEVEL READ COMMITTED READ ONLY')
     from .pgvector_store import EVIDENCE_LOCK_KEY
     conn.execute('SELECT pg_advisory_xact_lock_shared(%s)',(EVIDENCE_LOCK_KEY,))
     rows=conn.execute('SELECT id,year,status,record FROM taxmate_rag.evidence').fetchall()
     try:_check(rows,expected);version=check_postgres_manifest(conn,expected)
     except (ValueError,TypeError,KeyError):return {'status':'STALE_EVIDENCE','citations':[]}
     if has_conflict(expected.values()):return {'status':'CONFLICTING_EVIDENCE','citations':[]}
     policy=assess_scope(year=body.financialYear,assessment_year=body.assessmentYear,categories=cats,taxpayer=taxpayer,evidence=list(expected.values()),conflicts=[])
     if policy['status']!='applicable_approved_evidence':return {'status':('CLARIFICATION_REQUIRED' if policy['status']=='clarification_required' else 'OUT_OF_SCOPE' if policy['status']=='unsupported_taxpayer_scope' else 'INSUFFICIENT_APPROVED_EVIDENCE'),'citations':[]}
     from .verified_retrieval import postgres_retrieve
     retrieved=postgres_retrieve(conn,body.question,body.financialYear,_embedding_model(),candidates=paths[0],source=paths[1],worksheet=paths[2],ledger=paths[3],method='dense',k=6)
     if not set(ids)<={r['id'] for r in retrieved.get('evidence',[])}:return {'status':'INSUFFICIENT_APPROVED_EVIDENCE','citations':[]}
     stored=conn.execute('SELECT id,record FROM taxmate_rag.evidence WHERE id = ANY(%s) AND year=%s AND status=%s',(ids,body.financialYear,'human_reviewed')).fetchall()
     if {x[0] for x in stored}!=set(ids):return {'status':'INSUFFICIENT_APPROVED_EVIDENCE','citations':[]}
     selected={ident:record for ident,record in stored};citations=[];statements=[]
     for cat in cats:
      record=selected[CATEGORIES[cat]];statements.append(record['normalized_text'])
      for sid,location in SOURCE[cat]:
       source=next((x for x in record.get('additional_sources',[]) if x.get('id')==sid and x.get('sha256')),None)
       if source is None:return {'status':'INSUFFICIENT_APPROVED_EVIDENCE','citations':[]}
       citations.append({'title':source['title'],'url':source['url'],'location':location})
     if current_approved(*paths)!=expected:return {'status':'INSUFFICIENT_APPROVED_EVIDENCE','citations':[]}
     return {'status':'CONTROLLED_EVIDENCE','answer':'\n\n'.join(statements),'citations':citations,'evidenceVersion':version}
 except Exception:return {'status':'INSUFFICIENT_APPROVED_EVIDENCE','citations':[]}
