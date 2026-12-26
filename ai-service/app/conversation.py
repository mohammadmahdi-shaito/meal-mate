"""Only recent owner-scoped context from Spring is used. No process-level chat cache."""
def messages(turn, system):
    history = []
    remaining = 20000
    for message in reversed(turn.history):
        remaining -= len(message.content)
        if remaining < 0:
            break
        history.append(message.model_dump())
    return [{"role": "system", "content": system}, *reversed(history),
            {"role": "user", "content": turn.message}]
