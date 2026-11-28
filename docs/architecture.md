# Architecture and presentation flow

`Angular → Spring REST controllers → services → JPA repositories → PostgreSQL`

Documents are stored on the local filesystem; only metadata is retained in the database. The authenticated principal is resolved for every profile/document call, preventing cross-user reads. The intended OCR flow is `Spring document upload → FastAPI /extract → editable fields → persisted extraction`, though the supplied FastAPI service is intentionally a review-required stub until PaddleOCR sample processing is configured.

Demo: register, create profile, upload a PDF/JPEG/PNG, invoke extraction and review the returned fields, submit income/deductions to calculate an estimate, then call recommendations and dashboard. Show Swagger for API-level verification.
