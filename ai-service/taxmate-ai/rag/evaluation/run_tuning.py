"""Exploratory literal-term smoke test, not an independently labeled relevance evaluation."""
import json, sys
from pathlib import Path
from rag.knowledge import YEAR, embedder, search

rows=json.loads((Path(__file__).parent/'tuning.json').read_text())
model=embedder(); found=0
for row in rows:
    results=search(sys.argv[1],row['question'],YEAR,model,5)
    ranks=[i+1 for i,r in enumerate(results) if row['expected_literal'] in r['text'].lower()]
    found += bool(ranks)
    print(row['id'], 'first literal match:', ranks[0] if ranks else 'none')
print('literal-term hit@5:',found,'/',len(rows), '(not evidence relevance)')
