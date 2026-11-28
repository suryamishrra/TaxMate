"""Pending AI-assisted evidence corrections; no human approval is implied."""
import hashlib
from pathlib import Path
from bs4 import BeautifulSoup
from .hybrid import inspect_pdf
from .knowledge import YEAR

PAY='https://www.incometax.gov.in/iec/foportal/help/all-topics/e-filing-services/tax-payments'
FAQ='https://www.incometax.gov.in/iec/foportal/sites/default/files/2024-07/New%20vs.%20Old%20Regime%20FAQs%20approved%20final.pdf'
GUIDE='https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1'
PS='3c4cdc34654f6bf30942db2c7cd4fb928fc33b822de9753fb14aa1fa4de87319'
FS='2261e834aa5b2ad546f7cf6fbdc8730daa7fc4dcb739fb15aa384dec53389d4b'
N={
'itr1-2026-row-104':'ITR-1 validation reconciles total taxes paid to the sum of TDS, TCS, advance tax and self-assessment tax. TaxMate currently accepts TDS, advance tax and self-assessment tax; it does not model TCS.',
'itr1-2026-row-110':'ITR-1 validation requires the total advance tax reported under Taxes Paid and Verification to reconcile with eligible previous-year deposits in Schedule IT. This is a return-validation reconciliation, not a complete advance-tax payment rule.',
'itr1-2026-row-111':'The source describes a self-assessment tax reconciliation but its assessment-year date wording is ambiguous. Do not use the date as an established rule; seek human clarification against section 140A.',
'itr1-2026-row-112':'For an employee under the old regime, the ITR-1 validation states a ₹50,000 standard-deduction ceiling. Section 16(ia) also limits the deduction to salary when salary is lower; the Department’s older FAQ states this salary-based condition. Verify the provision and FY applicability independently.',
'itr1-2026-row-113':'This is a specific ITR-1 validation defect: TDS credit has been claimed while the corresponding receipts or income have not been offered for tax. It is not a complete statement of TDS eligibility.',
'itr1-2026-row-189':'The ITR-1 validation states that the old regime cannot be selected in the specific case of a revised return under section 139(5) when its original return was filed under section 139(4). Do not generalize to all revised returns.',
'itr1-2026-row-190':'The ITR-1 validation refers to the section 139(1) return deadline for withdrawal from the new regime. AY 2026–27 guidance states that non-business taxpayers may exercise the option each year directly in a return filed by that due date; verify the applicable election and return circumstances.',
'itr1-2026-row-192':'For the old regime, a resident individual with total income not exceeding ₹5,00,000 may be eligible for a rebate of the lesser of 100% of income tax or ₹12,500. Check the scope and any restrictions before applying the rebate.',
'itr1-2026-row-215':'For an employee under the new regime, ITR-1 validation states a ₹75,000 standard-deduction ceiling. Section 16(ia) also limits the deduction to salary when salary is lower; the Department’s older FAQ states this salary-based condition. Verify the provision and FY applicability independently.',
'itd-ay2026-table-17':'FY 2025–26 / AY 2026–27, individual under 60, ordinary-rate scope: old regime taxable income up to ₹2,50,000: nil; above ₹2,50,000 to ₹5,00,000: 5%; above ₹5,00,000 to ₹10,00,000: 20%; above ₹10,00,000: 30%. New regime: up to ₹4,00,000: nil; successive ₹4,00,000 bands up to ₹24,00,000: 5%, 10%, 15%, 20%, 25%; above ₹24,00,000: 30%. Rates apply progressively; verify the original table and footnotes.',
'itd-ay2026-table-22':'Surcharge on income tax: total income up to ₹50 lakh: nil; over ₹50 lakh through ₹1 crore: 10%; over ₹1 crore through ₹2 crore: 15%; over ₹2 crore through ₹5 crore: 25%; over ₹5 crore: old 37%, new 25%. The source says enhanced 25% and 37% surcharge is not levied on section 111A, 112, 112A and dividend income, generally capping surcharge on tax on those incomes at 15%; it notes exceptions for sections 115A, 115AB, 115AC, 115ACA and 115E. Verify applicability and marginal relief under the law.',
'itd-ay2026-table-23':'Resident individuals: old regime rebate up to the lesser of income tax or ₹12,500 when taxable income does not exceed ₹5,00,000; new regime up to the lesser of income tax or ₹60,000 when taxable income does not exceed ₹12,00,000. For the new regime the rebate is limited to tax at section 115BAC(1A) rates; verify special-rate income restrictions and marginal relief separately.',
'itd-ay2026-table-24':'The source describes surcharge marginal relief at income thresholds; the appropriate reference liability at higher thresholds remains unresolved. Keep this evidence pending and do not use it to calculate relief.',
'itd-ay2026-table-29':'In the old-regime guidance, eligible payments under sections 80C, 80CCC and 80CCD(1) share a combined deduction ceiling of ₹1,50,000. Eligibility depends on the actual qualifying payment, applicable conditions and evidence; do not assume unused capacity is a qualifying payment.',
'itd-ay2026-paragraph-cess':'The Department’s AY 2026–27 guidance states health and education cess of 4% on income tax plus applicable surcharge in both regimes.',
'itd-ay2026-paragraph-surcharge-explanation':'The guidance identifies surcharge marginal-relief thresholds at ₹50 lakh, ₹1 crore, ₹2 crore and ₹5 crore for old regime and at ₹50 lakh, ₹1 crore and ₹2 crore for new regime. This threshold summary alone is insufficient to calculate marginal relief.'}

