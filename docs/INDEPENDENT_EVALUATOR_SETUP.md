# Isolated evaluator setup

These commands are for a trusted local evaluator on a machine where the repository dependencies, Docker, the local `pgvector/pgvector:pg17` image and pinned MiniLM model cache already exist. They do not install or download any LLM. Use a new terminal at the repository root. Do not use a real financial database or private documents. Verify ports 55443, 8000, 8080 and 4200 are free before starting. If a name/port is in use, stop and choose a new isolated name/port rather than modifying another service. The commands use synthetic credentials; Docker administrators can inspect them.

```sh
export TAXMATE_EVAL_ROOT="$(pwd)"
export TAXMATE_EVAL_PYTHON='/absolute/path/to/python-in-existing-taxmate-venv'
export TAXMATE_EVAL_HF_HOME='/absolute/path/to/existing-minilm-cache'
export TAXMATE_EVAL_DB_PASSWORD="$(python3 -c 'import secrets; print(secrets.token_hex(18))')"
export TAXMATE_EVAL_READER_PASSWORD="$(python3 -c 'import secrets; print(secrets.token_hex(18))')"
export TAXMATE_EVAL_INTERNAL_SECRET="$(python3 -c 'import secrets; print(secrets.token_hex(32))')"
export TAXMATE_EVAL_JWT_SECRET="$(python3 -c 'import secrets; print(secrets.token_hex(32))')"
export ASSISTANT_EVIDENCE_LOCK='/tmp/taxmate-independent-eval-evidence.lock'
export HF_HOME="$TAXMATE_EVAL_HF_HOME" HF_HUB_OFFLINE=1 TRANSFORMERS_OFFLINE=1

docker run -d --name taxmate-independent-eval -e POSTGRES_USER=taxmate_eval_admin -e POSTGRES_PASSWORD="$TAXMATE_EVAL_DB_PASSWORD" -e POSTGRES_DB=taxmate_eval_app -p 127.0.0.1:55443:5432 -v taxmate-independent-eval-data:/var/lib/postgresql/data pgvector/pgvector:pg17
# Wait until this succeeds; do not proceed while PostgreSQL is starting.
docker exec taxmate-independent-eval pg_isready -U taxmate_eval_admin -d taxmate_eval_app
docker exec taxmate-independent-eval createdb -U taxmate_eval_admin taxmate_eval_evidence
```

Initialize and synchronize the **dedicated evidence database** using the reviewed worksheet and ledger. This writes only the newly created evaluation database.

```sh
cd "$TAXMATE_EVAL_ROOT/ai-service/taxmate-ai"
export TAXMATE_EVAL_ADMIN_DSN="postgresql://taxmate_eval_admin:${TAXMATE_EVAL_DB_PASSWORD}@127.0.0.1:55443/taxmate_eval_evidence"
PYTHONPATH=. "$TAXMATE_EVAL_PYTHON" - <<'PY'
import os, psycopg
from rag.knowledge import embedder
from rag.pgvector_store import initialize, synchronize
with psycopg.connect(os.environ['TAXMATE_EVAL_ADMIN_DSN'], autocommit=True) as c:
    initialize(c)
    print('approved indexed:', synchronize(c, 'rag/curated/review_candidates_statutory_final.json', 'rag/data/itr1-ay2026-27-validation.pdf', '../../docs/review/HUMAN_EVIDENCE_REVIEW_OWNER_CONFIRMED.csv', '../../docs/review/PROJECT_OWNER_REVIEW_LEDGER.json', embedder()))
PY
# Expect exactly six; stop if the reviewed inputs no longer validate.
```

Create a dedicated reader role in the isolated evidence database and grant only SELECT on its evidence schema. The password consists solely of generated hex characters in this example.

```sh
docker exec -i taxmate-independent-eval psql -U taxmate_eval_admin -d taxmate_eval_evidence -v ON_ERROR_STOP=1 -v reader_password="$TAXMATE_EVAL_READER_PASSWORD" <<'SQL'
CREATE ROLE taxmate_eval_reader LOGIN PASSWORD :'reader_password';
GRANT CONNECT ON DATABASE taxmate_eval_evidence TO taxmate_eval_reader;
GRANT USAGE ON SCHEMA taxmate_rag TO taxmate_eval_reader;
GRANT SELECT ON ALL TABLES IN SCHEMA taxmate_rag TO taxmate_eval_reader;
SQL
```

