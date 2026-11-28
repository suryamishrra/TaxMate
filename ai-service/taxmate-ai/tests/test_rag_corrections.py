import copy,csv,tempfile,unittest
from pathlib import Path
from rag.review import load_candidates,export_sheet,load_reviews,digest,FIELDS
ROOT=Path(__file__).resolve().parents[1]/'rag'
SOURCE=ROOT/'data/itr1-ay2026-27-validation.pdf'
class CorrectionTests(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.old=load_candidates(ROOT/'curated/review_candidates.json',SOURCE)
  cls.new=load_candidates(ROOT/'curated/review_candidates_corrected.json',SOURCE)
 def test_originals_preserved_and_all_pending(self):
  self.assertEqual(len(self.old),16);self.assertEqual(len(self.new),18)
  for id,r in self.old.items():
   self.assertEqual(r['original_passage'],self.new[id]['original_passage'])
   self.assertNotEqual(digest(r),digest(self.new[id]))
   self.assertEqual(self.new[id]['review_status'],'pending_human_review')
  self.assertIn('does not model TCS',self.new['itr1-2026-row-104']['normalized_text'])
  self.assertIn('salary when salary is lower',self.new['itr1-2026-row-215']['normalized_text'])
  self.assertIn('both regimes',self.new['itd-ay2026-paragraph-cess']['normalized_text'])
 def test_unresolved_cannot_be_approved(self):
  for id in ('itr1-2026-row-111','itd-ay2026-table-24'):
   with self.subTest(id=id),tempfile.TemporaryDirectory() as d:
    p=Path(d)/'r.csv';export_sheet(self.new,p)
    with p.open(encoding='utf-8-sig',newline='') as f:rows=list(csv.DictReader(f))
    row=next(x for x in rows if x['evidence_id']==id)
    row.update(reviewer_decision='Approved',reviewer_identifier='fixture',review_date='2024-01-01',financial_year_applicable='Yes',numerical_accuracy='Yes',conditions_exceptions_preserved='Yes',source_authority_assessment='Yes',reviewer_corrected_text='fixture',reviewer_comments='fixture')
    with p.open('w',encoding='utf-8-sig',newline='') as f:
     w=csv.DictWriter(f,fieldnames=FIELDS);w.writeheader();w.writerows(rows)
    with self.assertRaises(ValueError):load_reviews(p,self.new)
 def test_old_worksheet_fails_new_review_validation(self):
  with tempfile.TemporaryDirectory() as d:
   p=Path(d)/'old.csv';export_sheet(self.old,p)
   with self.assertRaises(ValueError):load_reviews(p,self.new)
if __name__=='__main__':unittest.main()