def _read(path,checksum):
 data=Path(path).read_bytes()
 if hashlib.sha256(data).hexdigest()!=checksum:raise ValueError('Supplementary source checksum changed')
 return data

def supplementary(data_dir):
 d=Path(data_dir);s=BeautifulSoup(_read(d/'tax-payments.html',PS),'html.parser')
 text=' '.join(s.get_text(' ',strip=True).split());needle='Self-assessment tax is merely a mode of discharging'
 i=text.find(needle)
 if i<0:raise ValueError('Missing self-assessment source')
 # Record the original answer as extracted, not an inferred payment deadline.
 end=text.find('situation.',i)
 if end<0:raise ValueError('Incomplete self-assessment source')
 payment=text[i:end+len('situation.')]
 _read(d/'regime-faq-2024.pdf',FS);pages=inspect_pdf(d/'regime-faq-2024.pdf');full=' '.join(pages[1]['text'].split());needle='Standard deduction of Rs.50,000 or the amount of salary, whichever is lower'
 if needle not in full:raise ValueError('Missing historical salary-based FAQ')
 specs=[('itd-tax-payments-140a','self_assessment',PAY,PS,None,'Question 21: self-assessment tax for AY 2026–27',payment,'For self-assessment tax for AY 2026–27 on FY 2025–26 income, Department guidance identifies section 140A of the Income-tax Act, 1961 as applicable.','FY-specific guidance; the ambiguous ITR validation row remains unresolved.'),('itd-faq-2024-salary-limit','standard_deduction',FAQ,FS,2,'FAQ 5, page 2',needle,'The Department’s 2024 FAQ states that standard deduction is limited to salary where salary is lower. Its ₹50,000 statement concerns AY 2024–25; it is not evidence of the AY 2026–27 new-regime ceiling.','Historical explanatory FAQ; verify subsequent amendments and FY applicability.')]
 out=[]
 for ident,topic,url,checksum,page,section,original,normalized,exception in specs:
  out.append(dict(id=ident,source_id=ident,title='Income Tax Department tax payment guidance' if page is None else 'New vs Old Tax Regime FAQs, July 2024',authority='Income Tax Department',url=url,source_type='official explanatory guidance',publication_date=None,effective_dates=None,financial_year=YEAR,assessment_year='2026-27',page=page,section=section,provision='140A' if page is None else '16(ia)',topic=topic,original_passage=original,normalized_text=normalized,extraction_method='AI-assisted extraction; not independently human reviewed',review_status='pending_human_review',source_checksum=checksum,retrieved_date='2026-11-26',taxpayer_conditions='Verify the original guidance and applicable statutory provisions.',exceptions=exception,ai_review_findings='New supplementary source; pending independent human review.'))
 return out

def corrected(base,data_dir):
 for r in base:
  if r['id'] not in N:raise ValueError('Unknown original candidate')
  x=dict(r);x['normalized_text']=N[r['id']];x['ai_review_findings']='AI-assisted correction; verify source, conditions and legal applicability. No human approval.'
  x['additional_sources']=([{'url':FAQ,'sha256':FS,'location':'FAQ 5, page 2; historical AY 2024–25 wording'}] if r['id'] in ('itr1-2026-row-112','itr1-2026-row-215') else [{'url':GUIDE,'sha256':'d37329e502e497e5e1939dc3bcad31fc7d135f9496ef0751f04bb2048bffbf91','location':'AY 2026–27, non-business election / rebate table'}] if r['id'] in ('itr1-2026-row-190','itr1-2026-row-192') else [{'url':PAY,'sha256':PS,'location':'Question 21: section 140A'}] if r['id']=='itr1-2026-row-111' else [])
  yield x
 yield from supplementary(data_dir)
