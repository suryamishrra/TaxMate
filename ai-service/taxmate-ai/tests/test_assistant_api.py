import os,sqlite3,tempfile,unittest,uuid
from unittest.mock import patch
from fastapi import FastAPI
from fastapi.testclient import TestClient
from rag.assistant_api import router

app=FastAPI();app.include_router(router);client=TestClient(app)
SECRET='test-internal-token-0123456789-abcdef'
class AssistantApiTests(unittest.TestCase):
 def request(self,**kw):
  return dict(question='What is 80C?',financialYear='FY_2025_26',requestId=str(uuid.uuid4()),**kw)
 def test_auth_and_forbidden_evidence(self):
  with patch.dict(os.environ,{'ASSISTANT_INTERNAL_TOKEN':SECRET},clear=True):
   self.assertEqual(client.post('/internal/assistant/chat',json=self.request()).status_code,401)
   self.assertEqual(client.post('/internal/assistant/chat',json=self.request(evidence=[{'review_status':'human_reviewed'}]),headers={'X-Assistant-Token':SECRET}).status_code,422)
 def test_empty_index_and_noninvocation(self):
  with tempfile.TemporaryDirectory() as d:
   db=d+'/approved.sqlite';c=sqlite3.connect(db);c.execute('create table evidence (review_status text)');c.commit();c.close()
   with patch.dict(os.environ,{'ASSISTANT_INTERNAL_TOKEN':SECRET,'ASSISTANT_APPROVED_INDEX':db},clear=True),patch('rag.generation.OllamaProvider.generate',side_effect=AssertionError('must not call')):
    r=client.post('/internal/assistant/chat',json=self.request(),headers={'X-Assistant-Token':SECRET});self.assertEqual(r.json()['status'],'INSUFFICIENT_APPROVED_EVIDENCE')
    self.assertIsNone(client.get('/internal/assistant/capabilities',headers={'X-Assistant-Token':SECRET}).json()['approvedEvidenceAvailable'])
    self.assertEqual(client.post('/internal/assistant/chat',json=dict(question='x',financialYear='FY_2024_25',requestId=str(uuid.uuid4())),headers={'X-Assistant-Token':SECRET}).json()['status'],'UNSUPPORTED_YEAR')
 def test_pending_index_cannot_be_used_and_nonempty_approved_still_disabled(self):
  with tempfile.TemporaryDirectory() as d:
   db=d+'/x';c=sqlite3.connect(db);c.execute('create table evidence (review_status text)');c.execute("insert into evidence values ('pending_human_review')");c.commit();c.close()
   with patch.dict(os.environ,{'ASSISTANT_INTERNAL_TOKEN':SECRET,'ASSISTANT_APPROVED_INDEX':db},clear=True):
    self.assertEqual(client.post('/internal/assistant/chat',json=self.request(),headers={'X-Assistant-Token':SECRET}).json()['status'],'INSUFFICIENT_APPROVED_EVIDENCE')
    c=sqlite3.connect(db);c.execute("update evidence set review_status='human_reviewed'");c.commit();c.close()
    self.assertEqual(client.post('/internal/assistant/chat',json=self.request(),headers={'X-Assistant-Token':SECRET}).json()['status'],'INSUFFICIENT_APPROVED_EVIDENCE')
 def test_invalid_inputs(self):
  with patch.dict(os.environ,{'ASSISTANT_INTERNAL_TOKEN':SECRET},clear=True):
   self.assertEqual(client.post('/internal/assistant/chat',json=dict(question=' ',financialYear='FY_2025_26',requestId=str(uuid.uuid4())),headers={'X-Assistant-Token':SECRET}).status_code,422)
   self.assertEqual(client.post('/internal/assistant/chat',json=dict(question='x'*2001,financialYear='FY_2025_26',requestId=str(uuid.uuid4())),headers={'X-Assistant-Token':SECRET}).status_code,422)
   self.assertEqual(client.get('/internal/assistant/evidence-version',headers={'X-Assistant-Token':'invalid'}).status_code,401)
   self.assertEqual(client.get('/internal/assistant/evidence-version',headers={'X-Assistant-Token':SECRET}).status_code,503)
   self.assertEqual(client.get('/internal/assistant/research',headers={'X-Assistant-Token':SECRET}).status_code,404)
if __name__=='__main__':unittest.main()
