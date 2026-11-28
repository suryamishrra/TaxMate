import json
import logging
import os
import re
import signal
import tempfile
import threading
from pathlib import Path
from io import BytesIO

import pypdfium2
from PIL import Image, UnidentifiedImageError

from fastapi import FastAPI, UploadFile, File, HTTPException


app = FastAPI(
    title="TaxMate OCR Service",
    version="1.0.0"
)

from rag.assistant_api import router as assistant_router

app.include_router(assistant_router)

logger = logging.getLogger(__name__)
MAX_UPLOAD_BYTES = int(os.getenv("OCR_MAX_UPLOAD_BYTES", str(10 * 1024 * 1024)))
READ_CHUNK_BYTES = 1024 * 1024
ALLOWED_TYPES = {
    ".pdf": "application/pdf",
    ".png": "image/png",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
}


def detect_content_type(content):
    if content.startswith(b"%PDF-"):
        return "application/pdf"
    if content.startswith(b"\x89PNG\r\n\x1a\n"):
        return "image/png"
    if content.startswith(b"\xff\xd8\xff"):
        return "image/jpeg"
    return None


# ---------------------------------------------------------
# PaddleOCR
# ---------------------------------------------------------

def initialize_ocr():
    """Keep the hosting server's termination handlers across Paddle initialization.

    Paddle's native import can replace SIGTERM after Uvicorn installs its own
    handler. Restore only the Python-registered termination handlers; leave
    fatal-signal handling and non-main-thread imports alone.
    """
    handlers = ({sig: signal.getsignal(sig) for sig in (signal.SIGTERM, signal.SIGINT)}
                if threading.current_thread() is threading.main_thread() else {})
    try:
        from paddleocr import PaddleOCR
        return PaddleOCR(
            lang="en",
            use_doc_orientation_classify=False,
            use_doc_unwarping=False,
            use_textline_orientation=False
        )
    finally:
        for sig, handler in handlers.items():
            signal.signal(sig, handler)


ocr = initialize_ocr()


# ---------------------------------------------------------
# OCR RESULT EXTRACTION
# ---------------------------------------------------------

def extract_result_data(results):

    all_text = []
    all_scores = []

    for index, result in enumerate(results):

        data = None

        # -------------------------------------------------
        # Try result.json
        # -------------------------------------------------

        try:

            data = result.json

            if callable(data):
                data = data()

            if isinstance(data, str):
                data = json.loads(data)

        except Exception:
            data = None

        # -------------------------------------------------
        # PaddleOCR 3.x usually stores OCR data in "res"
        # -------------------------------------------------

        if isinstance(data, dict):

            if "res" in data and isinstance(data["res"], dict):

                data = data["res"]

            texts = data.get("rec_texts", [])
            scores = data.get("rec_scores", [])

            if isinstance(texts, list):

                for text in texts:

                    if text is None:
                        continue

                    text = str(text).strip()

                    if text:
                        all_text.append(text)

            if isinstance(scores, list):

                for score in scores:

                    try:

                        all_scores.append(
                            float(score)
                        )

                    except (
                        TypeError,
                        ValueError
                    ):

                        pass

        # -------------------------------------------------
        # Fallback: direct object attributes
        # -------------------------------------------------

        if not data:

            try:

                texts = getattr(
                    result,
                    "rec_texts",
                    []
                )

                scores = getattr(
                    result,
                    "rec_scores",
                    []
                )

                if isinstance(texts, list):

                    for text in texts:

                        if text:

                            text = str(text).strip()

                            if text:
                                all_text.append(text)

                if isinstance(scores, list):

                    for score in scores:

                        try:

                            all_scores.append(
                                float(score)
                            )

                        except (
                            TypeError,
                            ValueError
                        ):

                            pass

            except Exception:
                logger.warning("Could not read OCR result attributes")

    return all_text, all_scores


# ---------------------------------------------------------
# AMOUNT EXTRACTION
# ---------------------------------------------------------

def find_amount(text, label_pattern):
    # Only use the requested label on the same line; conflicting matches need review.
    pattern = rf"(?:{label_pattern})[ \t]*[:\-]?[ \t]*(?:₹|Rs\.?)?[ \t]*([\d,]+(?:\.\d+)?)"
    values = set()
    for match in re.finditer(pattern, text, re.IGNORECASE):
        try:
            values.add(float(match.group(1).replace(",", "")))
        except ValueError:
            pass
    return next(iter(values)) if len(values) == 1 else None


# ---------------------------------------------------------
# SALARY FIELD EXTRACTION
# ---------------------------------------------------------

def extract_salary_fields(text):

    fields = {

        "documentType": "Salary Slip",

        "employeeName": None,

        "employeeId": None,

        "grossSalary": find_amount(text, r"gross\s*(?:salary|earnings|pay)"),

        "basicSalary": find_amount(text, r"basic\s*(?:salary|pay)"),

        "netSalary": find_amount(text, r"(?:net\s*(?:salary|pay)|take\s*home)"),

        "pan": None,

        "financialYear": None,

    }

    # -----------------------------------------------------
    # PAN
    # -----------------------------------------------------

    pan_match = re.search(
        r"\b[A-Z]{5}[0-9]{4}[A-Z]\b",
        text.upper()
    )

    if pan_match:

        fields["pan"] = pan_match.group(0)

    # -----------------------------------------------------
    # Financial Year
    # -----------------------------------------------------

    fy_match = re.search(
        r"\b(20\d{2}\s*[-/]\s*20\d{2})\b",
        text
    )

    if fy_match:

        fields["financialYear"] = (
            fy_match.group(1)
        )

    return fields


