"""Local integration harness. Replace only provider.complete, never authentication or tool HTTP."""
import json
import os
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "ai-service"))
from app import provider, main
import uvicorn


async def scripted(messages, tools, budget):
    if messages[-1]["role"] == "tool":
        return {"content": "Review your kitchen details."}, 8
    prompt = messages[-1]["content"]
    if prompt == "offline":
        raise TimeoutError()
    if prompt == "context":
        return {"content": "Context retained" if len(messages) > 2 else "No context"}, 3
    if prompt == "Keep the first three meals and change the rest":
        previous = next(m["content"] for m in reversed(messages) if "Previous plan data: " in m["content"])
        old = json.loads(previous.split("Previous plan data: ")[-1])
        args = old["filtersAndInputs"]
        slots = old["dateTypeRecipeTitlePlanId"]
        args["fixed"] = [dict(date=d, type=t, recipeId=r) for d,t,r,_,_ in slots[:3]]
        args["avoidRecipes"] = list({r for _,_,r,_,_ in slots[3:] if r not in args["requested"]})
        args["preferCheap"] = True
        command = {"name":"plan", "args":args}
    else:
        command = json.loads(prompt)
    return {"tool_calls": [{"type": "function", "id": "test-one", "function": {
        "name": command["name"], "arguments": json.dumps(command["args"])}}]}, 20


if __name__ == "__main__":
    if os.getenv("SPRING_TOOL_URL") != "http://127.0.0.1:18080/internal/ai/tools":
        raise SystemExit("Local disposable fixture required")
    provider.complete = scripted
    uvicorn.run(main.app, host="127.0.0.1", port=18081, access_log=False)
