import signal,sys,types,unittest
from unittest.mock import patch
import main

class OcrSignalLifecycleTests(unittest.TestCase):
 def test_termination_handlers_restored_after_native_initializer(self):
  original={sig:signal.getsignal(sig) for sig in (signal.SIGINT,signal.SIGTERM)}
  def replacement(sig,frame):pass
  fake=types.ModuleType('paddleocr')
  def make(**kwargs):
   signal.signal(signal.SIGTERM,signal.SIG_IGN)
   return object()
  fake.PaddleOCR=make
  try:
   signal.signal(signal.SIGTERM,replacement)
   with patch.dict(sys.modules,{'paddleocr':fake}):main.initialize_ocr()
   self.assertIs(signal.getsignal(signal.SIGTERM),replacement)
   self.assertEqual(signal.getsignal(signal.SIGINT),original[signal.SIGINT])
  finally:
   for sig,handler in original.items():signal.signal(sig,handler)
 def test_handlers_restored_when_initializer_fails(self):
  original=signal.getsignal(signal.SIGTERM);fake=types.ModuleType('paddleocr')
  def fail(**kwargs):signal.signal(signal.SIGTERM,signal.SIG_IGN);raise RuntimeError('synthetic')
  fake.PaddleOCR=fail
  try:
   with patch.dict(sys.modules,{'paddleocr':fake}),self.assertRaises(RuntimeError):main.initialize_ocr()
   self.assertEqual(signal.getsignal(signal.SIGTERM),original)
  finally:signal.signal(signal.SIGTERM,original)
