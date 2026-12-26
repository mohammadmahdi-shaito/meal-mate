"""Only log fixed event labels, bounded counters, status codes and random request IDs."""
import logging
from contextvars import ContextVar

log = logging.getLogger("uvicorn.error.mealmate")
request_id = ContextVar("request_id", default="-")


class TurnFailure(ValueError):
    """Internal reason codes, never constructed from provider or user content."""
