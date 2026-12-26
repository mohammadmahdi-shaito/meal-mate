import httpx
from . import config as c


async def complete(messages, tools, budget):
    if not (c.KEY and c.MODEL and c.PROVIDER == "openai-compatible"
            and c.URL.startswith("https://")):
        raise ValueError("Provider unavailable")
    body = dict(model=c.MODEL, messages=messages, max_completion_tokens=min(800, budget))
    if tools:
        body["tools"] = tools
    async with httpx.AsyncClient(timeout=12, trust_env=False) as client:
        result = await client.post(c.URL + "/chat/completions", json=body,
                                   headers={"Authorization": "Bearer " + c.KEY})
        result.raise_for_status()
        data = result.json()
        return data["choices"][0]["message"], data.get("usage", {}).get("completion_tokens", min(800, budget))
