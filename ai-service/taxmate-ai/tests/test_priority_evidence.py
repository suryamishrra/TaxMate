import csv,hashlib,tempfile,unittest
from pathlib import Path
from rag.priority import PRIORITY,prioritized
from rag.review import load_candidates,digest,export_sheet,load_reviews,FIELDS
from rag.import_official_source import import_source
ROOT=Path(__file__).resolve().parents[1]/'rag'
SOURCE=ROOT/'data/itr1-ay2026-27-validation.pdf'
class PriorityEvidenceTests(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.old=load_candidates(ROOT/'curated/review_candidates_corrected.json',SOURCE)
  cls.new=load_candidates(ROOT/'curated/review_candidates_priority.json',SOURCE)
 def test_priority_order_and_pending(self):
  self.assertEqual(tuple(self.new)[:6],PRIORITY)
  self.assertEqual(len(self.new),18)
  for i in PRIORITY:
   self.assertEqual(self.new[i]['review_status'],'pending_human_review')
   self.assertEqual(self.new[i]['original_passage'],self.old[i]['original_passage'])
   self.assertNotEqual(digest(self.new[i]),digest(self.old[i]))
 def test_explicit_slab_boundaries_and_rebate_temporal_warning(self):
  text=self.new['itd-ay2026-table-17']['normalized_text']
  for value in ['₹0 through ₹4,00,000','₹4,00,000 through ₹8,00,000','₹8,00,000 through ₹12,00,000','₹12,00,000 through ₹16,00,000','₹16,00,000 through ₹20,00,000','₹20,00,000 through ₹24,00,000','above ₹24,00,000']:
   self.assertIn(value,text)
  refs=self.new['itd-ay2026-table-23']['additional_sources']
  self.assertEqual({r['id'] for r in refs},{'section87a','finance2025s20'})
  self.assertTrue(all(r['sha256'] is None and r['status']=='not_acquired' for r in refs))
 def test_stale_review_worksheet_rejected(self):
  with tempfile.TemporaryDirectory() as d:
   path=Path(d)/'review.csv';export_sheet(self.old,path)
   with self.assertRaises(ValueError):load_reviews(path,self.new)
 def test_unresolved_records_remain_blocked(self):
  for ident in ('itr1-2026-row-111','itd-ay2026-table-24'):
   with self.subTest(id=ident),tempfile.TemporaryDirectory() as d:
    p=Path(d)/'review.csv';export_sheet(self.new,p)
    with p.open(encoding='utf-8-sig',newline='') as f: rows=list(csv.DictReader(f))
    row=next(r for r in rows if r['evidence_id']==ident)
    row.update(reviewer_decision='Approved',reviewer_identifier='synthetic-test',review_date='2024-01-01',financial_year_applicable='Yes',numerical_accuracy='Yes',conditions_exceptions_preserved='Yes',source_authority_assessment='Yes',reviewer_corrected_text='synthetic-test',reviewer_comments='synthetic-test')
    with p.open('w',encoding='utf-8-sig',newline='') as f:
     w=csv.DictWriter(f,fieldnames=FIELDS);w.writeheader();w.writerows(rows)
    with self.assertRaises(ValueError):load_reviews(p,self.new)
 def test_import_is_checksum_verified_and_not_approved(self):
  with tempfile.TemporaryDirectory() as d:
   source=Path(d)/'source.html';data=b'<!doctype html><html><body>synthetic test only</body></html>';source.write_bytes(data);checksum=hashlib.sha256(data).hexdigest();out=Path(d)/'staged'
   with self.assertRaises(ValueError):import_source('section16',source,'0'*64,out)
   self.assertFalse(out.exists())
   result=import_source('section16',source,checksum,out)
   self.assertEqual(result['status'],'unreviewed_local_copy');self.assertEqual(result['financial_year_applicability'],'unverified')
   self.assertEqual((out/result['file']).read_bytes(),data)
   with self.assertRaises(FileExistsError):import_source('section16',source,checksum,out)
 def test_import_unknown_or_invalid_file(self):
  with tempfile.TemporaryDirectory() as d:
   source=Path(d)/'notdoc';source.write_text('not html');checksum=hashlib.sha256(source.read_bytes()).hexdigest()
   with self.assertRaises(ValueError):import_source('section87a',source,checksum,Path(d)/'x')
   with self.assertRaises(ValueError):import_source('wrong',source,checksum,Path(d)/'x')
if __name__=='__main__':unittest.main()
