from os import getenv

SECRET = getenv("AI_SERVICE_SECRET", "")
MODEL = getenv("LLM_MODEL", "")
KEY = getenv("LLM_API_KEY", "")
URL = getenv("LLM_BASE_URL", "https://api.openai.com/v1").rstrip("/")
PROVIDER = getenv("LLM_PROVIDER", "openai-compatible")
SPRING = getenv("SPRING_TOOL_URL", "http://web:8080/internal/ai/tools")
MAX_CALLS = 8
MAX_TOKENS = 2400
