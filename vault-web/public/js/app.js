(() => {
  const $ = (id) => document.getElementById(id);

  const state = {
    categories: [],
    uncategorized: 0,
    selected: 'all', // 'all' | 'none' | category id (number)
    query: '',
    entries: [],
  };

  // ---------- API ----------
  // api.js knows the backend's addresses; a 401 answer sends the person to the login screen.
  const { safeUrl, generatePassword, importSummary } = VaultUtil;
  const client = VaultApi.createClient({ onUnauthorized: () => { location.href = '/login'; } });

  // A validation answer carries one message per field; show the first one, else the general message.
  function messageOf(err) {
    if (err.fields) {
      const first = Object.keys(err.fields)[0];
      if (first) return err.fields[first];
    }
    return err.message;
  }

  // ---------- Helpers ----------
  function el(tag, props = {}, ...children) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(props)) {
      if (k === 'class') node.className = v;
      else if (k === 'text') node.textContent = v;
      else if (k.startsWith('on')) node.addEventListener(k.slice(2), v);
      else node.setAttribute(k, v);
    }
    children.flat().forEach((c) => c && node.append(c));
    return node;
  }

  let toastTimer;
  function toast(msg, ms = 1800) {
    const t = $('toast');
    t.textContent = msg;
    t.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => (t.hidden = true), ms);
  }

  async function copy(text, label) {
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      const ta = document.createElement('textarea');
      ta.value = text;
      document.body.append(ta);
      ta.select();
      document.execCommand('copy');
      ta.remove();
    }
    toast(`${label} copied`);
  }

  // ---------- Loading ----------
  async function loadCategories() {
    const data = await client.categories();
    state.categories = data.categories;
    state.uncategorized = data.uncategorized;
    renderSidebar();
    fillCategorySelect();
  }

  async function loadEntries() {
    state.entries = await client.entries({ q: state.query, category: state.selected });
    renderEntries();
  }

  async function refresh() {
    await loadCategories();
    await loadEntries();
  }

  // ---------- Sidebar ----------
  function renderSidebar() {
    const list = $('categoryList');
    list.replaceChildren();

    const total = state.categories.reduce((s, c) => s + c.entryCount, 0) + state.uncategorized;
    const item = (key, name, count) =>
      el('button', {
        class: 'cat-item' + (state.selected === key ? ' active' : ''),
        onclick: () => { state.selected = key; refreshSelection(); },
      }, el('span', { text: name }), el('span', { class: 'cat-count', text: String(count) }));

    list.append(item('all', 'All entries', total));
    state.categories.forEach((c) => list.append(item(c.id, c.name, c.entryCount)));
    if (state.uncategorized > 0) list.append(item('none', 'Uncategorized', state.uncategorized));
    list.append(el('button', {
      class: 'cat-item cat-add', id: 'addCategoryBtn', type: 'button',
      text: '+ New category', onclick: () => openCategoryDialog(),
    }));

    // On phones the categories are a horizontal strip: keep the selected one in view.
    if (list.scrollWidth > list.clientWidth) {
      const active = list.querySelector('.active');
      if (active) list.scrollLeft = Math.max(0, active.offsetLeft - 20);
    }
  }

  async function refreshSelection() {
    renderSidebar();
    await loadEntries();
  }

  function currentCategory() {
    return state.categories.find((c) => c.id === state.selected);
  }

  // ---------- Entries ----------
  function fieldRow(label, value, { secret = false, copyLabel } = {}) {
    const text = el('span', {
      class: 'field-text' + (value ? '' : ' empty'),
      text: value ? (secret ? '••••••••••' : value) : '—',
    });
    const controls = [];
    if (value) {
      if (secret) {
        let shown = false;
        const toggle = el('button', {
          class: 'btn btn-ghost btn-sm', text: 'Show',
          onclick: () => {
            shown = !shown;
            text.textContent = shown ? value : '••••••••••';
            toggle.textContent = shown ? 'Hide' : 'Show';
          },
        });
        controls.push(toggle);
      }
      controls.push(el('button', {
        class: 'btn btn-ghost btn-sm', text: 'Copy',
        onclick: () => copy(value, copyLabel || label),
      }));
    }
    return [
      el('div', { class: 'field-label', text: label }),
      el('div', { class: 'field-value' }, text, ...controls),
    ];
  }

  function renderEntries() {
    // Title
    const cat = currentCategory();
    $('listTitle').textContent =
      state.selected === 'all' ? 'All entries' :
      state.selected === 'none' ? 'Uncategorized' : cat ? cat.name : 'Entries';

    // Category rename/delete actions
    const actions = $('categoryActions');
    actions.replaceChildren();
    if (cat) {
      actions.append(
        el('button', { class: 'btn btn-ghost btn-sm', text: 'Rename', onclick: () => openCategoryDialog(cat) }),
        ' ',
        el('button', { class: 'btn btn-danger btn-sm', text: 'Delete category', onclick: () => deleteCategory(cat) }),
      );
    }

    const wrap = $('entries');
    wrap.replaceChildren();

    if (!state.entries.length) {
      wrap.append(el('div', {
        class: 'empty-state',
        text: state.query ? 'No entries match your search.' : 'No entries yet. Click “Add entry” to create one.',
      }));
      return;
    }

    state.entries.forEach((e) => {
      const href = safeUrl(e.url);
      const title = el('h3', { class: 'entry-title' }, e.title);
      if (e.categoryName) title.append(el('span', { class: 'entry-cat', text: e.categoryName }));

      const head = el('div', { class: 'entry-top' },
        el('div', {},
          title,
          e.url
            ? (href
                ? el('a', { class: 'entry-url', href, target: '_blank', rel: 'noopener noreferrer', text: e.url })
                : el('span', { class: 'entry-url', text: e.url }))
            : null),
        el('div', { class: 'entry-actions' },
          el('button', { class: 'btn btn-ghost btn-sm', text: 'Edit', onclick: () => openEntryDialog(e) }),
          el('button', { class: 'btn btn-danger btn-sm', text: 'Delete', onclick: () => deleteEntry(e) }),
        ));

      const fields = el('div', { class: 'fields' },
        fieldRow('Username', e.username, { copyLabel: 'Username' }),
        fieldRow('Password', e.password, { secret: true, copyLabel: 'Password' }),
        e.notes ? el('div', { class: 'notes', text: e.notes }) : null,
      );

      wrap.append(el('article', { class: 'entry' }, head, fields));
    });
  }

  // ---------- Entry dialog ----------
  function fillCategorySelect(selectedId = '') {
    const sel = $('fCategory');
    sel.replaceChildren(el('option', { value: '', text: 'Uncategorized' }));
    state.categories.forEach((c) => {
      const o = el('option', { value: String(c.id), text: c.name });
      sel.append(o);
    });
    sel.value = selectedId === null ? '' : String(selectedId);
  }

  function openEntryDialog(entry = null) {
    $('entryError').hidden = true;
    $('entryDialogTitle').textContent = entry ? 'Edit entry' : 'Add entry';
    $('entryId').value = entry ? entry.id : '';
    $('fTitle').value = entry ? entry.title : '';
    $('fUrl').value = entry ? entry.url || '' : '';
    $('fUsername').value = entry ? entry.username || '' : '';
    $('fPassword').value = entry ? entry.password || '' : '';
    $('fPassword').type = 'password';
    $('togglePw').textContent = 'Show';
    $('fNotes').value = entry ? entry.notes || '' : '';

    const defaultCat = entry ? entry.categoryId : (typeof state.selected === 'number' ? state.selected : '');
    fillCategorySelect(defaultCat ?? '');
    $('entryDialog').showModal();
    $('fTitle').focus();
  }

  async function saveEntry(ev) {
    ev.preventDefault();
    const id = $('entryId').value;
    const body = {
      title: $('fTitle').value,
      categoryId: $('fCategory').value ? Number($('fCategory').value) : null,
      url: $('fUrl').value,
      username: $('fUsername').value,
      password: $('fPassword').value,
      notes: $('fNotes').value,
    };
    try {
      if (id) await client.updateEntry(id, body);
      else await client.createEntry(body);
      $('entryDialog').close();
      toast(id ? 'Entry updated' : 'Entry added');
      await refresh();
    } catch (err) {
      $('entryError').textContent = messageOf(err);
      $('entryError').hidden = false;
    }
  }

  async function deleteEntry(entry) {
    if (!confirm(`Delete "${entry.title}"? This cannot be undone.`)) return;
    try {
      await client.deleteEntry(entry.id);
      toast('Entry deleted');
      await refresh();
    } catch (err) { alert(messageOf(err)); }
  }

  // ---------- Category dialog ----------
  function openCategoryDialog(cat = null) {
    $('categoryError').hidden = true;
    $('categoryDialogTitle').textContent = cat ? 'Rename category' : 'New category';
    $('categoryId').value = cat ? cat.id : '';
    $('fCategoryName').value = cat ? cat.name : '';
    $('categoryDialog').showModal();
    $('fCategoryName').focus();
  }

  async function saveCategory(ev) {
    ev.preventDefault();
    const id = $('categoryId').value;
    const body = { name: $('fCategoryName').value };
    try {
      const result = id
        ? await client.renameCategory(id, body.name)
        : await client.addCategory(body.name);
      $('categoryDialog').close();
      if (!id) state.selected = result.id;
      await refresh();
    } catch (err) {
      $('categoryError').textContent = err.message;
      $('categoryError').hidden = false;
    }
  }

  async function deleteCategory(cat) {
    const msg = cat.entryCount
      ? `Delete category "${cat.name}"? Its ${cat.entryCount} entr${cat.entryCount === 1 ? 'y' : 'ies'} will be kept as Uncategorized.`
      : `Delete category "${cat.name}"?`;
    if (!confirm(msg)) return;
    try {
      await client.deleteCategory(cat.id);
      state.selected = 'all';
      await refresh();
    } catch (err) { alert(messageOf(err)); }
  }

  // ---------- Export ----------
  function openExportDialog() {
    const sel = $('xScope');
    sel.replaceChildren(el('option', { value: 'all', text: 'All categories (grouped by category)' }));
    state.categories.forEach((c) =>
      sel.append(el('option', { value: String(c.id), text: `${c.name} (${c.entryCount})` })));
    if (state.uncategorized > 0) {
      sel.append(el('option', { value: 'none', text: `Uncategorized (${state.uncategorized})` }));
    }
    sel.value = String(state.selected);
    if (sel.selectedIndex < 0) sel.value = 'all';
    $('exportDialog').showModal();
  }

  function doExport(ev) {
    ev.preventDefault();
    const scope = $('xScope').value;
    const a = document.createElement('a');
    a.href = client.exportUrl($('xFormat').value, /^\d+$/.test(scope) ? Number(scope) : scope);
    document.body.append(a);
    a.click();
    a.remove();
    $('exportDialog').close();
    toast('Download started');
  }

  // ---------- Import ----------
  function openImportDialog() {
    $('importMsg').hidden = true;
    $('iFile').value = '';
    $('iText').value = '';
    $('iFormat').value = 'auto';
    $('importDialog').showModal();
  }

  // FileReader works in older mobile browsers that lack Blob.text()
  function readFileText(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result));
      reader.onerror = () => reject(reader.error);
      reader.readAsText(file);
    });
  }

  async function onImportFile(ev) {
    const file = ev.target.files[0];
    if (!file) return;
    try {
      $('iText').value = await readFileText(file);
    } catch {
      $('importMsg').textContent = 'Could not read that file.';
      $('importMsg').hidden = false;
      return;
    }
    const ext = file.name.split('.').pop().toLowerCase();
    $('iFormat').value = ext === 'csv' || ext === 'tsv' ? 'csv' : 'auto';
  }

  async function doImport(ev) {
    ev.preventDefault();
    const msg = $('importMsg');
    const content = $('iText').value;
    if (!content.trim()) {
      msg.textContent = 'Choose a file or paste some data first.';
      msg.hidden = false;
      return;
    }
    try {
      const r = await client.importText(content, $('iFormat').value, $('iSkipDup').checked);
      $('importDialog').close();
      toast(importSummary(r), 4500);
      state.selected = 'all';
      await refresh();
    } catch (err) {
      msg.textContent = messageOf(err);
      msg.hidden = false;
    }
  }

  // ---------- Wiring ----------
  $('exportBtn').addEventListener('click', openExportDialog);
  $('exportForm').addEventListener('submit', doExport);
  $('cancelExport').addEventListener('click', () => $('exportDialog').close());
  $('importBtn').addEventListener('click', openImportDialog);
  $('importForm').addEventListener('submit', doImport);
  $('iFile').addEventListener('change', onImportFile);
  $('cancelImport').addEventListener('click', () => $('importDialog').close());

  // ---------- Log out / change login password ----------
  $('logoutBtn').addEventListener('click', async () => {
    try { await client.logout(); } catch (e) { /* ignore */ }
    location.href = '/login';
  });

  $('changePwBtn').addEventListener('click', () => {
    $('pwForm').reset();
    $('pwError').hidden = true;
    $('pwDialog').showModal();
    $('pCurrent').focus();
  });
  $('cancelPw').addEventListener('click', () => $('pwDialog').close());
  $('pwForm').addEventListener('submit', async (ev) => {
    ev.preventDefault();
    const showErr = (m) => { $('pwError').textContent = m; $('pwError').hidden = false; };
    if ($('pNew').value !== $('pConfirm').value) return showErr('The new passwords do not match.');
    try {
      await client.changePassword($('pCurrent').value, $('pNew').value);
      $('pwDialog').close();
      toast('Login password changed');
    } catch (err) { showErr(messageOf(err)); }
  });
  let searchTimer;
  $('search').addEventListener('input', (e) => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => { state.query = e.target.value.trim(); loadEntries(); }, 200);
  });
  $('addEntryBtn').addEventListener('click', () => openEntryDialog());
  $('entryForm').addEventListener('submit', saveEntry);
  $('categoryForm').addEventListener('submit', saveCategory);
  $('cancelEntry').addEventListener('click', () => $('entryDialog').close());
  $('cancelCategory').addEventListener('click', () => $('categoryDialog').close());
  $('togglePw').addEventListener('click', () => {
    const input = $('fPassword');
    const show = input.type === 'password';
    input.type = show ? 'text' : 'password';
    $('togglePw').textContent = show ? 'Hide' : 'Show';
  });
  $('genPw').addEventListener('click', () => {
    $('fPassword').value = generatePassword();
    $('fPassword').type = 'text';
    $('togglePw').textContent = 'Hide';
  });

  // First ask the backend who we are. Not signed in? The client's 401 handling or this check opens the login page.
  client.status().then((st) => {
    if (!st.loggedIn) { location.replace('/login'); return null; }
    return refresh();
  }).catch((err) => {
    $('entries').textContent = 'Failed to load data: ' + err.message;
  });
})();
