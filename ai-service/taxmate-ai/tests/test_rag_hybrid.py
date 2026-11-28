import tempfile
import unittest
from pathlib import Path
from bs4 import BeautifulSoup
from rag.hybrid import parse_table, chunk_passages, retrieve

class Tokenizer:
    def encode(self,text,**kwargs): return text.split()
class HybridTests(unittest.TestCase):
    def test_table_retains_headers_and_values(self):
        table=BeautifulSoup('<table><tr><th>Income</th><th>Rate</th></tr><tr><td>0-4 lakh</td><td>0%</td></tr></table>','html.parser').table
        self.assertEqual(parse_table(table),['Income: 0-4 lakh; Rate: 0%'])
    def test_ambiguous_table_is_rejected(self):
        table=BeautifulSoup('<table><tr><th colspan="2">Rate</th></tr><tr><td>0</td><td>5</td></tr></table>','html.parser').table
        with self.assertRaises(ValueError):parse_table(table)
    def test_oversized_passage_rejected_not_truncated(self):
        p=[{'heading':'Section 87A','text':'condition '*300,'kind':'paragraph'}]
        safe,rejected=chunk_passages(p,Tokenizer(),256)
        self.assertEqual(len(safe),0);self.assertEqual(len(rejected),1)
    def test_unknown_year_and_missing_index_abstain(self):
        self.assertEqual(retrieve('/missing','87A','FY_2024_25',None)['status'],'unsupported_year')
        self.assertEqual(retrieve('/missing','87A','FY_2025_26',None)['status'],'no_evidence')
    def test_sections_retained_in_tokenizer(self):
        p=[{'heading':'Section 87A','text':'Rebate applies subject to conditions','kind':'paragraph'}]
        safe,_=chunk_passages(p,Tokenizer(),256)
        self.assertIn('87A',safe[0]['text']);self.assertEqual(safe[0]['heading'],'Section 87A')
if __name__=='__main__': unittest.main()

class PdfTests(unittest.TestCase):
    def test_invalid_pdf_is_rejected(self):
        from rag.hybrid import inspect_pdf
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'bad.pdf';p.write_bytes(b'invalid')
            with self.assertRaises(ValueError): inspect_pdf(p)
    def test_real_official_pdf_page_provenance(self):
        from rag.hybrid import inspect_pdf
        p=Path(__file__).resolve().parents[1]/'rag/data/itr1-ay2026-27-validation.pdf'
        pages=inspect_pdf(p)
        self.assertEqual(pages[9]['page'],10)
        self.assertIn('50000',pages[9]['text'])
        self.assertIn('75000',pages[15]['text'])

class IndexTests(unittest.TestCase):
    def test_idempotent_fts_year_filter_and_no_duplicate_results(self):
        from rag.hybrid import create_index,retrieve
        import sqlite3
        class Model:
            tokenizer=Tokenizer();max_seq_length=256
            def encode(self,texts,**kwargs):return [[1.0]+[0.0]*383 for _ in texts]
        with tempfile.TemporaryDirectory() as d:
            src=Path(d)/'source.html'
            src.write_text('<main><h1>Salaried Individuals for AY 2026-27</h1>'+''.join('<p>Section 87A rebate applies to eligible resident individuals under specified conditions.</p>' for _ in range(30))+'</main>')
            db=str(Path(d)/'index.db');m=Model();first=create_index(src,db,m);second=create_index(src,db,m)
            self.assertEqual(first['indexed'],second['indexed'])
            with sqlite3.connect(db) as c:self.assertEqual(c.execute('select count(*) from evidence').fetchone()[0],first['indexed'])
            for method in ('dense','lexical','hybrid'):
                result=retrieve(db,'section 87A','FY_2025_26',m,method)
                self.assertEqual(len(result['evidence']),1)
                self.assertIn('87A',result['evidence'][0]['text'])
            self.assertEqual(retrieve(db,'87A','FY_2024_25',m)['evidence'],[])
