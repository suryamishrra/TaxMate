"""Optional real pgvector integration; requires a dedicated synthetic-only DSN."""
import os,unittest,hashlib,json,tempfile,sqlite3,time
from pathlib import Path
from rag.review import digest,load_candidates,load_reviews
from rag.statutory import SOURCES,statutory_candidates
from rag.knowledge import YEAR,MODEL,REVISION
from rag.import_official_source import import_source

class StatutorySourceTests(unittest.TestCase):
 def test_staging_rejects_bad_checksum_and_preserves_original(self):
  with tempfile.TemporaryDirectory() as d:
   p=Path(d)/'source.pdf';p.write_bytes(b'%PDF-test source');h=hashlib.sha256(p.read_bytes()).hexdigest()
   with self.assertRaises(ValueError): import_source('finance2025',p,'0'*64,Path(d)/'staged')
   receipt=import_source('finance2025',p,h,Path(d)/'staged');self.assertEqual(receipt['sha256'],h);self.assertEqual(p.read_bytes(),b'%PDF-test source')
 def test_new_versions_pending_and_approval_guards(self):
  root=Path(__file__).resolve().parents[1];base=load_candidates(root/'rag/curated/review_candidates_priority.json',root/'rag/data/itr1-ay2026-27-validation.pdf');new=load_candidates(root/'rag/curated/review_candidates_statutory.json',root/'rag/data/itr1-ay2026-27-validation.pdf')
  self.assertEqual(len(new),21);self.assertEqual(len(base),18)
  for k in ('itd-ay2026-table-17','itr1-2026-row-112','itr1-2026-row-215','itd-ay2026-table-29','itd-ay2026-table-23','itd-ay2026-paragraph-cess'):self.assertNotEqual(digest(base[k]),digest(new[k]));self.assertEqual(new[k]['review_status'],'pending_human_review')
  self.assertTrue(all(r['financial_year']==YEAR for r in new.values()))
  reviews=load_reviews(root/'../../docs/review/HUMAN_EVIDENCE_REVIEW_STATUTORY.csv',new);self.assertTrue(all(x['decision']=='Pending' for x in reviews.values()))

