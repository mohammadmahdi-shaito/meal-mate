import asyncio
import secrets
from uuid import UUID, uuid4
from fastapi import FastAPI, Header, HTTPException
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from . import agent, config
from .diagnostics import TurnFailure, log, request_id
from .schemas import Turn

app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)


@app.exception_handler(RequestValidationError)
async def invalid(request, error):
    log.warning("assistant stage=request reason=invalid_schema")
    return JSONResponse(status_code=422, content={"detail": "Invalid request"})


@app.get("/health")
def health():
    return {"status": "up"}


@app.post("/turn")
async def turn(request: Turn, authorization: str = Header(""), x_request_id: UUID | None = Header(None)):
    token = request_id.set(str(x_request_id or uuid4()))
    try:
        if len(config.SECRET) < 32:
            log.warning("assistant request=%s stage=auth reason=service_secret_unconfigured_or_short",
                        request_id.get())
            raise HTTPException(401)
        if not secrets.compare_digest(authorization.encode(), ("Bearer " + config.SECRET).encode()):
            log.warning("assistant request=%s stage=auth reason=invalid_bearer", request_id.get())
            raise HTTPException(401)
        async with asyncio.timeout(35):
            text = await agent.respond(request)
            if not isinstance(text, str) or not text.strip() or len(text) > 6000:
                raise TurnFailure("invalid_answer")
            return {"answer": text}
    except HTTPException:
        raise
    except Exception as error:
        reason = str(error) if isinstance(error, TurnFailure) else type(error).__name__
        log.warning("assistant request=%s stage=turn reason=%s", request_id.get(), reason)
        raise HTTPException(503, "Assistant unavailable") from None
    finally:
        request_id.reset(token)
