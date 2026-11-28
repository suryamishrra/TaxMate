import csv,hashlib,tempfile,unittest
from pathlib import Path
from rag.review import load_candidates,load_reviews,digest,export_sheet,FIELDS,approved
from rag.statutory_final import final_candidates,SOURCES
from rag.import_official_source import import_source
ROOT=Path(__file__).resolve().parents[1]/'rag'; SOURCE=ROOT/'data/itr1-ay2026-27-validation.pdf'
class FinalStatutoryTests(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.old=load_candidates(ROOT/'curated/review_candidates_statutory.json',SOURCE);cls.new=load_candidates(ROOT/'curated/review_candidates_statutory_final.json',SOURCE)
 def test_versions_year_pending_and_untouched_originals(self):
  self.assertEqual(len(self.new),21)
  for key in ('itd-ay2026-table-17','itr1-2026-row-112','itr1-2026-row-215','itd-ay2026-table-23','statute-87a-marginal-relief','itd-ay2026-paragraph-cess','itd-ay2026-table-22','itd-ay2026-table-24','itd-ay2026-paragraph-surcharge-explanation'):
   self.assertNotEqual(digest(self.old[key]),digest(self.new[key]));self.assertEqual(self.old[key]['original_passage'],self.new[key]['original_passage'])
  self.assertTrue(all(r['review_status']=='pending_human_review' and r['financial_year']=='FY_2025_26' and r['assessment_year']=='2026-27' for r in self.new.values()))
 def test_new_source_checksum_and_version_tampering(self):
  with tempfile.TemporaryDirectory() as d:
   root=Path(d);p=root/'docs/official_sources';p.mkdir(parents=True)
   for name,(filename,_) in SOURCES.items(): (p/filename).write_bytes(b'%PDF-bad')
   with self.assertRaises(ValueError):final_candidates(self.old.values(),root)
 def test_prior_worksheet_rejected_and_pending_excluded(self):
  with tempfile.TemporaryDirectory() as d:
   p=Path(d)/'review.csv';export_sheet(self.old,p)
   with self.assertRaises(ValueError):load_reviews(p,self.new)
   q=Path(d)/'final.csv';export_sheet(self.new,q);self.assertEqual(approved(self.new,load_reviews(q,self.new)),[])
 def test_guards_still_block_even_with_synthetic_attestation(self):
  for ident in ('itr1-2026-row-111','itd-ay2026-table-24'):
   with self.subTest(id=ident),tempfile.TemporaryDirectory() as d:
    p=Path(d)/'review.csv';export_sheet(self.new,p)
    with p.open(encoding='utf-8-sig',newline='') as f:rows=list(csv.DictReader(f))
    next(r for r in rows if r['evidence_id']==ident).update(reviewer_decision='Approved',reviewer_identifier='synthetic',review_date='2024-01-01',financial_year_applicable='Yes',numerical_accuracy='Yes',conditions_exceptions_preserved='Yes',source_authority_assessment='Yes',reviewer_corrected_text='synthetic',reviewer_comments='synthetic')
    with p.open('w',encoding='utf-8-sig',newline='') as f:w=csv.DictWriter(f,fieldnames=FIELDS);w.writeheader();w.writerows(rows)
    with self.assertRaises(ValueError):load_reviews(p,self.new)
 def test_staged_sources_integrity(self):
  with tempfile.TemporaryDirectory() as d:
   source=Path(d)/'x.pdf';source.write_bytes(b'%PDF-synthetic');sha=hashlib.sha256(source.read_bytes()).hexdigest()
   self.assertEqual(import_source('finance2026',source,sha,Path(d)/'out')['status'],'unreviewed_local_copy')
   with self.assertRaises(ValueError):import_source('taxamend2025',source,'0'*64,Path(d)/'bad')
