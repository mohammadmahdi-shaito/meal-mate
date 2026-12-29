from fastapi.testclient import TestClient
from app.main import app
from app import config, provider

client = TestClient(app)
payload = {"message": "How do I plan dinner?", "grant": "a" * 36}
headers = {"Authorization": "Bearer " + "t" * 40}


def test_auth_and_validation(monkeypatch):
    monkeypatch.setattr(config, "SECRET", "t" * 40)
    assert client.get("/health").status_code == 200
    assert client.post("/turn", json=payload).status_code == 401
    assert client.post("/turn", json={**payload, "userId": 2}, headers=headers).status_code == 422


def test_provider_and_failure(monkeypatch):
    monkeypatch.setattr(config, "SECRET", "t" * 40)

    async def reply(*args):
        return {"content": "Check your pantry."}, 5

    async def fail(*args):
        raise TimeoutError("private")

    monkeypatch.setattr(provider, "complete", reply)
    assert client.post("/turn", json=payload, headers=headers).json()["answer"] == "Check your pantry."
    monkeypatch.setattr(provider, "complete", fail)
    result = client.post("/turn", json=payload, headers=headers)
    assert result.status_code == 503 and "private" not in result.text


def test_short_shared_secret_fails_before_provider(monkeypatch, caplog):
    monkeypatch.setattr(config, "SECRET", "x"*31)
    result = client.post("/turn", json=payload, headers={"Authorization": "Bearer "+"x"*31})
    assert result.status_code == 401
    assert "service_secret_unconfigured_or_short" in caplog.text
    assert "x"*31 not in caplog.text


def test_provider_error_diagnostics_are_redacted(monkeypatch, caplog):
    import httpx
    monkeypatch.setattr(config, "SECRET", "t"*40)
    monkeypatch.setattr(config, "KEY", "private-key")
    monkeypatch.setattr(config, "URL", "https://example.invalid/v1")
    monkeypatch.setattr(config, "MODEL", "gpt-6-luna")

    async def post(self, *args, **kwargs):
        return httpx.Response(400, json={"error":{"message":"sensitive provider message"}})

    monkeypatch.setattr(httpx.AsyncClient, "post", post)
    trace = "ccee4402-23f2-4288-9ef7-37d2fd083cb4"
    result = client.post("/turn", json=payload, headers={**headers,"X-Request-ID": trace})
    assert result.status_code == 503
    assert trace in caplog.text and "stage=provider status=400" in caplog.text
    for value in ("private-key","sensitive provider message",payload["message"],payload["grant"],"t"*40):
        assert value not in result.text + caplog.text