Launch the three services from the **same shell** so exported synthetic credentials are available. The application database is `taxmate_eval_app`, separate from the evidence database. Save the printed process IDs; do not record passwords in the evaluator worksheet.

```sh
export ASSISTANT_CONTROLLED_ENABLED=true
export ASSISTANT_INTERNAL_TOKEN="$TAXMATE_EVAL_INTERNAL_SECRET"
export ASSISTANT_PGVECTOR_DSN="postgresql://taxmate_eval_reader:${TAXMATE_EVAL_READER_PASSWORD}@127.0.0.1:55443/taxmate_eval_evidence"
export ASSISTANT_CANDIDATES="$TAXMATE_EVAL_ROOT/ai-service/taxmate-ai/rag/curated/review_candidates_statutory_final.json"
export ASSISTANT_SOURCE="$TAXMATE_EVAL_ROOT/ai-service/taxmate-ai/rag/data/itr1-ay2026-27-validation.pdf"
export ASSISTANT_REVIEW_WORKSHEET="$TAXMATE_EVAL_ROOT/docs/review/HUMAN_EVIDENCE_REVIEW_OWNER_CONFIRMED.csv"
export ASSISTANT_REVIEW_LEDGER="$TAXMATE_EVAL_ROOT/docs/review/PROJECT_OWNER_REVIEW_LEDGER.json"
export ASSISTANT_APPROVED_INDEX="$TAXMATE_EVAL_ROOT/docs/review/PROJECT_OWNER_APPROVED_EVIDENCE.sqlite"
export TAXMATE_LLM_PROVIDER=disabled PADDLE_PDX_DISABLE_MODEL_SOURCE_CHECK=True
(cd "$TAXMATE_EVAL_ROOT/ai-service/taxmate-ai" && "$TAXMATE_EVAL_PYTHON" -m uvicorn main:app --host 127.0.0.1 --port 8000) > /tmp/taxmate-eval-python.log 2>&1 & TAXMATE_EVAL_PY_PID=$!
(cd "$TAXMATE_EVAL_ROOT" && SPRING_PROFILES_ACTIVE=postgres DB_URL=jdbc:postgresql://127.0.0.1:55443/taxmate_eval_app DB_USERNAME=taxmate_eval_admin DB_PASSWORD="$TAXMATE_EVAL_DB_PASSWORD" JWT_SECRET="$TAXMATE_EVAL_JWT_SECRET" ASSISTANT_SERVICE_URL=http://127.0.0.1:8000 ASSISTANT_RESPONSE_TIMEOUT_MS=20000 DOCUMENT_STORAGE_PATH=/tmp/taxmate-independent-eval-uploads ./mvnw spring-boot:run) > /tmp/taxmate-eval-spring.log 2>&1 & TAXMATE_EVAL_SPRING_PID=$!
(cd "$TAXMATE_EVAL_ROOT/frontend" && NG_BUILD_MAX_WORKERS=1 npm start -- --host 127.0.0.1) > /tmp/taxmate-eval-angular.log 2>&1 & TAXMATE_EVAL_UI_PID=$!
printf 'Python shell PID %s; Spring shell PID %s; Angular shell PID %s\n' "$TAXMATE_EVAL_PY_PID" "$TAXMATE_EVAL_SPRING_PID" "$TAXMATE_EVAL_UI_PID"
```

Wait for each log to show a successful startup, then use `http://localhost:4200`. Keep `TAXMATE_LLM_PROVIDER=disabled`. Use only synthetic accounts/data. Review the narrow scope and source metadata before executing the frozen independent cases. Changes to review decisions or controlled evidence require the managed lock, a separate copied review state and a coordinated re-sync; do not edit the genuine ledger for tests.

When finished, terminate **only these named evaluation processes** and `docker stop taxmate-independent-eval`; confirm PIDs belong to the started processes before signaling. The shell PIDs may be wrappers for child Java/Node processes, so verify the process tree rather than using `pkill`. Preserve logs and the named evaluation volume until the project team decides their retention. If setup fails, report the exact error and leave unrelated resources alone.
