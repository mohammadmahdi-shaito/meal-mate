import httpx
from . import config as c
from .diagnostics import TurnFailure, log, request_id


def parse_completion(data, limit):
    choices = data.get("choices") if isinstance(data, dict) else None
    if not isinstance(choices, list) or not choices or not isinstance(choices[0], dict):
        raise TurnFailure("provider_invalid_choices")
    choice = choices[0]
    finish = choice.get("finish_reason")
    if finish == "length":
        raise TurnFailure("provider_truncated")
    if finish not in (None, "stop", "tool_calls"):
        raise TurnFailure("provider_stopped")
    message = choice.get("message")
    if not isinstance(message, dict):
        raise TurnFailure("provider_invalid_message")
    calls = message.get("tool_calls") or []
    if calls:
        # A tool response normally has null content. Validate the whole batch before dispatch.
        if not isinstance(calls, list) or any(
            not isinstance(call, dict) or call.get("type") != "function"
            or not isinstance(call.get("id"), str) or not call["id"]
            or not isinstance(call.get("function"), dict)
            or not isinstance(call["function"].get("name"), str)
            or not isinstance(call["function"].get("arguments"), str)
            for call in calls
        ):
            raise TurnFailure("provider_invalid_calls")
    elif finish == "tool_calls" or not isinstance(message.get("content"), str) or not message["content"].strip():
        raise TurnFailure("provider_empty_answer")
    usage = data.get("usage") or {}
    used = usage.get("completion_tokens", limit) if isinstance(usage, dict) else limit
    if type(used) is not int or not 0 <= used <= limit:
        raise TurnFailure("provider_invalid_usage")
    return message, used


async def complete(messages, tools, budget):
    if not (c.KEY and c.MODEL and c.PROVIDER == "openai-compatible"
            and c.URL.startswith("https://")):
        raise TurnFailure("provider_configuration")
    limit = min(800, budget)
    body = dict(model=c.MODEL, messages=messages, max_completion_tokens=limit)
    if tools:
        body["tools"] = tools
        # Luna supports Chat Completions functions only with reasoning disabled.
        if c.MODEL == "gpt-6-luna" or c.MODEL.startswith("gpt-6-luna-"):
            body["reasoning_effort"] = "none"
    try:
        async with httpx.AsyncClient(timeout=12, trust_env=False) as client:
            result = await client.post(c.URL + "/chat/completions", json=body,
                                       headers={"Authorization": "Bearer " + c.KEY})
    except httpx.TimeoutException:
        raise TurnFailure("provider_timeout") from None
    except httpx.RequestError:
        raise TurnFailure("provider_connection") from None
    if not result.is_success:
        # Error bodies can echo prompts, credentials or malformed tool arguments.
        log.warning("assistant request=%s stage=provider status=%d", request_id.get(), result.status_code)
        raise TurnFailure("provider_http")
    try:
        data = result.json()
    except ValueError:
        raise TurnFailure("provider_invalid_json") from None
    message, used = parse_completion(data, limit)
    log.info("assistant request=%s stage=provider status=%d completion_tokens=%d calls=%d",
             request_id.get(), result.status_code, used, len(message.get("tool_calls") or []))
    return message, used
