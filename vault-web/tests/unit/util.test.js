const { safeUrl, generatePassword, buildQuery, plural, importSummary } = require('../../public/js/util.js');

describe('safeUrl', () => {
  test('keeps http and https addresses', () => {
    expect(safeUrl('https://example.com/a?b=1')).toBe('https://example.com/a?b=1');
    expect(safeUrl('http://example.com')).toBe('http://example.com/');
  });

  test('adds https:// when the protocol is missing', () => {
    expect(safeUrl('example.com')).toBe('https://example.com/');
  });

  test('refuses dangerous or broken addresses', () => {
    expect(safeUrl('javascript:alert(1)')).toBeNull();
    expect(safeUrl('data:text/html,<b>x</b>')).toBeNull();
    expect(safeUrl('ftp://example.com')).toBeNull();
    expect(safeUrl('')).toBeNull();
    expect(safeUrl(null)).toBeNull();
  });
});

describe('generatePassword', () => {
  // A fake random source so the result is predictable.
  const counting = (a) => { for (let i = 0; i < a.length; i++) a[i] = i; return a; };

  test('has the requested length and defaults to 16', () => {
    expect(generatePassword(20, counting)).toHaveLength(20);
    expect(generatePassword(undefined, counting)).toHaveLength(16);
  });

  test('only uses characters from the allowed alphabet', () => {
    const pw = generatePassword(200, counting);
    expect(/^[A-HJ-NP-Za-km-z2-9!@#$%^&*\-_=+]+$/.test(pw)).toBe(true);
  });

  test('uses the random source it is given', () => {
    expect(generatePassword(3, counting)).toBe('ABC');
  });
});

describe('buildQuery', () => {
  test('joins values and encodes them', () => {
    expect(buildQuery({ q: 'a b&c', category: 3 })).toBe('q=a%20b%26c&category=3');
  });

  test('leaves out empty values but keeps 0', () => {
    expect(buildQuery({ q: '', category: undefined, x: null, y: 0 })).toBe('y=0');
    expect(buildQuery()).toBe('');
  });
});

describe('importSummary', () => {
  test('describes what was imported', () => {
    expect(plural(1, 'entry', 'entries')).toBe('1 entry');
    expect(importSummary({ imported: 3, skippedDuplicates: 0, skippedInvalid: 0, categoriesCreated: 0 }))
      .toBe('Imported 3 entries');
  });

  test('mentions skipped rows and new categories', () => {
    expect(importSummary({ imported: 1, skippedDuplicates: 2, skippedInvalid: 1, categoriesCreated: 2 }))
      .toBe('Imported 1 entry, skipped 3, created 2 categories');
  });
});
