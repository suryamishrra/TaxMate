"""Experimental, offline retrieval. Unsupported or ambiguous extraction is excluded."""
import hashlib
import json
import math
import re
import sqlite3
from pathlib import Path
from bs4 import BeautifulSoup
from .knowledge import MODEL, REVISION, YEAR

TOKEN_PATTERN = re.compile(r'[a-z]+|\d+[a-z]*', re.I)

def tokens(text):
    return TOKEN_PATTERN.findall(text.lower())

def parse_table(table):
    # Ambiguous spans/nesting cannot safely be reconstructed as independent rows.
    if table.find('table') or table.select('[rowspan], [colspan]'):
        raise ValueError('Nested or spanning table needs manual review')
    rows = [[c.get_text(' ', strip=True) for c in tr.find_all(['th','td'], recursive=False)] for tr in table.find_all('tr')]
    rows = [r for r in rows if r]
    if len(rows)<2 or not table.find('th') or any(len(r)!=len(rows[0]) for r in rows):
        raise ValueError('Table headers or row alignment are ambiguous')
    headers=rows[0]
    if not all(headers): raise ValueError('Empty table header')
    return ['; '.join(f'{h}: {v}' for h,v in zip(headers,row)) for row in rows[1:]]

def extract(path):
    raw=Path(path).read_bytes(); soup=BeautifulSoup(raw,'html.parser')
    if len(raw)<1000 or 'Salaried Individuals for AY 2026-27' not in soup.get_text(' ',strip=True):
        raise ValueError('Unexpected or unreadable source')
    for e in soup.select('script,style,header,footer,nav'):e.decompose()
    heading='Salaried Individuals for AY 2026-27'; passages=[]; rejected=[]
    for e in (soup.find('main') or soup).find_all(['h1','h2','h3','h4','p','li','table']):
        if e.find_parent(['table','li']): continue
        value=e.get_text(' ',strip=True)
        if e.name.startswith('h'):
            if value: heading=value
        elif e.name=='table':
            try:
                passages.extend({'heading':heading,'text':row,'kind':'table_row'} for row in parse_table(e))
            except ValueError as ex: rejected.append({'heading':heading,'reason':str(ex)})
        elif len(value)>=20:
            passages.append({'heading':heading,'text':value,'kind':'paragraph'})
    if len(passages)<5: raise ValueError('Insufficient extraction')
    return raw, passages, rejected

def chunk_passages(passages, tokenizer, max_tokens=256):
    # Fail closed on oversized passages: arbitrary splitting can detach legal conditions.
    chunks=[]; rejected=[]
    for p in passages:
        text=p['heading']+'\n'+p['text']
        count=len(tokenizer.encode(text,add_special_tokens=True,truncation=False))
        item={**p,'text':text,'token_count':count}
        (chunks if count<=max_tokens else rejected).append(item)
    return chunks,rejected

def create_index(source,db,model):
    raw, passages, bad_tables=extract(source)
    chunks, too_long=chunk_passages(passages,model.tokenizer,model.max_seq_length)
    if not chunks: raise ValueError('No safe chunks')
    vectors=model.encode([x['text'] for x in chunks],normalize_embeddings=True,batch_size=16,show_progress_bar=False)
    if len(vectors)!=len(chunks) or any(len(v)!=384 or not all(math.isfinite(float(x)) for x in v) for v in vectors):raise ValueError('Invalid embeddings')
    version=MODEL+'@'+REVISION
    with sqlite3.connect(db) as c:
        c.execute('CREATE TABLE IF NOT EXISTS metadata(key TEXT PRIMARY KEY,value TEXT NOT NULL)')
        c.execute('CREATE TABLE IF NOT EXISTS evidence(id TEXT PRIMARY KEY,source_id TEXT,year TEXT,heading TEXT,kind TEXT,text TEXT,vector TEXT)')
        c.execute('CREATE VIRTUAL TABLE IF NOT EXISTS evidence_fts USING fts5(id UNINDEXED,text)')
        meta=dict(c.execute('SELECT key,value FROM metadata'))
        if meta and meta.get('model')!=version: raise ValueError('Embedding model mismatch')
        c.execute('DELETE FROM evidence');c.execute('DELETE FROM evidence_fts')
        for i,(p,v) in enumerate(zip(chunks,vectors)):
            ident='itd-ay2026-27-salaried:'+str(i)
            c.execute('INSERT INTO evidence VALUES(?,?,?,?,?,?,?)',(ident,'itd-ay2026-27-salaried',YEAR,p['heading'],p['kind'],p['text'],json.dumps([float(x) for x in v])))
            c.execute('INSERT INTO evidence_fts VALUES(?,?)',(ident,p['text']))
        data={'model':version,'url':'https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1','title':'Salaried Individuals for AY 2026-27','authority':'Income Tax Department','checksum':hashlib.sha256(raw).hexdigest(),'year':YEAR,'retrieved':'2026-11-26','assessment_year':'2026-27','type':'official guidance','publication_date':'unknown','effective_dates':'unknown','extraction_status':'partial - rejected items excluded'}
        c.executemany('INSERT OR REPLACE INTO metadata VALUES(?,?)',data.items())
    return {'indexed':len(chunks),'rejected_tables':bad_tables,'rejected_oversize':too_long,'max_tokens':model.max_seq_length}

