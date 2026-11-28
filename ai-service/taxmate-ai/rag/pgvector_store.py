"""Isolated reviewed-evidence pgvector store. Never authorizes answer generation.

The public synchronization entry point consumes the existing trusted local review
worksheet and its matching ledger; request-supplied evidence is not accepted.
"""
import json, math, hashlib
from .knowledge import MODEL, REVISION, YEAR
from .review import approved, load_candidates, load_reviews
from .curated_evidence import retrieve as sqlite_retrieve

MODEL_VERSION = MODEL + '@' + REVISION
EVIDENCE_LOCK_KEY = 780254001

def evidence_version(items):
    payload=json.dumps(sorted(items,key=lambda r:r['id']),ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()
    return hashlib.sha256(payload).hexdigest()

def initialize(conn):
    with conn.transaction():
        conn.execute('CREATE EXTENSION IF NOT EXISTS vector')
        conn.execute('CREATE SCHEMA IF NOT EXISTS taxmate_rag')
        conn.execute('CREATE TABLE IF NOT EXISTS taxmate_rag.meta (key text PRIMARY KEY, value text NOT NULL)')
        conn.execute('CREATE TABLE IF NOT EXISTS taxmate_rag.authorization_manifest (singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton), version text NOT NULL, model text NOT NULL, evidence_count integer NOT NULL CHECK (evidence_count >= 0))')
        conn.execute('''CREATE TABLE IF NOT EXISTS taxmate_rag.evidence (
            id text PRIMARY KEY, year text NOT NULL, status text NOT NULL,
            candidate_digest text NOT NULL, source_checksum text NOT NULL,
            model text NOT NULL, record jsonb NOT NULL, embedding vector(384) NOT NULL)''')
        conn.execute('CREATE INDEX IF NOT EXISTS evidence_year_status ON taxmate_rag.evidence(year,status)')
        conn.execute("CREATE INDEX IF NOT EXISTS evidence_fts ON taxmate_rag.evidence USING gin (to_tsvector('english', record->>'normalized_text'))")
        version=conn.execute("SELECT value FROM taxmate_rag.meta WHERE key='model'").fetchone()
        if version and version[0] != MODEL_VERSION: raise ValueError('Embedding model mismatch')
        conn.execute("INSERT INTO taxmate_rag.meta VALUES ('model',%s) ON CONFLICT (key) DO NOTHING",(MODEL_VERSION,))
        conn.execute("INSERT INTO taxmate_rag.meta VALUES ('schema_version','1') ON CONFLICT (key) DO NOTHING")
        schema=conn.execute("SELECT value FROM taxmate_rag.meta WHERE key='schema_version'").fetchone()
        if schema[0]!='1': raise ValueError('Unsupported schema version')

def _sync_reviewed(conn, items, model):
    """Internal primitive; caller must have validated the trusted review ledger."""
    ids=[r['id'] for r in items]
    if len(ids)!=len(set(ids)): raise ValueError('Duplicate evidence IDs')
    for r in items:
        if r.get('review_status')!='human_reviewed' or not r.get('review',{}).get('candidate_digest') or not r.get('source_checksum'): raise ValueError('Unreviewed or incomplete record')
        if len(model.tokenizer.encode(r['normalized_text'],add_special_tokens=True,truncation=False))>model.max_seq_length: raise ValueError('Evidence exceeds embedding limit')
    vectors=model.encode([r['normalized_text'] for r in items],normalize_embeddings=True,show_progress_bar=False) if items else []
    if len(vectors)!=len(items) or any(len(v)!=384 or not all(math.isfinite(float(x)) for x in v) or not any(float(x) for x in v) for v in vectors): raise ValueError('Invalid embedding')
    with conn.transaction():
        conn.execute('SELECT pg_advisory_xact_lock(%s)',(EVIDENCE_LOCK_KEY,))
        conn.execute('DELETE FROM taxmate_rag.evidence')
        for r,v in zip(items,vectors):
            vector='['+','.join(str(float(x)) for x in v)+']'
            conn.execute('INSERT INTO taxmate_rag.evidence VALUES (%s,%s,%s,%s,%s,%s,%s::jsonb,%s::vector)',(r['id'],r['financial_year'],r['review_status'],r['review']['candidate_digest'],r['source_checksum'],MODEL_VERSION,json.dumps(r,ensure_ascii=False),vector))
        conn.execute('INSERT INTO taxmate_rag.authorization_manifest(singleton,version,model,evidence_count) VALUES (true,%s,%s,%s) ON CONFLICT (singleton) DO UPDATE SET version=excluded.version,model=excluded.model,evidence_count=excluded.evidence_count',(evidence_version(items),MODEL_VERSION,len(items)))
    return len(items)

def synchronize(conn, candidates_path, source_path, worksheet_path, ledger_path, model):
    import os
    from contextlib import nullcontext
    from .runtime_lock import evidence_lock
    lock=evidence_lock(exclusive=True) if os.getenv('ASSISTANT_EVIDENCE_LOCK') else nullcontext()
    with lock:
        return _synchronize_locked(conn,candidates_path,source_path,worksheet_path,ledger_path,model)

def _synchronize_locked(conn, candidates_path, source_path, worksheet_path, ledger_path, model):
    records=load_candidates(candidates_path,source_path)
    reviews=load_reviews(worksheet_path,records)
    with open(ledger_path,encoding='utf-8') as f: ledger=json.load(f)
    if ledger.get('schema')!=1 or ledger.get('reviews')!=reviews: raise ValueError('Ledger does not match validated worksheet')
    return _sync_reviewed(conn,approved(records,reviews),model)

def retrieve(conn, query, year, model, method='hybrid', k=5):
    from .hybrid import tokens
    if year!=YEAR: return {'status':'unsupported_year','evidence':[]}
    if not query or not tokens(query): return {'status':'ambiguous','evidence':[]}
    if method not in ('dense','lexical','hybrid') or not 1<=k<=20: raise ValueError('Invalid retrieval options')
    meta=conn.execute("SELECT value FROM taxmate_rag.meta WHERE key='model'").fetchone()
    if not meta or meta[0]!=MODEL_VERSION: raise ValueError('Embedding model mismatch')
    dense=[];lex=[]
    if method!='lexical':
        q=model.encode([query],normalize_embeddings=True)[0]
        if len(q)!=384 or not all(math.isfinite(float(x)) for x in q) or not any(float(x) for x in q): raise ValueError('Invalid embedding')
        vector='['+','.join(str(float(x)) for x in q)+']'
        dense=conn.execute("SELECT id,record FROM taxmate_rag.evidence WHERE year=%s AND status='human_reviewed' ORDER BY embedding <=> %s::vector,id",(year,vector)).fetchall()
    if method!='dense':
        lex=conn.execute("SELECT id,record FROM taxmate_rag.evidence WHERE year=%s AND status='human_reviewed' AND to_tsvector('english',record->>'normalized_text') @@ plainto_tsquery('english',%s) ORDER BY ts_rank(to_tsvector('english',record->>'normalized_text'),plainto_tsquery('english',%s)) DESC,id",(year,query,query)).fetchall()
    scores={};records={}
    for rows in (dense,lex):
        for rank,(ident,record) in enumerate(rows,1):
            scores[ident]=scores.get(ident,0)+1/(60+rank);records[ident]=record
    ids=sorted(scores,key=lambda ident:(-scores[ident],ident))[:k]
    return {'status':'insufficient_evidence','evidence':[dict(records[x],rank=i+1,ranking_score=scores[x]) for i,x in enumerate(ids)],'notice':'Retrieval does not authorize generation.'}
