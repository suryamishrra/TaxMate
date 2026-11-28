import copy,csv,tempfile,unittest
from pathlib import Path
from rag.review import load_candidates,export_sheet,load_reviews,approved,rebuild,FIELDS
from rag.sufficiency import assess
from rag.evaluation.review_dataset import template,validate,freeze,FIELDS as EVAL_FIELDS
from rag.knowledge import YEAR
ROOT=Path(__file__).resolve().parents[1]/'rag'
class Tokenizer:
 def encode(self,text,**kwargs):return text.split()
class Model:
 tokenizer=Tokenizer();max_seq_length=256
 def encode(self,texts,**kwargs):return [[1.0]+[0.0]*383 for _ in texts]
class ReviewWorkflowTests(unittest.TestCase):
 @classmethod
 def setUpClass(cls):cls.records=load_candidates(ROOT/'curated/review_candidates.json',ROOT/'data/itr1-ay2026-27-validation.pdf')
 def sheet(self,d):
  p=Path(d)/'review.csv';export_sheet(self.records,p)
  with p.open(encoding='utf-8-sig',newline='') as f:rows=list(csv.DictReader(f))
  return p,rows
 def write(self,p,rows):
  with p.open('w',encoding='utf-8-sig',newline='') as f:
   w=csv.DictWriter(f,fieldnames=FIELDS);w.writeheader();w.writerows(rows)
 def test_pending_excluded_and_empty_index(self):
  with tempfile.TemporaryDirectory() as d:
   p,rows=self.sheet(d);v=load_reviews(p,self.records)
   self.assertEqual(approved(self.records,v),[]);self.assertEqual(rebuild(self.records,v,str(Path(d)/'index.db'),Model()),0)
 def test_approval_correction_and_rejected_exclusion(self):
  with tempfile.TemporaryDirectory() as d:
   p,rows=self.sheet(d)
   rows[0].update(reviewer_decision='Approved',reviewer_identifier='test-reviewer',review_date='2024-01-01',financial_year_applicable='Yes',numerical_accuracy='Yes',conditions_exceptions_preserved='Yes',source_authority_assessment='Yes',reviewer_corrected_text='Reviewed correction',reviewer_comments='Synthetic fixture only')
   rows[1].update(reviewer_decision='Rejected',reviewer_identifier='test-reviewer',review_date='2024-01-01')
   self.write(p,rows);v=load_reviews(p,self.records);out=approved(self.records,v)
   self.assertEqual(len(out),1);self.assertEqual(out[0]['normalized_text'],'Reviewed correction');self.assertNotEqual(out[0]['normalized_text'],self.records[out[0]['id']]['normalized_text'])
   db=str(Path(d)/'approved.db');self.assertEqual(rebuild(self.records,v,db,Model()),1)
   from rag.curated_evidence import retrieve
   result=retrieve(db,'Reviewed correction',YEAR,Model(),'lexical');self.assertEqual(len(result['evidence']),1);self.assertEqual(result['status'],'insufficient_evidence')
 def test_invalid_decision_identity_and_tampering_rejected(self):
  for edit in ({'reviewer_decision':'Approved'},{'reviewer_decision':'HUMAN_REVIEWED'},{'source_checksum':'wrong'},{'evidence_id':'unknown'},{'proposed_normalized_evidence':'tampered'}):
   with self.subTest(edit=edit),tempfile.TemporaryDirectory() as d:
    p,rows=self.sheet(d);rows[0].update(edit);self.write(p,rows)
    with self.assertRaises(ValueError):load_reviews(p,self.records)
 def test_source_changed(self):
  with tempfile.TemporaryDirectory() as d:
   source=Path(d)/'fake.pdf';source.write_bytes(b'changed')
   with self.assertRaises(ValueError):load_candidates(ROOT/'curated/review_candidates.json',source)
 def test_sufficiency_fail_closed_and_conflicts(self):
  base=dict(applicable_year=YEAR,selected_for_question=True,review_status='human_reviewed',source_url='https://a.gov.in',source_checksum='abc',claims={'limit':'100','conditions':'resident'})
  self.assertEqual(assess(year='FY_2024_25',query_kind='tax',records=[base])['status'],'unsupported_financial_year')
  self.assertEqual(assess(year=YEAR,query_kind='out_of_domain',records=[base])['status'],'out_of_domain')
  self.assertEqual(assess(year=YEAR,query_kind='ambiguous',records=[base])['status'],'ambiguous_question')
  self.assertEqual(assess(year=YEAR,query_kind='tax',records=[])['status'],'empty_knowledge_corpus')
  pending=dict(base,review_status='pending_human_review');self.assertEqual(assess(year=YEAR,query_kind='tax',records=[pending])['status'],'pending_review_evidence')
  self.assertEqual(assess(year=YEAR,query_kind='tax',records=[base],required_fields=['exception'])['status'],'incomplete_approved_evidence')
  other=copy.deepcopy(base);other['claims']['limit']='200';self.assertEqual(assess(year=YEAR,query_kind='tax',records=[base,other])['status'],'conflicting_evidence')
  self.assertFalse(assess(year=YEAR,query_kind='tax',records=[base],required_fields=['limit','conditions'])['generation_eligible'])
 def test_empty_evaluation_and_freeze_no_overwrite(self):
  with tempfile.TemporaryDirectory() as d:
   p=Path(d)/'eval.csv';template(p)
   with self.assertRaises(ValueError):validate(p,set(self.records))
   row={k:'' for k in EVAL_FIELDS};row.update(question_id='synthetic',question_text='Example?',financial_year=YEAR,tax_topic='test',expected_behavior='Out of scope',author_identifier='fixture')
   with p.open('a',encoding='utf-8-sig',newline='') as f:csv.DictWriter(f,fieldnames=EVAL_FIELDS).writerow(row)
   rows=validate(p,set(self.records));out=Path(d)/'frozen.json';self.assertEqual(len(freeze(rows,out)),64)
   with self.assertRaises(FileExistsError):freeze(rows,out)
if __name__=='__main__':unittest.main()
