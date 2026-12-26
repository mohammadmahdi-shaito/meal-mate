import asyncio
import secrets
from fastapi import FastAPI, Header, HTTPException
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from . import agent, config
from .schemas import Turn

app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)


@app.exception_handler(RequestValidationError)
async def invalid(request, error):
    return JSONResponse(status_code=422, content={"detail": "Invalid request"})


@app.get("/health")
def health():
    return {"status": "up"}


@app.post("/turn")
async def turn(request: Turn, authorization: str = Header("")):
    if len(config.SECRET) < 32 or not secrets.compare_digest(
            authorization.encode(), ("Bearer " + config.SECRET).encode()):
        raise HTTPException(401)
    try:
        async with asyncio.timeout(35):
            text = await agent.respond(request)
            if not isinstance(text, str) or not text.strip() or len(text) > 6000:
                raise ValueError()
            return {"answer": text}
    except Exception:
        raise HTTPException(503, "Assistant unavailable") from None
