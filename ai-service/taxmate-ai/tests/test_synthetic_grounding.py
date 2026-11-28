import json,unittest
from unittest.mock import Mock
from rag.synthetic_grounding import gate,parse_v2,run_synthetic,ABSTENTIONS,REASONS
from rag.generation import YEAR,ProviderError,generate

def evidence(id='syn-a',claims=None,**changes):
 r={'id':id,'review_status':'human_reviewed','source_url':'https://example.gov.in/synthetic','source_checksum':'a'*64,'text':'fictional blue','applicable_year':YEAR,'selected_for_question':True,'title':'Synthetic','authority':'Synthetic','location':'Fixture','claims':{'color':'blue'} if claims is None else claims};r.update(changes);return r
class GroundingTests(unittest.TestCase):
 def test_all_explicit_abstentions_use_fixed_messages(self):
  for status in ABSTENTIONS:
   with self.subTest(status=status):
    parsed=parse_v2(json.dumps({'status':status,'claims':[],'reason':REASONS[status]}),[evidence()]);self.assertEqual(parsed['message'],ABSTENTIONS[status])
    with self.assertRaises(ProviderError):parse_v2(json.dumps({'status':status,'claims':[],'reason':'the rate is 20 percent'}),[evidence()])
 def test_previous_uncited_abstentions_use_safe_structured_form(self):
  for old_text in ('The color of the kite is not specified in the given information.', "The fictional kite maker's name is not specified in the given information."):
   # Free text is not allowed as a reason: it could conceal an unsupported claim.
   with self.assertRaises(ProviderError):parse_v2(json.dumps({'status':'INSUFFICIENT_APPROVED_EVIDENCE','claims':[],'reason':old_text}),[evidence()])
   r=parse_v2(json.dumps({'status':'INSUFFICIENT_APPROVED_EVIDENCE','claims':[],'reason':'insufficient'}),[evidence()]);self.assertEqual(r['status'],'INSUFFICIENT_APPROVED_EVIDENCE')
 def test_uncited_unknown_and_uncovered_claims_rejected(self):
  for claims in ([{'text':'blue','evidence_ids':[]}],[{'text':'blue','evidence_ids':['invented']}],[{'text':'blue','evidence_ids':['syn-a']}]):
   raw=json.dumps({'status':'ANSWERED','claims':claims,'reason':''})
   with self.assertRaises(ProviderError):parse_v2(raw,[evidence(),evidence('syn-b')],['syn-a','syn-b'])
 def test_claim_mapping_from_evidence_metadata(self):
  raw=json.dumps({'status':'ANSWERED','claims':[{'text':'blue','evidence_ids':['syn-a']},{'text':'shed','evidence_ids':['syn-b']}],'reason':''})
  parsed=parse_v2(raw,[evidence(),evidence('syn-b')],['syn-a','syn-b']);self.assertEqual(parsed['claims'][1]['citations'][0]['id'],'syn-b')
 def test_conflict_missing_pending_year_block_provider(self):
  cases=[('FY_2024_25',[evidence()],['color'],'UNSUPPORTED_YEAR'),(YEAR,[],['color'],'INSUFFICIENT_APPROVED_EVIDENCE'),(YEAR,[evidence(review_status='pending_human_review')],['color'],'INSUFFICIENT_APPROVED_EVIDENCE'),(YEAR,[evidence()],['color','place'],'INSUFFICIENT_APPROVED_EVIDENCE'),(YEAR,[evidence(),evidence('syn-b',{'color':'red'})],['color'],'CONFLICTING_EVIDENCE')]
  for y,records,fields,status in cases:
   p=Mock();out=run_synthetic('fictional',y,'general',records,fields,[],p);self.assertEqual(out['status'],status);p.generate.assert_not_called()
 def test_runtime_guard_is_not_changed(self):
  p=Mock();r=generate('question',year=YEAR,query_kind='tax',records=[evidence()],provider=p);self.assertIsNone(r['answer']);p.generate.assert_not_called()
 def test_malformed_or_generated_links_rejected(self):
  for raw in ('{bad',json.dumps({'status':'ANSWERED','claims':[{'text':'...','evidence_ids':['syn-a']}],'reason':''}),json.dumps({'status':'ANSWERED','claims':[{'text':'https://evil.test','evidence_ids':['syn-a']}],'reason':''})):
   with self.assertRaises(ProviderError):parse_v2(raw,[evidence()])
if __name__=='__main__':unittest.main()
