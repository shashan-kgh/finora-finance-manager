document.addEventListener('DOMContentLoaded', function () {
  var toggle = document.getElementById('balance-toggle');
  if (toggle) {
    var amount = document.getElementById('balance-amount');
    var mask = amount.textContent;
    var key = 'finora.hideBalance.' + toggle.dataset.user;
    var hidden = false;
    try {
      hidden = localStorage.getItem(key) === 'true';
    } catch (error) {
      // The toggle still works when browser storage is disabled.
    }

    function renderBalance() {
      amount.textContent = hidden ? mask : amount.dataset.value;
      toggle.title = hidden ? 'Show balance' : 'Hide balance';
      toggle.setAttribute('aria-label', toggle.title);
      toggle.querySelector('.eye-slash').style.display = hidden ? '' : 'none';
    }

    renderBalance();
    toggle.hidden = false;
    toggle.addEventListener('click', function () {
      hidden = !hidden;
      renderBalance();
      try {
        localStorage.setItem(key, String(hidden));
      } catch (error) {
        // Keep the current page's setting in memory.
      }
    });
  }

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
      if (element === amount && hidden) return;
      var progress = Math.min(1, (now - started) / 650);
      var eased = 1 - Math.pow(1 - progress, 3);
      element.textContent = prefix + (value * eased).toLocaleString('en-IN', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + suffix;
      if (progress < 1) window.requestAnimationFrame(tick);
    }
    window.requestAnimationFrame(tick);
  });
  async function switchTheme(event) {
    event.preventDefault();
    var form = event.currentTarget;
    var button = form.querySelector('button');
    if (button.disabled) return;
    button.disabled = true;
    try {
      var response = await fetch(form.getAttribute('action'), {
        method: 'POST',
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
        body: new URLSearchParams(new FormData(form))
      });
      if (response.redirected) {
        window.location.assign(response.url);
        return;
      }
      if (response.status !== 204) throw new Error('Theme was not saved');

      var theme = form.elements.theme.value;
      var next = theme === 'dark' ? 'light' : 'dark';
      document.body.classList.replace('theme-' + next, 'theme-' + theme);
      form.elements.theme.value = next;
      button.textContent = 'Switch to ' + next + ' mode';
      var settings = document.querySelector('select[name="theme"]');
      if (settings) settings.value = theme;
    } catch (error) {
      window.alert('Could not save the theme. Please try again.');
    } finally {
      button.disabled = false;
    }
  }

  document.querySelectorAll('form').forEach(function (form) {
    if (form.querySelector('input[name="action"][value="switchTheme"]')) {
      form.addEventListener('submit', switchTheme);
      return;
    }
    form.addEventListener('submit', function () {
      var button = form.querySelector('button[type="submit"], button:not(.link-button)');
      if (button && form.checkValidity()) { button.disabled = true; button.textContent = 'Saving...'; }
    });
  });
});