def retrieve(db,query,year,model,method='hybrid',top_k=5):
    if year!=YEAR:return {'status':'unsupported_year','evidence':[]}
    terms=tokens(query)
    if not terms:return {'status':'clarification_required','evidence':[]}
    if not Path(db).is_file():return {'status':'no_evidence','evidence':[]}
    if method not in ('dense','lexical','hybrid') or not 1<=top_k<=20:raise ValueError('Invalid retrieval options')
    with sqlite3.connect(db) as c:
        meta=dict(c.execute('SELECT key,value FROM metadata'))
        if meta.get('model')!=MODEL+'@'+REVISION:raise ValueError('Embedding model mismatch')
        rows=c.execute('SELECT id,source_id,heading,kind,text,vector FROM evidence WHERE year=?',(year,)).fetchall()
        # Match exact terms safely as quoted FTS syntax, joined with OR.
        expression=' OR '.join('"'+x+'"' for x in dict.fromkeys(terms))
        lex=c.execute('SELECT f.id,bm25(evidence_fts) FROM evidence_fts f JOIN evidence e ON e.id=f.id WHERE evidence_fts MATCH ? AND e.year=? ORDER BY bm25(evidence_fts)',(expression,year)).fetchall()
    if not rows:return {'status':'no_evidence','evidence':[]}
    dense=[]
    if method!='lexical':
        q=model.encode([query],normalize_embeddings=True)[0]
        if len(q)!=384:raise ValueError('Embedding dimension mismatch')
        for row in rows:
            v=json.loads(row[5]);
            if len(v)!=384:raise ValueError('Embedding dimension mismatch')
            dense.append((row[0],sum(float(a)*float(b) for a,b in zip(q,v))))
        dense.sort(key=lambda a:(-a[1],a[0]))
    scores={}; ds=dict(dense); ls=dict(lex)
    for ranking in ([dense] if method=='dense' else [lex] if method=='lexical' else [dense,lex]):
        for rank,(ident,_) in enumerate(ranking,1): scores[ident]=scores.get(ident,0)+1/(60+rank)
    byid={r[0]:r for r in rows};out=[];seen=set()
    for ident in sorted(scores,key=lambda k:(-scores[k],k)):
        r=byid[ident]; normalized=' '.join(r[4].lower().split())
        if normalized in seen:continue
        seen.add(normalized)
        out.append({'chunk_id':ident,'source_id':r[1],'title':meta['title'],'url':meta['url'],'heading':r[2],'year':year,'text':r[4],'dense_score':ds.get(ident),'lexical_bm25':ls.get(ident),'fusion_score':scores[ident],'rank':len(out)+1})
        if len(out)>=top_k:break
    # Similarity alone cannot establish legal sufficiency or applicability.
    return {'status':'potentially_relevant_unverified' if out else 'no_evidence','evidence':out}

def inspect_pdf(path):
    """Extract per-page text for review only; never auto-index multi-column PDF material."""
    import pypdfium2
    if not Path(path).read_bytes()[:5] == b'%PDF-':
        raise ValueError('Not a PDF')
    try:
        pdf=pypdfium2.PdfDocument(str(path))
        pages=[]
        try:
            for i in range(len(pdf)):
                page=pdf[i]
                try:
                    textpage=page.get_textpage()
                    try: pages.append({'page':i+1,'text':textpage.get_text_range()})
                    finally: textpage.close()
                finally: page.close()
        finally: pdf.close()
    except Exception as exc:
        raise ValueError('Unreadable PDF') from exc
    if not pages or sum(len(p['text'].strip()) for p in pages)<100:
        raise ValueError('Insufficient PDF text')
    return pages
