"""Trusted local staging: checksum validation is not verification of official origin."""
import argparse,hashlib,json,os,re
from pathlib import Path
from .priority import REFERENCES
MAX_BYTES=25*1024*1024

def import_source(source_id,input_path,expected_sha256,output_dir):
 if source_id not in REFERENCES:raise ValueError('Unknown source ID')
 if not re.fullmatch(r'[a-f0-9]{64}',expected_sha256):raise ValueError('Expected SHA-256 must be 64 lowercase hexadecimal characters')
 p=Path(input_path)
 if not p.is_file() or p.stat().st_size>MAX_BYTES:raise ValueError('Source missing or exceeds size limit')
 data=p.read_bytes();actual=hashlib.sha256(data).hexdigest()
 if actual!=expected_sha256:raise ValueError('SHA-256 mismatch')
 if data.startswith(b'%PDF-'):extension='pdf'
 elif b'<html' in data[:8192].lower() or b'<!doctype html' in data[:8192].lower():extension='html'
 else:raise ValueError('Expected a PDF or HTML document')
 out=Path(output_dir);out.mkdir(parents=True,exist_ok=True)
 target=out/(source_id+'-'+actual+'.'+extension);receipt=out/(source_id+'-'+actual+'.json')
 # Never overwrite files or mark this as official/authenticated evidence.
 if target.exists() or receipt.exists():raise FileExistsError('Source or receipt already exists')
 fd=os.open(target,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
 try:
  with os.fdopen(fd,'wb') as f:f.write(data)
  info={'source_id':source_id,'declared_official_url':REFERENCES[source_id][0],'sha256':actual,'file':target.name,'status':'unreviewed_local_copy','financial_year_applicability':'unverified','note':'Checksum confirms byte integrity only; origin, content, version and applicability require human review.'}
  with open(receipt,'x',encoding='utf8') as f:json.dump(info,f,indent=2);f.write('\n')
 except Exception:
  target.unlink(missing_ok=True)
  raise
 return info

def main():
 p=argparse.ArgumentParser();p.add_argument('--source-id',choices=sorted(REFERENCES),required=True);p.add_argument('--file',required=True);p.add_argument('--sha256',required=True);p.add_argument('--out-dir',required=True);a=p.parse_args()
 print(json.dumps(import_source(a.source_id,a.file,a.sha256,a.out_dir),indent=2))
if __name__=='__main__':main()
