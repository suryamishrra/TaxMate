"""Final-source review proposal. Prior versions and all approval guards are retained."""
from copy import deepcopy
from pathlib import Path
import hashlib
from .priority import REFERENCES
from .statutory import ROOT

SOURCES={
 'taxamend2025':('265618.pdf','efaae5fa7915248ae266fcaf8460a2a3bc0453c8d611ad706585e585d28800ba'),
 'finance2026':('271439.pdf','f01136356e61b2534328153941a68f13afd06fe8587d347757c89101d9cc564f')}
REFS={
 'itd-ay2026-table-17':[('finance2026','PDF p.2 s.2(1); p.80 First Schedule Part I-A Paragraph A(I), AY 2026–27 assessment')],
 'itr1-2026-row-112':[('taxamend2025','PDF p.2 s.3; s.16(ia) proviso amendment effective retrospectively 1 April 2025')],
 'itr1-2026-row-215':[('taxamend2025','PDF p.2 s.3; s.16(ia) proviso amendment effective retrospectively 1 April 2025')],
 'itd-ay2026-table-23':[('finance2026','PDF p.79 s.161, Finance Act 2025 s.20 amendment; effective retrospectively 1 April 2025')],
 'statute-87a-marginal-relief':[('finance2026','PDF p.79 s.161, changes both to all in Finance Act 2025 s.20(a)(ii); effective retrospectively 1 April 2025')],
 'itd-ay2026-paragraph-cess':[('finance2026','PDF p.9 s.2(6), AY 2026–27 assessment cess on tax and surcharge')],
 'itd-ay2026-table-22':[('finance2026','PDF p.7 s.2(4)(b) Table entry 10; pp.82–83 First Schedule Part I-A Paragraph F Table 1')],
 'itd-ay2026-table-24':[('finance2026','PDF pp.8–9 s.2(5) and Table entry 6; p.84 First Schedule Part I-A Paragraph F Table 2')],
 'itd-ay2026-paragraph-surcharge-explanation':[('finance2026','PDF pp.8–9 s.2(5) Table entry 6; p.84 First Schedule Part I-A Paragraph F Table 2')]}

def final_candidates(records,root=ROOT):
 for name,(filename,sha) in SOURCES.items():
  path=Path(root)/'docs'/'official_sources'/filename
  if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest()!=sha:raise ValueError('Final statutory source checksum mismatch: '+name)
 out=deepcopy(list(records))
 for r in out:
  for sid,location in REFS.get(r['id'],[]):
   filename,sha=SOURCES[sid];url,title=REFERENCES[sid]
   r.setdefault('additional_sources',[]).append({'id':sid,'url':url,'title':title,'sha256':sha,'location':location,'local_file':'docs/official_sources/'+filename,'status':'unreviewed_local_copy'})
   r['ai_review_findings']+=' New statutory source linked; independent human review and applicability confirmation remain required.'
  key=r['id']
  if key=='itd-ay2026-table-22':
   r['normalized_text']='For FY 2025–26 / AY 2026–27, within the supported resident-individual under-60, ordinary slab-rate income scope, surcharge on income tax is nil up to ₹50 lakh; 10% above ₹50 lakh through ₹1 crore; 15% above ₹1 crore through ₹2 crore; old regime 25% above ₹2 crore through ₹5 crore and 37% above ₹5 crore; new regime 25% above ₹2 crore. Apply applicable surcharge marginal relief before cess.'
   r['taxpayer_conditions']='Resident individual under 60 with ordinary slab-rate income; FY 2025–26 / AY 2026–27. Thresholds refer to total income.'
   r['exceptions']='Special-rate income, capital gains and dividend income require statutory apportionment and threshold rules and are outside this candidate and TaxMate scope; do not generalize this ordinary-income summary. Independent human review required.'
  if key=='itd-ay2026-table-24':
   r['ai_review_findings']+=' Statutory formula caps income tax plus surcharge by tax plus applicable surcharge at the threshold plus excess income; reviewer must validate the reference liability and boundary cases. Approval guard remains active.'
   r['exceptions']+=' Formula is surcharge marginal relief, not the separate section 87A rebate marginal relief; applicability and higher-threshold reference liability require independent review.'
  if key=='itd-ay2026-paragraph-surcharge-explanation':
   r['exceptions']+=' Surcharge marginal-relief cap uses threshold income-tax plus applicable surcharge, not section 87A rebate marginal relief; consult statutory formula and conditions.'
  if key=='statute-87a-marginal-relief':
   r['exceptions']+=' Finance Act 2026 s.161 replaces both with all in Finance Act 2025 s.20(a)(ii), deemed effective 1 April 2025; read with s.20 effective 1 April 2026 and the s.87A text. This is rebate marginal relief, distinct from surcharge marginal relief.'
  if key in ('itd-ay2026-table-17','itd-ay2026-paragraph-cess'):
   r['exceptions']+=' Finance Act 2026 s.2 and First Schedule Part I-A apply to AY 2026–27 under the 1961 Act; do not substitute s.3 or Part I-B.'
 return out