@unittest.skipUnless(os.getenv('TAXMATE_TEST_PGVECTOR_DSN'), 'dedicated synthetic pgvector DSN not configured')
class PgvectorIntegration(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  import psycopg
  from rag.knowledge import embedder
  from rag.pgvector_store import initialize
  cls.c=psycopg.connect(os.environ['TAXMATE_TEST_PGVECTOR_DSN'],autocommit=True);initialize(cls.c);cls.model=embedder()
 @classmethod
 def tearDownClass(cls):cls.c.close()
 def test_real_vectors_filters_duplicates_revocation_and_sqlite(self):
  from rag.pgvector_store import _sync_reviewed,retrieve
  from rag.curated_evidence import retrieve as sqlite_retrieve
  def row(id,text,year=YEAR):return {'id':id,'normalized_text':text,'financial_year':year,'review_status':'human_reviewed','source_checksum':'a'*64,'review':{'candidate_digest':'b'*64},'url':'https://example.invalid/synthetic','title':'Synthetic fixture'}
  rows=[row('syn-orbit','The blue planet orbits a yellow star.'),row('syn-garden','Red flowers grow in the garden.'),row('syn-other','The blue planet has a moon.','FY_2024_25')]
  self.assertEqual(_sync_reviewed(self.c,rows,self.model),3)
  result=retrieve(self.c,'blue planet star',YEAR,self.model,'dense');self.assertEqual(result['evidence'][0]['id'],'syn-orbit');self.assertNotIn('syn-other',[x['id'] for x in result['evidence']]);self.assertEqual(retrieve(self.c,'planet','FY_2024_25',self.model)['status'],'unsupported_year')
  with self.assertRaises(ValueError):_sync_reviewed(self.c,[rows[0],rows[0]],self.model)
  pending=dict(rows[0],review_status='pending_human_review')
  with self.assertRaises(ValueError):_sync_reviewed(self.c,[pending],self.model)
  self.c.execute("UPDATE taxmate_rag.evidence SET status='rejected' WHERE id='syn-garden'");self.assertNotIn('syn-garden',[r['id'] for r in retrieve(self.c,'flowers garden',YEAR,self.model,'dense')['evidence']])
  self.c.execute("UPDATE taxmate_rag.evidence SET status='pending_human_review' WHERE id='syn-garden'");self.assertNotIn('syn-garden',[r['id'] for r in retrieve(self.c,'flowers garden',YEAR,self.model,'dense')['evidence']])
  with tempfile.TemporaryDirectory() as d:
   db=Path(d)/'index.sqlite';vectors=self.model.encode([r['normalized_text'] for r in rows],normalize_embeddings=True)
   with sqlite3.connect(db) as c:
    c.execute('CREATE TABLE meta(key text PRIMARY KEY,value text)');c.execute('INSERT INTO meta VALUES(?,?)',('model',MODEL+'@'+REVISION));c.execute('CREATE TABLE evidence(id text PRIMARY KEY,year text,review_status text,record text,vector text)');c.execute('CREATE VIRTUAL TABLE evidence_fts USING fts5(id UNINDEXED,text)')
    for row_,vec in zip(rows,vectors):c.execute('INSERT INTO evidence VALUES(?,?,?,?,?)',(row_['id'],row_['financial_year'],row_['review_status'],json.dumps(row_),json.dumps([float(x) for x in vec])));c.execute('INSERT INTO evidence_fts VALUES(?,?)',(row_['id'],row_['normalized_text']))
   a=sqlite_retrieve(db,'blue planet star',YEAR,self.model,method='dense');self.assertEqual(a['evidence'][0]['id'],result['evidence'][0]['id'])
  self.assertEqual(_sync_reviewed(self.c,[rows[0]],self.model),1);self.assertEqual(self.c.execute('SELECT count(*) FROM taxmate_rag.evidence').fetchone()[0],1)
 def test_runtime_synchronization_rejects_caller_supplied_evidence(self):
  from rag.pgvector_store import synchronize
  with self.assertRaises((TypeError,ValueError,FileNotFoundError)):synchronize(self.c,[{'id':'forged'}],None,None,None,self.model)
 def test_partial_rebuild_failure_rolls_back_previous_index(self):
  from rag.pgvector_store import _sync_reviewed
  good={'id':'syn-rollback','normalized_text':'A synthetic blue object.','financial_year':YEAR,'review_status':'human_reviewed','source_checksum':'a'*64,'review':{'candidate_digest':'b'*64}}
  self.assertEqual(_sync_reviewed(self.c,[good],self.model),1)
  before=self.c.execute('SELECT version FROM taxmate_rag.authorization_manifest').fetchone()
  invalid=dict(good,id='syn-invalid',financial_year=None)
  with self.assertRaises(Exception):_sync_reviewed(self.c,[invalid],self.model)
  self.assertEqual(self.c.execute('SELECT id FROM taxmate_rag.evidence').fetchall(),[('syn-rollback',)])
  self.assertEqual(self.c.execute('SELECT version FROM taxmate_rag.authorization_manifest').fetchone(),before)
 def test_corrupted_manifest_is_rejected(self):
  from rag.pgvector_store import _sync_reviewed
  from rag.verified_retrieval import check_postgres_manifest
  item={'id':'synthetic-manifest','normalized_text':'Only fictional evidence.','financial_year':YEAR,'review_status':'human_reviewed','source_checksum':'a'*64,'review':{'candidate_digest':'b'*64}}
  _sync_reviewed(self.c,[item],self.model);self.assertTrue(check_postgres_manifest(self.c,{item['id']:item}))
  self.c.execute("UPDATE taxmate_rag.authorization_manifest SET version='corrupt'")
  with self.assertRaises(ValueError):check_postgres_manifest(self.c,{item['id']:item})
 def test_database_sync_waits_for_authorized_reader(self):
  import threading,time,psycopg
  from rag.pgvector_store import _sync_reviewed,EVIDENCE_LOCK_KEY
  item={'id':'synthetic-lock','normalized_text':'A fictional object.','financial_year':YEAR,'review_status':'human_reviewed','source_checksum':'a'*64,'review':{'candidate_digest':'b'*64}}
  _sync_reviewed(self.c,[item],self.model);started=threading.Event();done=threading.Event();errors=[]
  def writer():
   try:
    with psycopg.connect(os.environ['TAXMATE_TEST_PGVECTOR_DSN'],autocommit=True) as w:started.set();_sync_reviewed(w,[item],self.model)
   except Exception as e:errors.append(e)
   finally:done.set()
  with psycopg.connect(os.environ['TAXMATE_TEST_PGVECTOR_DSN']) as reader:
   with reader.transaction():
    reader.execute('SELECT pg_advisory_xact_lock_shared(%s)',(EVIDENCE_LOCK_KEY,))
    t=threading.Thread(target=writer);t.start();self.assertTrue(started.wait(5))
    blocked=False
    for _ in range(100):
     if self.c.execute("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND wait_event='advisory'").fetchone()[0]:blocked=True;break
     time.sleep(.05)
    self.assertTrue(blocked);self.assertFalse(done.is_set())
  t.join(20);self.assertTrue(done.is_set());self.assertFalse(errors)
 def test_validated_pending_worksheet_indexes_nothing(self):
  from rag.pgvector_store import synchronize,retrieve
  root=Path(__file__).resolve().parents[1];candidates=root/'rag/curated/review_candidates_statutory.json';source=root/'rag/data/itr1-ay2026-27-validation.pdf';sheet=root/'../../docs/review/HUMAN_EVIDENCE_REVIEW_STATUTORY.csv'
  records=load_candidates(candidates,source);reviews=load_reviews(sheet,records)
  with tempfile.TemporaryDirectory() as d:
   ledger=Path(d)/'ledger.json';ledger.write_text(json.dumps({'schema':1,'reviews':reviews}))
   self.assertEqual(synchronize(self.c,candidates,source,sheet,ledger,self.model),0)
   self.assertEqual(retrieve(self.c,'salary',YEAR,self.model,'dense')['evidence'],[])
   ledger.write_text(json.dumps({'schema':1,'reviews':{}}))
   with self.assertRaises(ValueError):synchronize(self.c,candidates,source,sheet,ledger,self.model)
