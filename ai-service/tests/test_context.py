from app.schemas import Turn
from app.conversation import messages


def test_context_is_not_shared():
    a = Turn(grant="x"*36, message="Replace Wednesday",
             history=[{"role":"user","content":"Use rice"}])
    b = Turn(grant="y"*36, message="Dinner")
    assert "Use rice" in str(messages(a, "rules"))
    assert "Use rice" not in str(messages(b, "rules"))
    assert a.grant not in str(messages(a, "rules"))
