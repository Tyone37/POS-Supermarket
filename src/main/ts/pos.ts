const cashForm = document.querySelector<HTMLFormElement>("#cash-form");
const cashInput = document.querySelector<HTMLInputElement>("#cashReceived");
const preview = document.querySelector<HTMLOutputElement>("#change-preview");
const changeCard = preview?.closest<HTMLElement>(".cash-change-card");
const changeLabel = preview?.querySelector(".cash-change-label");
const changeAmount = preview?.querySelector("[data-change-amount]");
if (cashForm && cashInput && changeCard && changeLabel && changeAmount) {
  const [wholePart = "0", fracPart = ""] = (cashForm.dataset.total ?? "0").split(".");
  const total = BigInt(wholePart || "0") + (/[1-9]/.test(fracPart) ? 1n : 0n);
  const update = (): void => {
    const input = typeof parseMoneyInput === "function" ? parseMoneyInput(cashInput.value) : cashInput.value.trim();
    if (input === null || !/^\d{1,16}$/.test(input)) {
      changeCard.hidden = true;
      return;
    }
    const difference = BigInt(input) - total;
    const shortfall = difference < 0n;
    changeLabel.textContent = shortfall ? "Còn thiếu" : "Tiền thừa";
    changeAmount.textContent = (shortfall ? -difference : difference).toLocaleString("vi-VN");
    changeCard.dataset.state = shortfall ? "shortfall" : "change";
    changeCard.hidden = false;
  };
  cashInput.addEventListener("input", update);
  update();
}
document.querySelectorAll<HTMLFormElement>(".quantity-form").forEach((form) => {
  form.addEventListener("submit", (event) => {
    const quantity = form.querySelector<HTMLInputElement>('input[name="quantity"]');
    if (quantity && Number(quantity.value) === 0 && form.dataset.confirmUrl) {
      event.preventDefault();
      window.location.assign(form.dataset.confirmUrl);
    }
  });
});

const cart = document.querySelector<HTMLElement>("main[data-cart]");
let cartPending = false;
cart?.addEventListener("submit", (event) => {
  const form = event.target;
  if (!(form instanceof HTMLFormElement) || form.method.toLowerCase() !== "post" || event.defaultPrevented) return;
  if (cartPending) {
    event.preventDefault();
    return;
  }
  cartPending = true;
  cart.inert = true;
});
window.addEventListener("pageshow", () => {
  cartPending = false;
  if (cart) cart.inert = false;
  cart?.querySelectorAll<HTMLInputElement>('input[name="quantity"]').forEach((input) => {
    input.value = input.defaultValue;
  });
});
document.querySelectorAll<HTMLButtonElement>("[data-quantity-change]").forEach((button) => {
  button.addEventListener("click", () => {
    const form = button.form;
    const quantity = form?.querySelector<HTMLInputElement>('input[name="quantity"]');
    if (cartPending || !form || !quantity || !quantity.checkValidity()) return;
    const steps = quantity.step === "0.001" ? 1000 : 1;
    if (button.dataset.quantityChange === "1") quantity.stepUp(steps);
    else quantity.stepDown(steps);
    form.requestSubmit();
  });
});
