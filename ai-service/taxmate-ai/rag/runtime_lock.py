"""Cooperative evidence publication lock for local POSIX deployments."""
import fcntl,os
from contextlib import contextmanager
@contextmanager
def evidence_lock(exclusive=False):
 path=os.getenv('ASSISTANT_EVIDENCE_LOCK','').strip()
 if not path:raise ValueError('Evidence lock is not configured')
 fd=os.open(path,os.O_CREAT|os.O_RDWR,0o600)
 try:
  fcntl.flock(fd,fcntl.LOCK_EX if exclusive else fcntl.LOCK_SH)
  yield
 finally:
  fcntl.flock(fd,fcntl.LOCK_UN);os.close(fd)
