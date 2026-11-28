import sqlite3
import tempfile
import unittest
from pathlib import Path
from rag.knowledge import YEAR, chunk_sections, index, search

class FakeEmbeddings:
    def encode(self, texts, **kwargs):
        return [[1.0] + [0.0]*383 for _ in texts]

class KnowledgeTests(unittest.TestCase):
    def test_chunking_does_not_split_clause(self):
        clause = 'A' * 1100
        self.assertEqual(chunk_sections(['Introduction ' * 3, clause], 200)[-1], clause)

    def test_index_is_idempotent_and_filters_year(self):
        with tempfile.TemporaryDirectory() as d:
            source = Path(d)/'source.html'
            source.write_text('<main><h1>Salaried Individuals for AY 2026-27</h1>' + ''.join('<p>Example statutory clause with sufficient readable information.</p>' for _ in range(30)) + '</main>')
            db = str(Path(d)/'index.sqlite')
            n = index(source, db, FakeEmbeddings())
            self.assertEqual(index(source, db, FakeEmbeddings()), n)
            with sqlite3.connect(db) as conn:
                self.assertEqual(conn.execute('select count(*) from chunks').fetchone()[0], n)
            self.assertTrue(search(db,'80C',YEAR,FakeEmbeddings()))
            self.assertEqual(search(db,'80C','FY_2024_25',FakeEmbeddings()), [])

    def test_invalid_source_rejected(self):
        with tempfile.TemporaryDirectory() as d:
            source=Path(d)/'bad.html'; source.write_text('bad')
            with self.assertRaises(ValueError): index(source,str(Path(d)/'x'),FakeEmbeddings())

if __name__ == '__main__': unittest.main()
