const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const listeners = {};
const notice = {dataset: {}, setAttribute() {}};
const quantity = {value: '4', defaultValue: '4'};
const row = price => ({dataset: {linePrice: '16:' + price}});
let price = 26000, patches = 0;
const cart = {
  querySelector() { return null; },
  querySelectorAll(selector) {
    if (selector === 'input') return [quantity];
    return selector === '[data-line-price]' ? [row(price)] : [];
  },
  replaceChildren(value) { price = value; patches++; }
};
const root = {
  querySelector(selector) { return selector === '.cart' ? cart : null; },
  addEventListener(name, fn) { listeners[name] = fn; }
};
const document = {querySelector: () => root, createElement: () => notice};
vm.runInNewContext(fs.readFileSync('src/main/resources/static/js/cart-update.js', 'utf8'), {document, window: {}});
const preview = value => listeners['pos:cart-preview']({detail: {
  querySelector(selector) {
    if (selector === 'main[data-cart] .cart') return {childNodes: [value]};
    return selector === '[data-line-price]' ? row(value) : null;
  },
  querySelectorAll() { return [row(value)]; }
}});
preview(26000);
assert.equal(patches, 0);
preview(25000);
assert.equal(price, 25000);
assert.equal(notice.hidden, false);
quantity.value = '5';
preview(27000);
assert.equal(patches, 1);
assert.equal(quantity.value, '5');
quantity.defaultValue = '5';
preview(27000);
assert.equal(price, 27000);
assert.equal(patches, 2);
