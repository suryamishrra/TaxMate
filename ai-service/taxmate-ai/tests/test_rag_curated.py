import copy,json,sqlite3,tempfile,unittest
from pathlib import Path
from rag.curated_evidence import prepare,validate_records,index_records,retrieve,YEAR

SOURCE=Path(__file__).resolve().parents[1]/'rag/data/itr1-ay2026-27-validation.pdf'
class Tokenizer:
 def encode(self,text,**kwargs):return text.split()
class Model:
 tokenizer=Tokenizer();max_seq_length=256
 def encode(self,texts,**kwargs):return [[1.0]+[0.0]*383 for _ in texts]
class CuratedTests(unittest.TestCase):
 @classmethod
 def setUpClass(cls):cls.records=prepare(SOURCE)
 def test_actual_source_and_conditions_preserved(self):
  d={x['id']:x for x in self.records}
  self.assertIn('Old Tax Regime',d['itr1-2026-row-112']['original_passage']);self.assertIn('50000',d['itr1-2026-row-112']['normalized_text'])
  self.assertIn('New Tax Regime',d['itr1-2026-row-215']['original_passage']);self.assertIn('75000',d['itr1-2026-row-215']['normalized_text'])
  self.assertEqual(d['itr1-2026-row-215']['page'],16);self.assertEqual(d['itr1-2026-row-215']['review_status'],'pending_human_review')
 def test_rejects_tampering_and_false_review(self):
  for key,value in [('normalized_text','fabricated'),('review_status','human_reviewed'),('source_checksum','bad')]:
   records=copy.deepcopy(self.records);records[0][key]=value
   with self.assertRaises(ValueError):validate_records(records,SOURCE)
 def test_duplicate_and_token_limit_rejected(self):
  with self.assertRaises(ValueError):validate_records(self.records+[self.records[0]],SOURCE)
  class Small(Model):max_seq_length=2
  with tempfile.TemporaryDirectory() as d:
   with self.assertRaises(ValueError):index_records(self.records,SOURCE,str(Path(d)/'a.sqlite'),Small())
 def test_research_only_idempotence_and_year(self):
  with tempfile.TemporaryDirectory() as d:
   db=str(Path(d)/'db.sqlite');m=Model()
   index_records(self.records,SOURCE,db,m);index_records(self.records,SOURCE,db,m)
   with sqlite3.connect(db) as c:self.assertEqual(c.execute('select count(*) from evidence').fetchone()[0],9)
   self.assertEqual(retrieve(db,'87A',YEAR,m)['evidence'],[])
   result=retrieve(db,'87A',YEAR,m,'lexical',True)
   self.assertEqual(result['status'],'insufficient_evidence');self.assertEqual(result['evidence'][0]['id'],'itr1-2026-row-192')
   self.assertEqual(retrieve(db,'87A','FY_2024_25',m)['status'],'unsupported_year')
 def test_missing_or_ambiguous_evidence(self):
  self.assertEqual(retrieve('/missing','question',YEAR,Model())['status'],'no_evidence')
  self.assertEqual(retrieve('/missing',' ',YEAR,Model())['status'],'ambiguous')
  self.assertEqual(retrieve('/missing','What is my tax?',YEAR,Model())['status'],'ambiguous')
if __name__=='__main__':unittest.main()
