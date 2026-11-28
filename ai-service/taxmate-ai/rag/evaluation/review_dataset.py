"""Validate and freeze a reviewer-authored independent evaluation CSV."""
import argparse,csv,hashlib,json,re
from pathlib import Path
from urllib.parse import urlparse
FIELDS=['question_id','question_text','financial_year','tax_topic','expected_behavior','expected_statutory_facts','official_source_url','expected_passages','relevant_evidence_ids','author_identifier','author_notes']
BEHAVIORS={'Answerable','Clarification required','Unsupported financial year','Insufficient evidence','Conflicting evidence','Out of scope'}
def template(path):
 with open(path,'x',newline='',encoding='utf-8-sig') as f:csv.DictWriter(f,fieldnames=FIELDS).writeheader()
def validate(path,evidence_ids):
 with open(path,encoding='utf-8-sig',newline='') as f:
  rd=csv.DictReader(f)
  if rd.fieldnames!=FIELDS:raise ValueError('Invalid worksheet columns')
  rows=list(rd)
 if not rows:raise ValueError('Independent worksheet is empty')
 ids=set()
 for r in rows:
  if None in r or any(not r[k].strip() for k in ['question_id','question_text','financial_year','tax_topic','expected_behavior','author_identifier']):raise ValueError('Required fields missing')
  if r['question_id'] in ids:raise ValueError('Duplicate question ID')
  ids.add(r['question_id'])
  if not re.fullmatch(r'FY_\d{4}_\d{2}',r['financial_year']):raise ValueError('Invalid financial year')
  if r['expected_behavior'] not in BEHAVIORS:raise ValueError('Invalid expected behavior')
  if r['expected_behavior']=='Answerable':
   parsed=urlparse(r['official_source_url']);eids=[x.strip() for x in r['relevant_evidence_ids'].split(';') if x.strip()]
   if parsed.scheme!='https' or not (parsed.hostname or '').endswith(('.gov.in','.nic.in')) or not eids or not set(eids)<=evidence_ids or not r['expected_passages'].strip() or not r['expected_statutory_facts'].strip():raise ValueError('Answerable questions require official sources, facts, passages, and known evidence IDs')
 return rows
def freeze(rows,path):
 data=(json.dumps({'schema':1,'questions':rows},ensure_ascii=False,sort_keys=True,indent=2)+'\n').encode()
 with open(path,'xb') as f:f.write(data)
 return hashlib.sha256(data).hexdigest()
def main():
 p=argparse.ArgumentParser();p.add_argument('operation',choices=['template','validate','freeze']);p.add_argument('--csv',required=True);p.add_argument('--candidates',default='rag/curated/review_candidates_priority.json');p.add_argument('--out');a=p.parse_args()
 if a.operation=='template':template(a.csv);return
 records=json.loads(Path(a.candidates).read_text());rows=validate(a.csv,{x['id'] for x in records});print('Validated questions:',len(rows))
 if a.operation=='freeze':
  if not a.out:p.error('--out required')
  print('SHA-256:',freeze(rows,a.out))
if __name__=='__main__':main()
