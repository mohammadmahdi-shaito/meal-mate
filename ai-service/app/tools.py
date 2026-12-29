import json
from typing import Literal
from datetime import date
import httpx
from pydantic import BaseModel, ConfigDict, Field, PositiveInt
from . import config
from .diagnostics import TurnFailure, log, request_id


class Empty(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)


class Window(Empty):
    days: int = Field(default=5, ge=1, le=30)


class Search(Empty):
    query: str = Field(default="", max_length=100)


class Recipe(Empty):
    recipeId: PositiveInt
    servings: int | None = Field(default=None, ge=1, le=100)


class Dates(Empty):
    start: date
    end: date


class Filters(Empty):
    required: list[str] = []
    exclude: list[str] = []
    allergies: list[str] = []
    diets: list[str] = []
    taste: list[str] = []
    cuisine: list[str] = []
    difficulty: list[str] = []
    minKcal: PositiveInt | None = None
    maxKcal: PositiveInt | None = None
    maxMinutes: PositiveInt | None = None
    pantryOnly: bool = False


class Recommend(Empty):
    filters: Filters
    servings: int | None = Field(default=None, ge=1, le=100)


Slot = Literal["breakfast", "lunch", "dinner", "snack"]


class Fixed(Empty):
    date: date
    type: Slot
    recipeId: PositiveInt


class Plan(Dates):
    slots: list[Slot] = Field(max_length=4)
    servings: int = Field(ge=1, le=100)
    filters: Filters
    requested: list[PositiveInt] = []
    fixed: list[Fixed] = []
    avoidRecipes: list[PositiveInt] = []
    remove: list[PositiveInt] = []
    allowSwaps: bool = False
    budget: float | None = Field(default=None, ge=0)
    preferVegetarian: bool = Field(default=False, description='Soft preference only. Dietary restrictions must use filters.diets.')
    preferCheap: bool = False
    reduceWaste: bool = True
    createList: bool = False


class Action(Empty):
    kind: Literal["add", "use", "expiry", "cook", "list_add"]
    id: PositiveInt
    ingredientId: PositiveInt | None = None
    quantity: float | None = Field(default=None, gt=0)
    expiry: date | None = None
    allowSwaps: bool | None = None


class ListId(Empty):
    listId: PositiveInt
    filters: Filters = Field(default_factory=Filters)


REGISTRY = {
    "grocery_lists": (Empty, "User grocery list IDs and counts."),
    "compare_list": (ListId, "Compare one owned grocery list using whole packs and delivery fees. Prices are sample or manual."),
    "ingredients": (Empty, "Catalogue IDs and base units for pantry additions."),
    "propose_action": (Action, "One preview per turn. For add use ingredient ID and base quantity. For list_add use list ID, ingredientId and quantity. For use or expiry use batch ID. For cook use existing plan ID. Omit unused fields. No writes."),
    "plan": (Plan, "Generate or revise meal and shopping preview. Resolve recipe IDs first. slots fills every day. Use fixed for pinned meals or individual additions with slots empty. remove only explicit existing plan IDs."),
    "recommend": (Recommend, "Use for recipe requests. Lowercase ingredient names, inclusive limits. Explain gaps. Never relax allergies, exclusions or diets."),
    "get_pantry": (Empty, "Current batches, units and expiry."),
    "get_expiring_ingredients": (Window, "Expiring batches within days."),
    "get_use_first_recipes": (Window, "Recipes using expiring ingredients."),
    "search_recipes": (Search, "Title prefix. Empty query lists catalogue."),
    "get_recipe_details": (Recipe, "Instructions, requirements, missing stock and substitutions."),
    "get_recipe_feasibility": (Recipe, "Feasibility and tentative swaps."),
    "get_substitutions": (Empty, "Catalogue substitutions and ratios."),
    "get_meal_plan": (Dates, "Read existing meals, max 32 days."),
}


def definitions():
    return [{"type": "function", "function": {"name": name, "description": desc,
            "parameters": schema.model_json_schema()}} for name, (schema, desc) in REGISTRY.items()]


async def execute(call, grant):
    name = call["name"]
    if name not in REGISTRY:
        raise TurnFailure("unknown_tool")
    try:
        args = REGISTRY[name][0].model_validate_json(call["arguments"])
    except ValueError:
        log.warning("assistant request=%s stage=tool reason=invalid_arguments", request_id.get())
        raise TurnFailure("invalid_tool_arguments") from None
    async with httpx.AsyncClient(timeout=5, trust_env=False) as client:
        response = await client.post(config.SPRING, headers={
            "Authorization": "Bearer " + config.SECRET, "X-Turn": grant
        }, json={"name": name, "args": args.model_dump(mode="json", exclude_none=True)})
        log.info("assistant request=%s stage=tool status=%d", request_id.get(), response.status_code)
        if response.status_code in (400, 404, 409):
            return '{"error":"Invalid or unavailable. Ask for clarification."}'
        if not response.is_success:
            raise TurnFailure("tool_http")
        data = json.dumps(response.json(), ensure_ascii=False)
        return data if len(data) <= 18000 else '{"error":"Narrow your query."}'
