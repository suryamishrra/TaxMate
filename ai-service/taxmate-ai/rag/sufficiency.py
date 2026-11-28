"""Conservative evidence gate: ranking and mention of a section are never proof."""
from .knowledge import YEAR

def assess(*,year,query_kind,records,required_fields=()):
 if year!=YEAR:return {'status':'unsupported_financial_year','evidence':[]}
 if query_kind=='ambiguous':return {'status':'ambiguous_question','evidence':[]}
 if query_kind=='out_of_domain':return {'status':'out_of_domain','evidence':[]}
 if not records:return {'status':'empty_knowledge_corpus','evidence':[]}
 relevant=[r for r in records if r.get('applicable_year')==year and r.get('selected_for_question') is True]
 if not relevant:return {'status':'incomplete_approved_evidence','evidence':[]}
 pending=[r for r in relevant if r.get('review_status')!='human_reviewed']
 approved=[r for r in relevant if r.get('review_status')=='human_reviewed' and r.get('source_url') and r.get('source_checksum')]
 if not approved:return {'status':'pending_review_evidence' if pending else 'incomplete_approved_evidence','evidence':[]}
 # Conflict markers are explicit review artifacts, never guessed from rankings.
 values={}
 for record in approved:
  for key,value in record.get('claims',{}).items():
   if key in values and values[key]!=value:return {'status':'conflicting_evidence','evidence':[]}
   values[key]=value
 if any(k not in values or values[k] in ('',None) for k in required_fields):return {'status':'incomplete_approved_evidence','evidence':[]}
 # Until independently reviewed, versioned question-to-evidence sufficiency rules exist,
 # even a record containing requested fields cannot authorize generated answers.
 return {'status':'applicable_approved_evidence','evidence':approved,'generation_eligible':False,'reason':'Independent sufficiency policy has not been validated.'}
