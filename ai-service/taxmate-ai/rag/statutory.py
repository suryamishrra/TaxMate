"""Pending source-linked statutory candidates; no human approval implied."""
from copy import deepcopy
from pathlib import Path
import hashlib
from .priority import PRIORITY, REFERENCES
ROOT=Path(__file__).resolve().parents[3]
SOURCES={'finance2024':('256436.pdf','16bf85c2bd66af15ba709816a8fd00501a9092e21ae3c9576537a435825ac73a'),'finance2025':('262125.pdf','6eb45d58a1859b5a25ab3d4ce9a56726121662d76b2ce3ee3b87b66274d42dd6'),'incomeact2026':('Income_Tax_Act_1961_as_amended_by_FA_Act_2026 (1).pdf','ecdd7ea6ef58415848a0bca8f88854c23f52dcb830e9ce7eb42b4520f30db2fc')}
REFS={'itd-ay2026-table-17':[('finance2025','PDF pp. 24–25 section 25; p. 62 Part III (withholding/advance tax); old-regime assessment charging authority unresolved'),('incomeact2026','PDF pp. 568–569 section 115BAC')], 'itr1-2026-row-112':[('incomeact2026','PDF p. 165 section 16(ia) and footnotes')], 'itr1-2026-row-215':[('finance2024','PDF p. 21 section 10'),('incomeact2026','PDF p. 165 section 16(ia), proviso and footnotes')], 'itd-ay2026-table-29':[('incomeact2026','PDF pp. 407 and 568–569 sections 80CCE and 115BAC; review 80C qualifying payments')], 'itd-ay2026-table-23':[('finance2025','PDF p. 23 section 20'),('incomeact2026','PDF p. 508 section 87A and footnotes')], 'itd-ay2026-paragraph-cess':[('finance2025','PDF pp. 15–16 section 2(11)–(12); assessment-year charging authority unresolved')]}
EXTRA=[('statute-288a-rounding','rounding_income','288A',1036,'The amount of total income computed in accordance with the foregoing provisions of this Act shall be rounded off to the nearest multiple of ten rupees','Ignore paise; round total income to nearest ten rupees, increasing when the final rupee digit is five or more and otherwise reducing.','Verify year applicability.'),('statute-288b-rounding','rounding_payable_refund','288B',1036,'Any amount payable, and the amount of refund due, under the provisions of this Act shall be rounded off to the nearest multiple of ten rupees','For amount payable or refund due, ignore paise and round to nearest ten rupees: five or more increases and below five decreases.','See continuation on PDF p. 1037 and verify year applicability.'),('statute-87a-marginal-relief','rebate_marginal_relief','87A',508,'the income-tax payable on such total income exceeds the amount by which the total income is in excess of','For an eligible resident individual under section 115BAC(1A), marginal rebate applies above ₹12 lakh where income tax exceeds income above ₹12 lakh, subject to the statutory slab-rate tax restriction.','Review Finance Act 2025 section 20, the 2026 consolidation footnote and special-rate interactions.')]
def statutory_candidates(records,root=ROOT):
 for name,(file,sha) in SOURCES.items():
  p=Path(root)/'docs'/'official_sources'/file
  if not p.is_file() or hashlib.sha256(p.read_bytes()).hexdigest()!=sha: raise ValueError('Statutory source checksum mismatch: '+name)
 out=deepcopy(list(records))
 for r in out:
  if r['id'] in PRIORITY:
   for sid,location in REFS[r['id']]:
    filename,sha=SOURCES[sid];url,title=REFERENCES[sid]
    r.setdefault('additional_sources',[]).append({'id':sid,'url':url,'title':title,'sha256':sha,'location':location,'local_file':'docs/official_sources/'+filename,'status':'unreviewed_local_copy'})
   r['ai_review_findings']+=' Statutory sources linked for independent review; checksum does not prove authenticity or applicability.'
   if r['id']=='itd-ay2026-table-23':r['exceptions']+=' Verify marginal relief separately and the cap tied to section 115BAC(1A) rates; inspect 2026 consolidation footnotes.'
   if r['id']=='itd-ay2026-table-29':r['exceptions']+=' Verify section 115BAC restrictions and payment qualifications.'
 filename,sha=SOURCES['incomeact2026'];url,title=REFERENCES['incomeact2026']
 for ident,topic,section,page,excerpt,text,exceptions in EXTRA:
  out.append({'id':ident,'source_id':'incomeact2026','title':title,'authority':'Income Tax Department','url':url,'source_type':'consolidated statutory text, local copy','publication_date':None,'effective_dates':'applicability requires independent verification','financial_year':'FY_2025_26','assessment_year':'2026-27','page':page,'section':'Section '+section,'provision':section,'topic':topic,'original_passage':excerpt,'normalized_text':text,'extraction_method':'AI visual inspection of source page; pending human review','review_status':'pending_human_review','source_checksum':sha,'retrieved_date':'2026-11-27','taxpayer_conditions':'Verify original section and all relevant amendments.','exceptions':exceptions,'ai_review_findings':'AI-assisted candidate only; not human approved.'})
 return out
