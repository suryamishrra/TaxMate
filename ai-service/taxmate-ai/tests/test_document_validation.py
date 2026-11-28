"""API validation tests avoid loading OCR model weights."""
import importlib.util
import io
import sys
import types
import unittest
from pathlib import Path
from unittest.mock import patch

from fastapi.testclient import TestClient
from PIL import Image

class FakeOCR:
    def __init__(self, **kwargs): pass
    def predict(self, path): raise RuntimeError('internal failure')

stub = types.ModuleType('paddleocr')
stub.PaddleOCR = FakeOCR
with patch.dict(sys.modules, {'paddleocr': stub}):
    spec = importlib.util.spec_from_file_location('taxmate_ocr_validation', Path(__file__).resolve().parents[1] / 'main.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
client = TestClient(module.app, raise_server_exceptions=False)

class DocumentValidationTests(unittest.TestCase):
    def test_corrupt_pdf_is_client_error(self):
        response = client.post('/extract', files={'file': ('bad.pdf', b'%PDF-not a PDF', 'application/pdf')})
        self.assertEqual(response.status_code, 400)
        self.assertNotIn('Traceback', response.text)

    def test_corrupt_image_and_unsupported_type(self):
        response = client.post('/extract', files={'file': ('bad.png', b'\x89PNG\r\n\x1a\ninvalid', 'image/png')})
        self.assertEqual(response.status_code, 400)
        response = client.post('/extract', files={'file': ('bad.txt', b'text', 'text/plain')})
        self.assertEqual(response.status_code, 400)

    def test_internal_ocr_error_remains_server_error_and_temp_is_removed(self):
        content = io.BytesIO()
        Image.new('RGB', (8, 8), 'white').save(content, format='PNG')
        seen = []
        def fail(path):
            seen.append(Path(path))
            raise RuntimeError('sensitive internal error')
        with patch.object(module.ocr, 'predict', side_effect=fail):
            response = client.post('/extract', files={'file': ('valid.png', content.getvalue(), 'image/png')})
        self.assertEqual(response.status_code, 500)
        self.assertNotIn('sensitive internal error', response.text)
        self.assertTrue(seen)
        self.assertFalse(seen[0].exists())
