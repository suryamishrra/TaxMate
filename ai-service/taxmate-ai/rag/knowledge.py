"""Local development retrieval index. Offline ingestion only; never indexes user documents."""
import hashlib
import json
import math
import sqlite3
from pathlib import Path

MODEL = 'sentence-transformers/all-MiniLM-L6-v2'
REVISION = '1110a243fdf4706b3f48f1d95db1a4f5529b4d41'
YEAR = 'FY_2025_26'
URL = 'https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1'
SOURCE = 'itd-ay2026-27-salaried'


def parse_html(path):
    from bs4 import BeautifulSoup
    raw = Path(path).read_bytes()
    soup = BeautifulSoup(raw, 'html.parser')
    for element in soup.select('script,style,nav,header,footer'):
        element.decompose()
    text = soup.get_text(' ', strip=True)
    if 'Salaried Individuals for AY 2026-27' not in text or len(text) < 1000:
        raise ValueError('Source extraction is incomplete or does not match AY 2026-27')
    # Tables are retained as a single section: breaking cells can change legal meaning.
    sections = []
    body = soup.find('main') or soup
    for e in body.find_all(['h1','h2','h3','h4','p','li','table']):
        if e.find_parent('table') or e.find_parent('li'):
            continue
        value = ' '.join(e.stripped_strings)
        if value and len(value) >= 20:
            sections.append(value)
    if len(sections) < 5:
        raise ValueError('Insufficient extracted sections')
    return raw, sections


def chunk_sections(sections, target=900):
    if target < 200:
        raise ValueError('Chunk target too small')
    result, current = [], ''
    for s in sections:
        # Preserve long tables/clauses whole, even when exceeding the target.
        if current and len(current) + len(s) + 1 > target:
            result.append(current)
            current = ''
        current = (current + '\n' + s).strip()
    if current:
        result.append(current)
    return result


def embedder():
    from sentence_transformers import SentenceTransformer
    return SentenceTransformer(MODEL, revision=REVISION)


def index(path, db, model, target=900):
    raw, sections = parse_html(path)
    chunks = chunk_sections(sections, target)
    vectors = model.encode(chunks, normalize_embeddings=True, batch_size=16, show_progress_bar=False)
    if len(vectors) != len(chunks) or any(len(v) != 384 for v in vectors):
        raise ValueError('Unexpected embedding dimensions')
    digest = hashlib.sha256(raw).hexdigest()
    with sqlite3.connect(db) as conn:
        conn.execute('CREATE TABLE IF NOT EXISTS metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)')
        conn.execute('CREATE TABLE IF NOT EXISTS chunks (id TEXT PRIMARY KEY, source TEXT, year TEXT, text TEXT, vector TEXT)')
        old = dict(conn.execute('SELECT key,value FROM metadata'))
        model_version = MODEL + '@' + REVISION
        if old and old.get('model') != model_version:
            raise ValueError('Incompatible model: create a separate index')
        conn.execute('DELETE FROM chunks WHERE source=?', (SOURCE,))
        for i, (chunk, vector) in enumerate(zip(chunks, vectors)):
            conn.execute('INSERT INTO chunks VALUES (?,?,?,?,?)', (f'{SOURCE}:{i}', SOURCE, YEAR, chunk, json.dumps([float(x) for x in vector])))
        meta = {'model':model_version, 'source':SOURCE, 'title':'Salaried Individuals for AY 2026-27', 'authority':'Income Tax Department', 'url':URL, 'financial_year':YEAR, 'assessment_year':'2026-27', 'checksum_sha256':digest, 'retrieved':'2026-11-26', 'chunk_target':str(target), 'publication_date':'unknown', 'effective_dates':'unknown'}
        conn.executemany('INSERT OR REPLACE INTO metadata VALUES (?,?)', meta.items())
    return len(chunks)


def search(db, query, year, model, top_k=5):
    if year != YEAR or not query.strip() or not 1 <= top_k <= 20:
        return []
    if not Path(db).is_file():
        return []
    with sqlite3.connect(db) as conn:
        meta = dict(conn.execute('SELECT key,value FROM metadata'))
        if meta.get('model') != MODEL + '@' + REVISION:
            raise ValueError('Incompatible embedding model')
        rows = conn.execute('SELECT id,source,text,vector FROM chunks WHERE year=?', (year,)).fetchall()
    if not rows:
        return []
    q = model.encode([query], normalize_embeddings=True)[0]
    if len(q) != 384:
        raise ValueError('Unexpected embedding dimensions')
    results = []
    for chunk_id, source, text, encoded in rows:
        v = json.loads(encoded)
        if len(v) != len(q):
            raise ValueError('Stored embedding dimension mismatch')
        score = sum(float(a)*float(b) for a,b in zip(q,v))
        if not math.isfinite(score):
            raise ValueError('Invalid similarity')
        results.append({'id':chunk_id,'source':source,'text':text,'score':score,'url':meta['url'],'title':meta['title'],'financial_year':year})
    return sorted(results, key=lambda r:r['score'], reverse=True)[:top_k]
