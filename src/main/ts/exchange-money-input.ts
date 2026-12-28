/** Exact Vietnamese currency input: grouping dots, optional decimal comma, no Number rounding. */
function parseExchangeMoney(value: string): string | null {
  const text = value.trim();
  if (text.length > 40) return null;
  const match = text.match(/^(\d+|\d{1,3}(?:\.\d{3})+)(?:,(\d{1,2}))?$/);
  if (!match) return null;
  const whole = BigInt(match[1].replace(/\./g, ''));
  if (whole > 9999999999999999n) return null;
  return whole.toString() + (match[2] ? '.' + match[2].padEnd(2, '0') : '');
}

document.querySelectorAll<HTMLInputElement>('[data-exchange-money]').forEach(input => {
  input.type = 'text';
  input.inputMode = 'decimal';
  input.autocomplete = 'off';
  input.maxLength = 40;
  let lastPasteDigitsOnly = false;
  input.addEventListener('paste', event => {
    const text = event.clipboardData?.getData('text') ?? '';
    lastPasteDigitsOnly = /^\d+$/.test(text.trim());
  });
  const update = (event?: Event): void => {
    let raw = input.value;
    const position = input.selectionStart ?? raw.length;
    const before = raw.slice(0, position).replace(/\./g, '').length;
    // Grouping changes during editing or pasting digits must not turn 20.000 + 0 into an invalid amount.
    if (event instanceof InputEvent && (/^\d$/.test(event.data ?? '') || event.inputType.startsWith('delete')
        || (event.inputType === 'insertFromPaste' && lastPasteDigitsOnly))) {
      raw = raw.replace(/\./g, '');
    }
    lastPasteDigitsOnly = false;
    const amount = parseExchangeMoney(raw);
    input.setCustomValidity(amount === null || !/[1-9]/.test(amount)
      ? 'Nhập số tiền lớn hơn 0, ví dụ 20.000 hoặc 20.000,50.' : '');
    if (amount === null) return;
    const [whole] = amount.split('.');
    input.value = BigInt(whole).toLocaleString('vi-VN') + (raw.includes(',') ? ',' + raw.split(',')[1] : '');
    if (document.activeElement === input) {
      let caret = 0, count = 0;
      while (caret < input.value.length && count < before) {
        if (input.value[caret] !== '.') count++;
        caret++;
      }
      input.setSelectionRange(caret, caret);
    }
  };
  input.addEventListener('input', update);
  input.addEventListener('blur', () => {
    update();
    if (/,0{1,2}$/.test(input.value)) input.value = input.value.replace(/,0{1,2}$/, '');
  });
  input.form?.addEventListener('formdata', event => {
    (event as FormDataEvent).formData.set(input.name, parseExchangeMoney(input.value) ?? '');
  });
});
