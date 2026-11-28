"""AI-prepared table-reference candidates; no claim of human review."""
import hashlib
from pathlib import Path
from bs4 import BeautifulSoup
from .knowledge import YEAR

CHECKSUM='d37329e502e497e5e1939dc3bcad31fc7d135f9496ef0751f04bb2048bffbf91'
URL='https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1'
SPEC=[(16,'old_new_slabs','Tax slabs: comparison table for individuals under 60; verify heading and all footnotes.'),(21,'surcharge','Surcharge rates by income and regime; verify exceptions and footnotes.'),(22,'rebate_87a','Rebate limits and taxable-income conditions by regime; verify resident eligibility and relief exceptions.'),(23,'surcharge_relief','Marginal relief examples by income range; verify applicable regime and exceptions.'),(28,'80c_shared_limit','Section 80C, 80CCC and 80CCD(1) table; verify combined cap, qualifying payments and exceptions.')]

def prepare(path):
 raw=Path(path).read_bytes()
 if hashlib.sha256(raw).hexdigest()!=CHECKSUM:raise ValueError('Guidance source checksum changed')
 soup=BeautifulSoup(raw,'html.parser');tables=soup.find_all('table');out=[]
 for num,topic,description in SPEC:
  table=tables[num];actual=' '.join(table.stripped_strings)
  if len(actual)<100:raise ValueError('Incomplete source table')
  section=f'AY 2026–27 guidance: HTML table #{num+1} in document order; locate {topic.replace("_"," ")}'
  out.append({'id':f'itd-ay2026-table-{num+1}','source_id':'itd-ay2026-27-salaried','title':'Salaried Individuals for AY 2026–27','authority':'Income Tax Department','url':URL,'source_type':'official explanatory guidance','publication_date':None,'effective_dates':None,'financial_year':YEAR,'assessment_year':'2026-27','page':None,'section':section,'provision':None,'topic':topic,'original_passage':actual,'normalized_text':description+' Refer to the original table; the flattened excerpt is not a complete normalized tax rule.','extraction_method':'AI prepared table reference; original table and footnotes require independent human review','review_status':'pending_human_review','source_checksum':CHECKSUM,'retrieved_date':'2026-11-26','taxpayer_conditions':'Review original table heading and taxpayer eligibility.','exceptions':'Review accompanying footnotes and exceptions; not independently verified.'})
 for ident,topic,needle in [('cess','health_education_cess','Health & Education cess @ 4%'),('surcharge-explanation','surcharge_relief','Marginal relief can be claimed from surcharge')]:
  node=soup.find(string=lambda t:t and needle.lower() in t.lower())
  if node is None: raise ValueError('Missing source paragraph')
  text=' '.join(node.parent.get_text(' ',strip=True).split())
  out.append({'id':f'itd-ay2026-paragraph-{ident}','source_id':'itd-ay2026-27-salaried','title':'Salaried Individuals for AY 2026–27','authority':'Income Tax Department','url':URL,'source_type':'official explanatory guidance','publication_date':None,'effective_dates':None,'financial_year':YEAR,'assessment_year':'2026-27','page':None,'section':f'Applicable Surcharge Rates: paragraph containing {needle}','provision':None,'topic':topic,'original_passage':text,'normalized_text':text,'extraction_method':'AI prepared paragraph; original and context require independent human review','review_status':'pending_human_review','source_checksum':CHECKSUM,'retrieved_date':'2026-11-26','taxpayer_conditions':'Refer to source context and independently verify taxpayer eligibility.','exceptions':'Refer to source context and independently verify exceptions.'})
 return out
