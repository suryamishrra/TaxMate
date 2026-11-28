"""Experimental narrow scope policy; never authorizes application generation."""
from .knowledge import YEAR

ASSESSMENT_YEAR='2026-27'
CATEGORIES={
 'slabs':'itd-ay2026-table-17',
 'old_standard_deduction':'itr1-2026-row-112',
 'new_standard_deduction':'itr1-2026-row-215',
 '80c_shared_limit':'itd-ay2026-table-29',
 'basic_rebate':'itd-ay2026-table-23',
 'cess':'itd-ay2026-paragraph-cess'}

def assess_scope(*,year,assessment_year,categories,taxpayer,evidence,conflicts=None):
 def no(status):return {'status':status,'evidence':[],'generation_eligible':False}
 if year!=YEAR or assessment_year!=ASSESSMENT_YEAR:return no('unsupported_year')
 if not isinstance(categories,list) or not categories or len(categories)!=len(set(categories)):return no('clarification_required')
 if any(c not in CATEGORIES for c in categories):return no('unsupported_question')
 if not isinstance(taxpayer,dict):return no('clarification_required')
 required={'resident':True,'under_60':True,'ordinary_income_only':True}
 if any(k not in taxpayer or type(taxpayer[k]) is not bool for k in required):return no('clarification_required')
 if any(taxpayer[k]!=v for k,v in required.items()):return no('unsupported_taxpayer_scope')
 if conflicts is None:return no('clarification_required')
 if not isinstance(evidence,list) or not isinstance(conflicts,(list,tuple)):return no('invalid_evidence')
 if conflicts:return no('conflicting_evidence')
 ids=[r.get('id') for r in evidence if isinstance(r,dict)]
 if len(ids)!=len(evidence) or len(ids)!=len(set(ids)):return no('invalid_evidence')
 byid={r['id']:r for r in evidence}
 required_ids=[CATEGORIES[c] for c in categories]
 if any(i not in byid for i in required_ids):return no('incomplete_approved_evidence')
 for ident in required_ids:
  r=byid[ident]
  if r.get('review_status')!='human_reviewed' or r.get('financial_year')!=YEAR or r.get('assessment_year')!=ASSESSMENT_YEAR or not r.get('source_checksum') or not r.get('review',{}).get('candidate_digest') or not r.get('normalized_text'):return no('incomplete_approved_evidence')
 return {'status':'applicable_approved_evidence','evidence':[byid[i] for i in required_ids],'generation_eligible':False,'reason':'Experimental policy; not independently validated.'}

def assess_current(*,candidates,source,worksheet,ledger,year,assessment_year,categories,taxpayer,conflicts=None):
 """Resolve evidence only from the current trusted ledger; never accept caller evidence."""
 from .verified_retrieval import current_approved
 try: evidence=list(current_approved(candidates,source,worksheet,ledger).values())
 except (OSError,ValueError,KeyError,TypeError):return {'status':'invalid_or_stale_evidence','evidence':[],'generation_eligible':False}
 return assess_scope(year=year,assessment_year=assessment_year,categories=categories,taxpayer=taxpayer,evidence=evidence,conflicts=conflicts)

def deterministic_response(result):
 if result.get('status')!='applicable_approved_evidence':return {'status':result.get('status','invalid_evidence'),'claims':[]}
 return {'status':'EVIDENCE_EXTRACTS','claims':[{'text':r['normalized_text'],'evidence_ids':[r['id']]} for r in result['evidence']]}

def constrain_model_output(raw,result):
 """Allow only an ordered exact permutation of trusted evidence extracts; no paraphrase."""
 import json
 allowed=deterministic_response(result)
 if allowed['status']!='EVIDENCE_EXTRACTS':return allowed
 try:
  obj=json.loads(raw)
  if not isinstance(obj,dict) or set(obj)!={'claims'} or not isinstance(obj['claims'],list):raise ValueError()
  claims=obj['claims'];expected=allowed['claims']
  if len(claims)!=len(expected) or any(not isinstance(c,dict) or set(c)!={'text','evidence_ids'} for c in claims):raise ValueError()
  if sorted((c['text'],tuple(c['evidence_ids'])) for c in claims)!=sorted((c['text'],tuple(c['evidence_ids'])) for c in expected):raise ValueError()
  return {'status':'EVIDENCE_EXTRACTS','claims':claims}
 except (ValueError,KeyError,TypeError):return {'status':'rejected_unsupported_output','claims':[]}
