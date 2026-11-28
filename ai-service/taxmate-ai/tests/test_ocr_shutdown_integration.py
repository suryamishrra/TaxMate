"""Opt-in real Uvicorn/PaddleOCR lifecycle test; uses synthetic images and local ports."""
import io,os,signal,socket,subprocess,sys,tempfile,threading,time,unittest
from pathlib import Path
import requests
from PIL import Image,ImageDraw

@unittest.skipUnless(os.getenv('TAXMATE_OCR_SHUTDOWN_INTEGRATION')=='1','real OCR shutdown integration not requested')
class RealShutdownTests(unittest.TestCase):
 def test_idle_active_and_restart(self):
  root=Path(__file__).resolve().parents[1]
  with tempfile.TemporaryDirectory() as d:
   d=Path(d);wrapper=d/'ocr_instrumented.py'
   wrapper.write_text("import main\n_original = main.ocr.predict\ndef predict(*a, **kw):\n print('TEST_INFERENCE_STARTED',flush=True)\n result=_original(*a,**kw)\n print('TEST_INFERENCE_RETURNED',flush=True)\n return result\nmain.ocr.predict=predict\napp=main.app\n")
   image=Image.new('RGB',(1600,1100),'white');draw=ImageDraw.Draw(image)
   for i in range(35):draw.text((60,25+i*30),f'SYNTHETIC OCR TEST ROW {i:02d} BLUE SKY 123456789',fill='black')
   buf=io.BytesIO();image.save(buf,format='PNG');payload=buf.getvalue()
   for mode in ('idle','active','restart'):
    with self.subTest(mode=mode),socket.socket() as sock:
     sock.bind(('127.0.0.1',0));port=sock.getsockname()[1]
    logpath=d/(mode+'.log');env=dict(os.environ,PADDLE_PDX_DISABLE_MODEL_SOURCE_CHECK='True',ASSISTANT_CONTROLLED_ENABLED='false',PYTHONPATH=str(d)+os.pathsep+str(root))
    with logpath.open('w') as log:
     process=subprocess.Popen([sys.executable,'-m','uvicorn','ocr_instrumented:app','--host','127.0.0.1','--port',str(port),'--timeout-graceful-shutdown','30'],cwd=root,env=env,stdout=log,stderr=subprocess.STDOUT)
     try:
      deadline=time.monotonic()+60
      while time.monotonic()<deadline:
       if process.poll() is not None:self.fail('Service exited during startup')
       try:
        if requests.get(f'http://127.0.0.1:{port}/openapi.json',timeout=.5).ok:break
       except requests.RequestException:pass
       time.sleep(.1)
      else:self.fail('Service did not start')
      response=[];thread=None
      def request():
       try:response.append(requests.post(f'http://127.0.0.1:{port}/extract',files={'file':('synthetic.png',payload,'image/png')},timeout=60))
       except requests.RequestException as exc:response.append(exc)
      if mode!='idle':
       thread=threading.Thread(target=request);thread.start()
       if mode=='active':
        deadline=time.monotonic()+30
        while time.monotonic()<deadline:
         contents=logpath.read_text(errors='replace')
         if 'TEST_INFERENCE_STARTED' in contents:
          self.assertNotIn('TEST_INFERENCE_RETURNED',contents,'Inference completed before the shutdown signal')
          break
         if not thread.is_alive():self.fail('OCR finished before instrumentation observed it')
         time.sleep(.01)
        else:self.fail('OCR inference was not observed')
       else:thread.join(60);self.assertFalse(thread.is_alive())
      process.send_signal(signal.SIGTERM)
      try:code=process.wait(timeout=60)
      except subprocess.TimeoutExpired:process.kill();process.wait();self.fail('Service failed to shut down')
      if thread:thread.join(5);self.assertEqual(len(response),1);self.assertIsInstance(response[0],requests.Response);self.assertEqual(response[0].status_code,200);self.assertEqual(response[0].json()['status'],'review_required')
      self.assertIn(code,(0,-signal.SIGTERM),f'Unexpected exit {code}')
      self.assertIn('Application shutdown complete',logpath.read_text(errors='replace'))
     finally:
      if process.poll() is None:process.kill();process.wait()
