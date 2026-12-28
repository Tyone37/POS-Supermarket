const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const source = fs.readFileSync('src/main/resources/static/js/cart-update.js', 'utf8');

// Exercise the real delegated submit handler and its server HTML response contract.
function setup({ quantity = '9', responseUrl = 'http://pos.test/sales/10', ok = true, feedback = 'Tồn thay đổi: 10 xuống 5', fail = false } = {}) {
  class Element { setAttribute() {} removeAttribute() {} focus() {} }
  class Form extends Element {
    method = 'post'; action = 'http://pos.test/sales/10/quantity'; dataset = { confirmUrl: '/sales/10/remove/30' };
    matches(selector) { return selector.includes('.quantity-form'); }
    querySelector(selector) { return selector.includes('itemId') ? { value: '30' } : input; }
    reset() { input.value = '10'; }
  }
  const input = { value: quantity, step: '1', checkValidity: () => true, focus() {} };
  const form = new Form();
  const handlers = new Map(), assigned = [], calls = [];
  const oldFeedback = { cleared: false, replaceChildren() { this.cleared = true; } };
  const cart = new Element();
  cart.quantity = 10; cart.total = 50000;
  cart.querySelector = () => ({ scrollTop: 13 }); cart.querySelectorAll = () => [];
  cart.replaceChildren = (...rows) => { cart.quantity = rows[0].quantity; cart.total = rows[0].total; };
  const notice = Object.assign(new Element(), { dataset: {}, hidden: false, textContent: '', className: '' });
  const root = new Element();
  root.querySelector = selector => selector === '.pagehead' ? { after() {} }
    : selector === '.cart' ? cart : selector === '[data-cart-feedback]' ? oldFeedback : null;
  root.querySelectorAll = () => [form];
  root.addEventListener = (type, handler) => handlers.set(type, handler);
  class Parser {
    parseFromString() { return { querySelector: selector => selector.includes('.cart')
      ? { childNodes: [{ quantity: 5, total: 25000 }] }
      : selector.includes('[data-cart-feedback]') ? (feedback ? { textContent: feedback, classList: { contains: () => false } } : null)
      : selector === '[role="alert"]' ? { textContent: 'Tồn kho không đủ' } : null }; }
  }
  const context = {
    Event, document: { dispatchEvent(event) { assert.equal(event.type, "pos:catalog-refresh"); }, querySelector: () => root, createElement: () => notice, activeElement: null },
    HTMLElement: Element, Element, HTMLFormElement: Form, DOMParser: Parser, URL,
    FormData: class { constructor() { this.quantity = input.value; } },
    location: { origin: 'http://pos.test', pathname: '/sales/10', href: 'http://pos.test/sales/10' },
    window: { location: { assign: url => assigned.push(url) } },
    fetch: async (url, options) => {
      calls.push({ url, options });
      if (fail && calls.length === 1) throw new Error('Connection lost');
      return { ok, url: responseUrl, text: async () => 'server HTML' };
    }
  };
  vm.runInNewContext(source, context);
  return { cart, notice, oldFeedback, root, input, assigned, calls,
    submit: () => handlers.get('submit')({ target: form, preventDefault() {}, stopImmediatePropagation() {} }) };
}

test('uses server quantity and total, displays adjustment reason after AJAX cart patch', async () => {
  const ui = setup(); await ui.submit();
  assert.equal(ui.calls.length, 1); assert.equal(ui.calls[0].options.body.quantity, '9');
  assert.equal(ui.cart.quantity, 5); assert.equal(ui.cart.total, 25000);
  assert.match(ui.notice.textContent, /10 xuống 5/); assert.equal(ui.notice.hidden, false);
  assert.equal(ui.notice.className, 'notice warning'); assert.equal(ui.oldFeedback.cleared, true);
  assert.equal(ui.root.inert, false);
});

test('out-of-stock response navigates to confirmation without automatically deleting a line', async () => {
  const ui = setup({ quantity: '1', responseUrl: 'http://pos.test/sales/10/remove/30?stockChanged=true' });
  await ui.submit();
  assert.deepEqual(ui.assigned, ['http://pos.test/sales/10/remove/30?stockChanged=true']);
  assert.equal(ui.calls.length, 1); assert.equal(ui.cart.quantity, 10);
  assert.equal(ui.calls[0].options.body.quantity, '1');
});

test('rejected update keeps the cart and restores the displayed input', async () => {
  const ui = setup({ ok: false }); await ui.submit();
  assert.equal(ui.cart.quantity, 10); assert.equal(ui.cart.total, 50000); assert.equal(ui.input.value, '10');
  assert.match(ui.notice.textContent, /Tồn kho/); assert.equal(ui.notice.className, 'notice danger');
});

test('lost POST response reloads server cart and never replays the write', async () => {
  const ui = setup({ fail: true }); await ui.submit();
  assert.equal(ui.calls.length, 2); assert.equal(ui.calls[0].options.method, 'POST');
  assert.equal(ui.calls[1].options.method, undefined); assert.equal(ui.cart.quantity, 5);
  assert.equal(ui.cart.total, 25000); assert.equal(ui.root.inert, false);
});
