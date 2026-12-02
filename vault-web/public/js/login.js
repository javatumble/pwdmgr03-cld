(async () => {
  const $ = (id) => document.getElementById(id);
  let MIN_PASSWORD = 8;
  const client = VaultApi.createClient({});
  let setupMode = false;

  function showError(msg) {
    $('authError').textContent = msg;
    $('authError').hidden = false;
  }

  try {
    const status = await client.status();
    if (status.loggedIn) { location.replace('/'); return; }
    setupMode = !status.setup;
    MIN_PASSWORD = status.minPasswordLength || MIN_PASSWORD;
  } catch (e) {
    $('authSubtitle').textContent = 'Could not reach the server.';
    return;
  }

  if (setupMode) {
    $('authSubtitle').textContent = `Welcome! Create the username and password you'll use to open your vault (at least ${MIN_PASSWORD} characters).`;
    $('confirmRow').hidden = false;
    $('aPass2').required = true;
    $('aPass').autocomplete = 'new-password';
    $('authSubmit').textContent = 'Create account';
  } else {
    $('authSubtitle').textContent = 'Log in to open your vault.';
  }
  $('authForm').hidden = false;
  $('aUser').focus();

  $('authForm').addEventListener('submit', async (ev) => {
    ev.preventDefault();
    $('authError').hidden = true;
    const username = $('aUser').value;
    const password = $('aPass').value;

    if (setupMode) {
      if (password.length < MIN_PASSWORD) return showError(`Password must be at least ${MIN_PASSWORD} characters.`);
      if (password !== $('aPass2').value) return showError('The passwords do not match.');
    }

    const btn = $('authSubmit');
    btn.disabled = true;
    try {
      if (setupMode) await client.setup(username, password);
      else await client.login(username, password);
      location.replace('/');
    } catch (err) {
      showError(err.fields ? err.fields[Object.keys(err.fields)[0]] : err.message);
      btn.disabled = false;
      $('aPass').select();
    }
  });
})();
