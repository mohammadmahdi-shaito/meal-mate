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
