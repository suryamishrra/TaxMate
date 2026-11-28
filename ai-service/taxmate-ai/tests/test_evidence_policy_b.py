import csv,json,sqlite3,tempfile,unittest
from pathlib import Path
from rag.evidence_policy import assess_scope,deterministic_response,constrain_model_output,CATEGORIES
from rag.review import load_candidates,load_reviews,approved
from rag.verified_retrieval import sqlite_retrieve
ROOT=Path(__file__).resolve().parents[1];DOCS=ROOT/'../../docs/review';CAND=ROOT/'rag/curated/review_candidates_statutory_final.json';SOURCE=ROOT/'rag/data/itr1-ay2026-27-validation.pdf';SHEET=DOCS/'HUMAN_EVIDENCE_REVIEW_OWNER_CONFIRMED.csv';LEDGER=DOCS/'PROJECT_OWNER_REVIEW_LEDGER.json';DB=DOCS/'PROJECT_OWNER_APPROVED_EVIDENCE.sqlite'
class PolicyTests(unittest.TestCase):
 @classmethod
 def setUpClass(cls):cls.records=load_candidates(CAND,SOURCE);cls.reviews=load_reviews(SHEET,cls.records);cls.items=approved(cls.records,cls.reviews)
 def scope(self,**overrides):
  kwargs=dict(year='FY_2025_26',assessment_year='2026-27',categories=['slabs'],taxpayer={'resident':True,'under_60':True,'ordinary_income_only':True},evidence=self.items,conflicts=[]);kwargs.update(overrides);return assess_scope(**kwargs)
 def test_all_six_multitopic_and_unsupported(self):
  for c in CATEGORIES:self.assertEqual(self.scope(categories=[c])['status'],'applicable_approved_evidence')
  self.assertEqual(len(self.scope(categories=list(CATEGORIES))['evidence']),6)
  self.assertEqual(self.scope(categories=['surcharge'])['status'],'unsupported_question')
  self.assertEqual(self.scope(year='FY_2024_25')['status'],'unsupported_year')
  self.assertEqual(self.scope(taxpayer={'resident':True})['status'],'clarification_required')
  self.assertEqual(self.scope(taxpayer={'resident':False,'under_60':True,'ordinary_income_only':True})['status'],'unsupported_taxpayer_scope')
  self.assertEqual(self.scope(evidence=[])['status'],'incomplete_approved_evidence')
  self.assertEqual(self.scope(conflicts=['conflicting evidence'])['status'],'conflicting_evidence')
  self.assertEqual(self.scope(conflicts=None)['status'],'clarification_required')
 def test_exact_claim_validator(self):
  result=self.scope();ans=deterministic_response(result);raw=json.dumps({'claims':ans['claims']});self.assertEqual(constrain_model_output(raw,result)['status'],'EVIDENCE_EXTRACTS')
  for payload in [{'claims':[{'text':'fabricated ₹99','evidence_ids':['invented']}]},{'claims':[]},{'claims':[{'text':ans['claims'][0]['text']+' injected','evidence_ids':ans['claims'][0]['evidence_ids']}]}]:self.assertEqual(constrain_model_output(json.dumps(payload),result)['status'],'rejected_unsupported_output')
 def test_ledger_missing_revoked_and_index_tamper_fail_closed(self):
  from unittest.mock import Mock
  with tempfile.TemporaryDirectory() as d:
   d=Path(d);sheet=d/'sheet.csv';sheet.write_bytes(SHEET.read_bytes());ledger=d/'ledger.json';ledger.write_bytes(LEDGER.read_bytes());db=d/'index.sqlite';db.write_bytes(DB.read_bytes())
   kwargs=dict(candidates=CAND,source=SOURCE,worksheet=sheet,ledger=ledger)
   # Lexical mode does not need a model.
   self.assertTrue(sqlite_retrieve(db,'cess','FY_2025_26',Mock(),method='lexical',**kwargs)['evidence'])
   ledger.unlink();self.assertEqual(sqlite_retrieve(db,'cess','FY_2025_26',Mock(),method='lexical',**kwargs)['status'],'invalid_or_stale_evidence')
   ledger.write_bytes(LEDGER.read_bytes())
   with sheet.open(encoding='utf-8-sig',newline='') as f:r=csv.DictReader(f);fields=r.fieldnames;rows=list(r)
   rows[0]['reviewer_decision']='Rejected'
   with sheet.open('w',encoding='utf-8-sig',newline='') as f:w=csv.DictWriter(f,fieldnames=fields);w.writeheader();w.writerows(rows)
   new=load_reviews(sheet,self.records);ledger.write_text(json.dumps({'schema':1,'reviews':new}));self.assertEqual(sqlite_retrieve(db,'cess','FY_2025_26',Mock(),method='lexical',**kwargs)['status'],'invalid_or_stale_evidence')
   sheet.write_bytes(SHEET.read_bytes());ledger.write_bytes(LEDGER.read_bytes())
   with sqlite3.connect(db) as c:c.execute("UPDATE evidence SET record='{}' WHERE id=(SELECT id FROM evidence LIMIT 1)")
   self.assertEqual(sqlite_retrieve(db,'cess','FY_2025_26',Mock(),method='lexical',**kwargs)['status'],'invalid_or_stale_evidence')
