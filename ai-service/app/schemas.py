from pydantic import BaseModel, ConfigDict, Field


from typing import Literal


class History(BaseModel):
    model_config = ConfigDict(extra="forbid")
    role: Literal["user", "assistant"]
    content: str = Field(max_length=9000)


class Turn(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)
    message: str = Field(min_length=1, max_length=2000)
    history: list[History] = Field(default_factory=list, max_length=8)
    grant: str = Field(min_length=32, max_length=64)
