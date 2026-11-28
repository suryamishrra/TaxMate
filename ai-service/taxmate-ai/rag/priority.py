"""Six pending priority candidates and unacquired reference metadata."""
from copy import deepcopy
PRIORITY=('itd-ay2026-table-17','itr1-2026-row-112','itr1-2026-row-215','itd-ay2026-table-29','itd-ay2026-table-23','itd-ay2026-paragraph-cess')
REFERENCES={
 'taxamend2025':('https://egazette.gov.in/WriteReadData/2025/265618.pdf','Taxation Laws (Amendment) Act, 2025'),
 'finance2026':('https://egazette.gov.in/WriteReadData/2026/271439.pdf','Finance Act, 2026'),
 'finance2024':('https://egazette.gov.in/WriteReadData/2024/256436.pdf','Finance (No. 2) Act, 2024'),
 'finance2025':('https://egazette.gov.in/WriteReadData/2025/262125.pdf','Finance Act, 2025'),
 'incomeact2026':('https://www.incometaxindia.gov.in/documents/d/guest/income_tax_act_1961_as_amended_by_fa_act_2026-1-pdf','Income-tax Act, 1961, as amended by Finance Act 2026'),
 'section16':('https://wmstatic-prd.incometaxindia.gov.in/web/guest/w/section-16-63','Income-tax Act 1961, section 16(ia)'),
 'section80cce':('https://www.incometaxindia.gov.in/w/section-80cce-21','Income-tax Act 1961, section 80CCE'),
 'section87a':('https://wm.incometaxindia.gov.in/w/section-87a-24','Income-tax Act 1961, section 87A base provision'),
 'finance2025s20':('https://wmstatic-prd.incometaxindia.gov.in/web/guest/w/section-20-111','Finance Act 2025, section 20 amendment of section 87A')}
REFS={'itr1-2026-row-112':['section16'],'itr1-2026-row-215':['section16'],'itd-ay2026-table-29':['section80cce'],'itd-ay2026-table-23':['section87a','finance2025s20']}
SLABS=('FY 2025–26 / AY 2026–27; individual under 60; ordinary-rate income. '
 'Old regime: up to ₹2,50,000: 0%; above ₹2,50,000 through ₹5,00,000: 5%; '
 'above ₹5,00,000 through ₹10,00,000: 20%; above ₹10,00,000: 30%. '
 'New regime: ₹0 through ₹4,00,000: 0%; above ₹4,00,000 through ₹8,00,000: 5%; '
 'above ₹8,00,000 through ₹12,00,000: 10%; above ₹12,00,000 through ₹16,00,000: 15%; '
 'above ₹16,00,000 through ₹20,00,000: 20%; above ₹20,00,000 through ₹24,00,000: 25%; '
 'above ₹24,00,000 with no upper limit: 30%. Rates apply progressively. Verify source table, conditions and footnotes.')

def prioritized(records):
 result=[]
 for key in (*PRIORITY,*(r['id'] for r in records if r['id'] not in PRIORITY)):
  record=deepcopy(next(r for r in records if r['id']==key))
  if key in PRIORITY:
   record['review_priority']='initial_limited_release_candidate'
   if key=='itd-ay2026-table-17':record['normalized_text']=SLABS
   record['ai_review_findings']+=' Priority candidate; no human approval or generation eligibility.'
   for ref in REFS.get(key,[]):
    url,title=REFERENCES[ref]
    record.setdefault('additional_sources',[]).append({'id':ref,'url':url,'title':title,'sha256':None,'location':'Exact statutory section; acquire and verify version and applicable amendments','status':'not_acquired'})
   if key=='itd-ay2026-table-23':record['exceptions']+=' Read section 87A with applicable amendments; do not rely on superseded thresholds.'
  result.append(record)
 return result
