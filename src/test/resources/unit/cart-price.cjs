const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const listeners = {};
const notice = {dataset: {}, setAttribute() {}};
const quantity = {value: '4', defaultValue: '4'};
let price = 26000, patches = 0, total = 104000;
const cell = (value, change) => ({value, replaceWith(next) {change(next.value);}});
const row = value => ({
  dataset: {linePrice: '16:' + value},
  querySelector(selector) {
    if (selector === '.price') return cell(value, v => { price = v; patches++; });
    if (selector === '.amount > .number') return cell(value * 4, v => {total = v;});
    return quantity;
  }
});
const current = row(price);
const cart = {
  querySelector(selector) {
    if (selector === '.cart-offers') return {matches: () => true};
    if (selector === '.cart-summary') return cell(total, v => {total = v;});
    return null;
  },
  querySelectorAll(selector) {
    if (selector === 'input[name="quantity"]') return [quantity];
    return selector === '[data-line-price]' ? [current] : [];
  }
};
const root = {
  querySelector(selector) { return selector === '.cart' ? cart : null; },
  addEventListener(name, fn) { listeners[name] = fn; }
};
const document = {querySelector: () => root, createElement: () => notice};
vm.runInNewContext(fs.readFileSync('src/main/resources/static/js/cart-update.js', 'utf8'), {document, window: {}});
const preview = value => listeners['pos:cart-preview']({detail: {
  querySelector(selector) {
    if (selector === 'main[data-cart] .cart') return {querySelectorAll: () => [row(value)], querySelector: () => cell(value * 4)};
    return selector === '[data-line-price]' ? row(value) : null;
  },
  querySelectorAll() { return [row(value)]; }
}});
preview(26000);
assert.equal(patches, 0);
preview(25000);
assert.equal(price, 25000);
assert.equal(total, 100000);
preview(25000);
assert.equal(patches, 1);
assert.equal(notice.hidden, false);
quantity.value = '5';
preview(27000);
assert.equal(patches, 1);
assert.equal(quantity.value, '5');
quantity.defaultValue = '5';
preview(27000);
assert.equal(price, 27000);
assert.equal(patches, 2);
