document.addEventListener('DOMContentLoaded', function () {
  var expenseChoice = document.querySelector('select[name="transactionId"]');
  if (expenseChoice) expenseChoice.addEventListener('change', function () {
    var option = expenseChoice.options[expenseChoice.selectedIndex];
    var amount = document.getElementById('splitAmount');
    if (option.dataset.amount && amount) amount.value = option.dataset.amount;
  });
  document.querySelectorAll('.summary-card strong, .big-number').forEach(function (element) {
    var raw = element.textContent;
    var match = raw.match(/-?[\d,]+(?:\.\d+)?/);
    if (!match) return;
    var value = parseFloat(match[0].replace(/,/g, ''));
    if (!isFinite(value) || value === 0) return;
    var start = match.index;
    var prefix = raw.slice(0, start), suffix = raw.slice(start + match[0].length);
    var started = performance.now();
    function tick(now) {
      var progress = Math.min(1, (now - started) / 650);
      var eased = 1 - Math.pow(1 - progress, 3);
      element.textContent = prefix + (value * eased).toLocaleString('en-IN', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + suffix;
      if (progress < 1) window.requestAnimationFrame(tick);
    }
    window.requestAnimationFrame(tick);
  });
  document.querySelectorAll('form').forEach(function (form) {
    form.addEventListener('submit', function () {
      var button = form.querySelector('button[type="submit"], button:not(.link-button)');
      if (button && form.checkValidity()) { button.disabled = true; button.textContent = 'Saving...'; }
    });
  });
});
