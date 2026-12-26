import asyncio
import httpx
import pytest
from app import config, provider, tools


@pytest.mark.parametrize("model", ["mock", "gpt-6-luna", "gpt-6-luna-2026-01-01"])
def test_function_call_contract(monkeypatch, model):
    monkeypatch.setattr(config, "KEY", "test-only")
    monkeypatch.setattr(config, "MODEL", model)
    monkeypatch.setattr(config, "URL", "https://example.invalid/v1")
    original = httpx.AsyncClient

    def handler(request):
        import json
        body = json.loads(request.content)
        if model == "mock":
            assert "reasoning_effort" not in body
        else:
            assert body["reasoning_effort"] == "none"
        assert "temperature" not in body
        assert body["max_completion_tokens"] == 500
        assert "plan" in {t["function"]["name"] for t in body["tools"]}
        assert "test-only" not in str(body)
        assert request.headers["Authorization"] == "Bearer test-only"
        return httpx.Response(200, json={"choices":[{"message":{"content":"ok"}}],
                                         "usage":{"completion_tokens":3}})

    def client(**kwargs):
        return original(transport=httpx.MockTransport(handler), **kwargs)

    monkeypatch.setattr(provider.httpx, "AsyncClient", client)
    assert asyncio.run(provider.complete([],tools.definitions(),500)) == ({"content":"ok"},3)


def test_tool_call_allows_null_content():
    function = {"name": "get_pantry", "arguments": "{}"}
    message = {"content": None, "tool_calls": [{"id": "call1", "type": "function", "function": function}]}
    data = {"choices": [{"finish_reason": "tool_calls", "message": message}]}
    assert provider.parse_completion(data, 800) == (message, 800)


@pytest.mark.parametrize("choice", [
    {"finish_reason": "length", "message": {"content": "partial"}},
    {"finish_reason": "tool_calls", "message": {"tool_calls": [{"id": "call1"}]}},
    {"finish_reason": "stop", "message": {"content": "  "}},
    {"finish_reason": "content_filter", "message": {}},
])
def test_rejects_incomplete_completions(choice):
    with pytest.raises(ValueError):
        provider.parse_completion({"choices": [choice]}, 800)