# ---------------------------------------------------------
# HEALTH CHECK
# ---------------------------------------------------------

@app.get("/health")
def health():

    return {

        "status": "ok",

        "ocr": "PaddleOCR",

        "version": "3.x"

    }


# ---------------------------------------------------------
# OCR EXTRACTION
# ---------------------------------------------------------

@app.post("/extract")
async def extract(
    file: UploadFile = File(...)
):

    filename = (
        file.filename
        or "document"
    )

    # -----------------------------------------------------
    # Allowed file types
    # -----------------------------------------------------

    extension = (
        Path(filename)
        .suffix
        .lower()
    )

    if extension not in ALLOWED_TYPES:

        raise HTTPException(
            status_code=400,
            detail=(
                "Unsupported file type. "
                "Use PDF, PNG, JPG, or JPEG."
            )
        )

    content_length = file.headers.get("content-length")
    if content_length:
        try:
            if int(content_length) > MAX_UPLOAD_BYTES:
                raise HTTPException(status_code=413, detail="Uploaded file exceeds the maximum size.")
        except ValueError:
            raise HTTPException(status_code=400, detail="Invalid upload size.")

    content = bytearray()
    while chunk := await file.read(READ_CHUNK_BYTES):
        content.extend(chunk)
        if len(content) > MAX_UPLOAD_BYTES:
            raise HTTPException(status_code=413, detail="Uploaded file exceeds the maximum size.")

    if not content:

        raise HTTPException(
            status_code=400,
            detail="Uploaded file is empty."
        )

    detected_content_type = detect_content_type(content)
    if detected_content_type is None:
        raise HTTPException(status_code=400, detail="Unsupported document content.")
    if detected_content_type != ALLOWED_TYPES[extension]:
        raise HTTPException(status_code=400, detail="Document type does not match its content.")
    if file.content_type and file.content_type != detected_content_type:
        raise HTTPException(status_code=400, detail="Declared document type does not match its content.")

    # Signature checks alone do not detect truncated or malformed files.
    # Validate using the same PDF library used by the OCR stack before inference.
    if detected_content_type == "application/pdf":
        try:
            with pypdfium2.PdfDocument(bytes(content)) as document:
                if len(document) == 0:
                    raise HTTPException(status_code=400, detail="PDF contains no pages.")
        except pypdfium2.PdfiumError:
            raise HTTPException(status_code=400, detail="PDF is invalid, corrupted, or password protected.")
    else:
        try:
            with Image.open(BytesIO(content)) as image:
                image.verify()
        except (UnidentifiedImageError, OSError, SyntaxError, ValueError):
            raise HTTPException(status_code=400, detail="Image is invalid or corrupted.")

    temp_path = None

    try:

        # -------------------------------------------------
        # Save temporary file
        # -------------------------------------------------

        with tempfile.NamedTemporaryFile(
            delete=False,
            suffix=extension
        ) as temp:

            temp.write(content)

            temp_path = temp.name

        # -------------------------------------------------
        # Run PaddleOCR
        # -------------------------------------------------

        results = ocr.predict(
            temp_path
        )


        # -------------------------------------------------
        # Extract OCR result
        # -------------------------------------------------

        texts, scores = extract_result_data(
            results
        )

        # -------------------------------------------------
        # Combine OCR text
        # -------------------------------------------------

        raw_text = "\n".join(
            text
            for text in texts
            if text
        )

        # -------------------------------------------------
        # Confidence
        # -------------------------------------------------

        if scores:

            confidence = (
                sum(scores)
                / len(scores)
            )

        else:

            confidence = 0.0

        # -------------------------------------------------
        # Extract structured fields
        # -------------------------------------------------

        fields = extract_salary_fields(
            raw_text
        )

        fields["documentName"] = filename

        # -------------------------------------------------
        # API response
        # -------------------------------------------------

        return {

            "status": "review_required",

            "confidence": round(
                confidence,
                4
            ),

            "fields": fields,

            "text": raw_text,

            "message": (
                "OCR extraction completed. "
                "Verify and edit extracted values "
                "before using them for tax calculation."
            )

        }

    except HTTPException:

        raise

    except Exception as exc:

        logger.error("OCR processing failed (%s)", type(exc).__name__)

        raise HTTPException(
            status_code=500,
            detail="OCR processing failed. Please retry later."
        )

    finally:

        # -------------------------------------------------
        # Remove temporary file
        # -------------------------------------------------

        if (
            temp_path
            and os.path.exists(temp_path)
        ):

            try:

                os.remove(
                    temp_path
                )

            except Exception:

                pass
