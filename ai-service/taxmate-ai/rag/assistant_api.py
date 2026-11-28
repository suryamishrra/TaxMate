"""Internal, fail-closed assistant status API; no evidence or personal context accepted."""
import hmac
import os
import sqlite3
from pathlib import Path
from uuid import UUID
from fastapi import APIRouter, Header, HTTPException, Response
from pydantic import BaseModel, ConfigDict, Field

router=APIRouter(prefix='/internal/assistant',include_in_schema=False)

class ChatRequest(BaseModel):
    model_config=ConfigDict(extra='forbid',str_strip_whitespace=True)
    question: str=Field(min_length=1,max_length=2000)
    financialYear: str=Field(min_length=1,max_length=20)
    requestId: UUID
    assessmentYear: str|None = Field(default=None,max_length=20)
    topics: list[str] = Field(default_factory=list,max_length=6)
    resident: bool|None = None
    under60: bool|None = None
    ordinaryIncomeOnly: bool|None = None

def authorized(token):
    configured=os.getenv('ASSISTANT_INTERNAL_TOKEN','')
    if len(configured)<32 or token is None or not hmac.compare_digest(configured,token):
        raise HTTPException(status_code=503 if len(configured)<32 else 401,detail='Assistant service unavailable' if len(configured)<32 else 'Unauthorized')

def index_status():
    value=os.getenv('ASSISTANT_APPROVED_INDEX','').strip()
    if not value:return 'unconfigured',None
    p=Path(value).resolve()
    if not p.is_file():return 'unavailable',None
    try:
        from .verified_retrieval import current_approved, _check
        names=('ASSISTANT_CANDIDATES','ASSISTANT_SOURCE','ASSISTANT_REVIEW_WORKSHEET','ASSISTANT_REVIEW_LEDGER')
        configured=[os.getenv(n,'').strip() for n in names]
        if not all(configured):return 'invalid',None
        expected=current_approved(*configured)
        with sqlite3.connect(p.as_uri()+'?mode=ro',uri=True,timeout=2) as db:
            rows=db.execute('SELECT id,year,review_status,record FROM evidence').fetchall()
            _check(rows,expected)
            return 'available',len(rows)
    except (sqlite3.Error,OSError,ValueError,KeyError,TypeError):return 'invalid',None

def capabilities():
    from .generation import provider_from_env
    state,count=index_status()
    try:
        provider_from_env()
        provider='disabled' if os.getenv('TAXMATE_LLM_PROVIDER','disabled')=='disabled' else 'configured'
    except ValueError:
        provider='invalid'
    return {'retrievalAvailability':state,'approvedEvidenceAvailable':count>0 if count is not None else None,
            'providerConfiguration':provider,
            'generationAvailable':False,'personalizedExplanationAvailable':False,'supportedFinancialYears':['FY_2025_26']}

@router.get('/capabilities')
def get_capabilities(x_assistant_token: str|None=Header(default=None)):
    authorized(x_assistant_token)
    return capabilities()

@router.get('/evidence-version')
def evidence_version(response:Response,x_assistant_token: str|None=Header(default=None)):
    authorized(x_assistant_token)
    from .controlled_assistant import authorization_version
    version=authorization_version()
    if not version:raise HTTPException(status_code=503,detail='Evidence unavailable')
    response.headers['Cache-Control']='no-store'
    return {'version':version}

@router.post('/chat')
def chat(body:ChatRequest,x_assistant_token: str|None=Header(default=None)):
    authorized(x_assistant_token)
    if os.getenv('ASSISTANT_CONTROLLED_ENABLED','false').lower()=='true':
        from .controlled_assistant import answer
        return {'requestId':str(body.requestId),**answer(body)}
    if body.financialYear!='FY_2025_26':status='UNSUPPORTED_YEAR'
    else:
        state,count=index_status()
        if state=='available' and count==0:status='INSUFFICIENT_APPROVED_EVIDENCE'
        elif state=='available':status='GENERATION_DISABLED'
        else:status='INSUFFICIENT_APPROVED_EVIDENCE'
    # No invocation of retrieval, LLM or test-only composition; configured index is only counted.
    return {'requestId':str(body.requestId),'status':status,'citations':[]}
