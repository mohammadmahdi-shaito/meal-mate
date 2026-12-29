(() => {
  function el(tag, text, cls) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (cls) node.className = cls;
    return node;
  }
  function preview(thread,plan) {
    const box = el('section',null,'card');
    box.append(el('h2',plan.comparison?'Store comparison':'Meal plan preview'));
    for (const old of plan.remove) box.append(el('p','Remove '+old.date+' '+old.type+' · '+old.title,'alert alert-warn'));
    if (plan.budget!=null) box.append(el('p','Budget · USD '+plan.budget.toFixed(2)));
    const days = el('div',null,'week-grid');
    const groups = new Map();
    for (const m of plan.meals) {
      if (!groups.has(m.date)) {
        const day = el('section',null,'day');
        day.append(el('h3', new Date(m.date+'T12:00:00').toLocaleDateString(undefined,{weekday:'short',month:'short',day:'numeric'})));
        groups.set(m.date,day);
        days.append(day);
      }
      const meal = el('details');
      meal.append(el('summary',m.type+' · '+m.title+' × '+m.servings+(m.cooked?' · cooked':m.planId?' · existing':'')));
      for (const item of m.needs) {
        meal.append(el('p',item.name+' · '+item.required+' '+item.unit+' · pantry '+item.fromPantry+' · missing '+item.missing));
        for (const swap of item.swaps) meal.append(el('p','Uses '+swap.quantity+' '+swap.unit+' '+swap.name));
      }
      groups.get(m.date).append(meal);
    }
    box.append(days,el('h3','Shopping list'+(plan.createList?' · save with plan':' · preview only')));
    const list = el('ul',null,'plain-list');
    for (const i of plan.shopping) list.append(el('li',i.name+' · '+i.quantity+' '+i.unit));
    if (!plan.shopping.length) list.append(el('li','Nothing missing'));
    box.append(list);
    const q = plan.estimate;
    if (q.lines.length) {
      const prices = el('details');
      prices.append(el('summary',(q.complete?'Estimated total':'Partial estimate')+' $'+q.total.toFixed(2)+' including $'+q.delivery.toFixed(2)+' delivery'));
      for (const l of q.lines) prices.append(el('p',l.ingredient+' · '+l.packs+' packs at '+l.offer.name+' · $'+l.cost.toFixed(2)+' · '+l.offer.source+' · '+l.offer.updated));
      box.append(prices);
    }
    if (!q.complete || plan.overBudget) box.append(el('p',q.complete?'Above your budget. Ask for a cheaper plan.':'Prices are incomplete. Budget cannot be verified.','alert alert-warn'));
    thread.append(box);
  }
  function render(thread, result) {
    thread.append(el('p',result.answer,'bubble'));
    review(thread,result);
  }
  async function restore() {
    const thread = document.querySelector('#thread');
    if (!thread || thread.dataset.ready) return;
    thread.dataset.ready = 'true';
    const clear = document.querySelector('#clear-chat');
    clear.onclick = async () => {
      if (!confirm('Delete this conversation and its pending proposals? Saved meals and lists will stay.')) return;
      const res = await fetch('/api/assistant/history',{method:'DELETE', headers:{'X-CSRF-TOKEN':document.querySelector('#ask').elements._csrf.value}}).catch(()=>null);
      if (res?.ok) thread.replaceChildren();
      else thread.append(el('p','Unable to clear history. Please refresh.','alert alert-err'));
    };
    try {
      const response = await fetch('/api/assistant/history');
      if (!response.ok) throw new Error();
      const history = await response.json();
      if (thread.childElementCount) return;
      for (const item of history) {
        thread.append(el('p',item.message,'bubble mine'));
        render(thread,item.result);
      }
    } catch {
      thread.append(el('p','Unable to load your history. Try refreshing.','alert alert-err'));
    }
  }
  document.addEventListener('meal:page',restore);
  function review(thread, result) {
    if (result.plan) {
      preview(thread,result.plan);
      if (result.planInput?.preferVegetarian) thread.append(el('p','Meat ingredients were deprioritized. Vegetarian suitability is unverified.','muted'));
    }
    if (result.comparison) {
      const c=result.comparison;
      preview(thread,{...c,meals:[],remove:[],comparison:true});
      for (const s of c.savings) thread.append(el('p','Optional swap · replace '+s.insteadOf+' with '+s.replacement.quantity+' '+s.replacement.unit+' '+s.replacement.name+' · estimated basket USD '+s.estimate.total+' (sample or manual prices). Check suitability before swapping.','bubble'));
      for (const store of c.stores) thread.append(el('p',store.name+' · '+store.found+'/'+store.items+' items · USD '+store.total+' with delivery · sample or manual','bubble'));
    }
    if (result.decision && result.decision!=='pending') thread.append(el('p','Proposal '+result.decision,'muted'))
    if (result.cards) cards(thread,result.cards);
    if (result.planInput && result.planInput.allowSwaps) thread.append(el('p','Review the substitutions listed under each meal. Check ingredients and labels before cooking.','muted'));
    if (result.action) {
      const a = result.action, card = el('section', null, 'card');
      card.append(el('h3',a.label),el('p',a.quantity+(a.expiry?' · expires '+a.expiry:'')));
      for (const n of a.deductions) {
        card.append(el('p',n.name+' · deduct '+n.fromPantry+' '+n.unit));
        for (const swap of n.swaps) card.append(el('p','Deduct '+swap.name+' · '+swap.quantity+' '+swap.unit));
      }
      thread.append(card);
    }
    if (!result.proposalId) return;
    const box = el('div',null,'card');
    if (result.plan) box.dataset.pendingPlan = "true";
    const status = el('p','Review these changes. This proposal expires after 15 minutes.');
    const controls = el('div',null,'chat-actions');
    for (const decision of ['confirm','cancel']) {
      const btn = el('button',decision==='confirm'?'Confirm changes':'Cancel',decision==='confirm'?'btn':'btn btn-ghost');
      btn.onclick = async () => {
        controls.querySelectorAll('button').forEach(b=>b.disabled=true);
        try {
          const res = await fetch('/api/assistant/proposals/'+result.proposalId+'/'+decision,{
            method:'POST', headers:{'X-CSRF-TOKEN':document.querySelector('#ask').elements._csrf.value}
          });
          if (!res.ok) throw new Error();
          const data = await res.json();
          delete box.dataset.pendingPlan;
          controls.replaceChildren();
          status.textContent = data.status==='confirmed'?'Changes saved.':'Cancelled. No changes made.';
          if (data.status==='confirmed') {
            for (const [url,title] of [['/week','View plan'],['/pantry','View pantry'],['/lists','View lists']]) {
              const link = el('a',title,'btn btn-soft');
              link.href=url==='/lists' && data.listId ? url+'?id='+data.listId : url;
              controls.append(link);
            }
          }
        } catch {
          status.textContent='Unable to verify this proposal. Check current data and ask for a fresh preview.';
        }
      };
      controls.append(btn);
    }
    box.append(status,controls);
    thread.append(box);
  }
  function cards(thread, results) {
    if (!results.length) thread.append(el('p','No eligible recipes. Some catalogue details may be unverified.','bubble'));
    for (const c of results) {
      const r = c.recipe, card = el('article',null,'card');
      const link = el('a',r.title);
      link.href = '/recipe?id='+r.recipe_id+'&servings='+c.servings;
      const heading = el('h3');
      heading.append(link);
      card.append(heading, el('p', c.gaps.length ? 'Alternative · '+c.gaps.join(' · ') : 'Matches your filters'));
      card.append(el('p',r.calories_per_serving+' kcal per serving ('+r.calorie_source+' source) · '+
        (r.prep_minutes ? r.prep_minutes+' min ('+r.source+')' : 'Prep time unknown')+' · '+c.servings+' servings','muted'));
      card.append(el('p','On hand — '+(c.available.map(i=>i.name+' '+i.have+' '+i.base_unit).join(', ') || 'None')));
      card.append(el('p','Missing — '+(c.missing.map(i=>i.name+' '+i.missing+' '+i.base_unit).join(', ') || 'Nothing')));
      for (const swap of c.swaps) card.append(el('p',swap.ingredient+' → '+swap.substitute+' × '+swap.ratio+' ('+swap.available+' '+swap.base_unit+' on hand)'));
      const add = el('button','Add to meal plan','btn btn-soft');
      add.type = 'button';
      add.onclick = () => {
        const input = document.querySelector('#question');
        input.value = 'Plan recipe #'+r.recipe_id+' for '+c.servings+' servings on ';
        input.focus();
      };
      card.append(add);
      thread.append(card);
    }
  }
  document.addEventListener('click', e => {
    const prompt = e.target.closest('[data-prompt]');
    if (!prompt) return;
    const input = document.querySelector('#question');
    input.value = prompt.textContent.trim();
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
    const clear = document.querySelector('#clear-chat');
    clear.disabled = true;
    status.textContent = 'Thinking…';
    try {
      const response = await fetch('/api/assistant', {
        method:'POST', headers:{'Content-Type':'application/json','X-CSRF-TOKEN':form.elements._csrf.value},
        body:JSON.stringify({message})
      });
      if (!response.ok) throw new Error(response.status);
      const result = await response.json();
      if (result.plan) thread.querySelectorAll('[data-pending-plan]').forEach(box=>box.replaceChildren(el('p','Superseded by a new plan.')));
      render(thread,result);
      input.value = '';
    } catch (error) {
      const errors = {429:'Please wait a minute before trying again.',401:'Please sign in again.',403:'Refresh the page and try again.'};
      thread.append(el('p', errors[error.message] || 'The assistant is unavailable. Please try again later.', 'alert alert-err'));
    } finally {
      input.disabled = form.querySelector('button').disabled = false;
      clear.disabled = false;
      status.textContent = '';
      if (form.isConnected) input.focus();
    }
  });
})();
