import asyncio
import httpx
from app import config, provider, tools


def test_function_call_contract(monkeypatch):
    monkeypatch.setattr(config, "KEY", "test-only")
    monkeypatch.setattr(config, "MODEL", "mock")
    monkeypatch.setattr(config, "URL", "https://example.invalid/v1")
    original = httpx.AsyncClient

    def handler(request):
        import json
        body = json.loads(request.content)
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
