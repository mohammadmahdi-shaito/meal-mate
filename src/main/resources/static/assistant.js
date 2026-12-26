(() => {
  function el(tag, text, cls) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (cls) node.className = cls;
    return node;
  }
  document.addEventListener('click', e => {
    if (!e.target.matches('[data-prompt]')) return;
    const input = document.querySelector('#question');
    input.value = e.target.textContent;
    input.focus();
  });
  document.addEventListener('submit', async e => {
    const form = e.target;
    if (form.id !== 'ask') return;
    e.preventDefault();
    const thread = document.querySelector('#thread'), input = form.querySelector('#question');
    const message = input.value.trim(), status = form.querySelector('#thinking');
    if (!message || input.disabled) return;
    thread.append(el('p', message, 'bubble mine'));
    input.disabled = form.querySelector('button').disabled = true;
    status.textContent = 'Thinking…';
    try {
      const response = await fetch('/api/assistant', {
        method:'POST', headers:{'Content-Type':'application/json','X-CSRF-TOKEN':form.elements._csrf.value},
        body:JSON.stringify({message})
      });
      if (!response.ok) throw new Error(response.status);
      const result = await response.json();
      thread.append(el('p',result.answer,'bubble'));
      input.value = '';
    } catch (error) {
      const errors = {429:'Please wait a minute before trying again.',401:'Please sign in again.',403:'Refresh the page and try again.'};
      thread.append(el('p', errors[error.message] || 'The assistant is unavailable. Please try again later.', 'alert alert-err'));
    } finally {
      input.disabled = form.querySelector('button').disabled = false;
      status.textContent = '';
      if (form.isConnected) input.focus();
    }
  });
})();
