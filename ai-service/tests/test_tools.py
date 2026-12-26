import asyncio
import pytest
from app import agent, tools, provider
from app.schemas import Turn


def test_rejects_injected_tool_and_user():
    for name in ["get_pantry", "admin"]:
        with pytest.raises(ValueError):
            asyncio.run(tools.execute({"name": name, "arguments": '{"userId":2}'}, "grant"))


def test_tool_loop(monkeypatch):
    grant = "b" * 36

    async def complete(messages, definitions, budget):
        assert grant not in str(messages)
        if len(messages) == 2:
            return {"tool_calls": [{"id": "a", "type": "function", "function":
                    {"name": "get_pantry", "arguments": "{}"}}]}, 20
        assert messages[-1]["role"] == "tool"
        return {"content": "Rice."}, 3

    async def execute(fn, key):
        assert key == grant
        return '[{"ingredient":"Rice"}]'

    monkeypatch.setattr(provider, "complete", complete)
    monkeypatch.setattr(tools, "execute", execute)
    assert asyncio.run(agent.respond(Turn(message="What do I have?", grant=grant))) == "Rice."


def test_tool_and_token_exhaustion(monkeypatch):
    async def flood(*args):
        return {"tool_calls":[{"id":"x","function":{"name":"get_pantry"}}]*9}, 100

    async def oversized(*args):
        return {"content":"over budget"}, 5000

    async def execute(*args):
        return "[]"

    monkeypatch.setattr(tools, "execute", execute)
    for fake in [flood, oversized]:
        monkeypatch.setattr(provider, "complete", fake)
        with pytest.raises(ValueError):
            asyncio.run(agent.respond(Turn(message="Get pantry", grant="x"*36)))
