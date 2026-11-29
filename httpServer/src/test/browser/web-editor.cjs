// End-to-end smoke test for a local test server. This creates, edits and then
// removes a uniquely named fixture directory inside WEB_EDITOR_TEST_PROJECT.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { chromium } = require('playwright-core');

async function main() {
  const url = process.env.WEB_EDITOR_TEST_URL;
  const project = process.env.WEB_EDITOR_TEST_PROJECT;
  if (!url || !project) throw new Error('Set WEB_EDITOR_TEST_URL and WEB_EDITOR_TEST_PROJECT to a disposable local test project.');
  const root = new URL(url).origin;
  const folder = fs.mkdtempSync(path.join(project, 'browser-test-'));
  const dirName = path.basename(folder);
  const fileName = 'тест & editor.smali';
  const fullPath = path.join(folder, fileName);
  const relativePath = dirName + '/' + fileName;
  fs.writeFileSync(fullPath, '.class public Lexample/Test;\n');
  fs.mkdirSync(path.join(folder, 'empty-folder'));
  fs.mkdirSync(path.join(folder, 'second-folder'));
  fs.writeFileSync(path.join(folder, 'second.smali'), '.class public LSecond;\n');
  fs.writeFileSync(path.join(folder, 'syntax.smali'), '.class public Lexample/Test;\n# comment\n.method public test()V\n    const-string v0, "Hello"\n    invoke-static {v0}, Lfoo/Bar;->go()V\n    goto :cond_0\n:cond_0\n    const/4 v1, 0x1\n.end method\n');
  const wrapOriginal = '.class public L' + 'long/path/'.repeat(45) + 'Example;\n';
  fs.writeFileSync(path.join(folder, 'wrap.smali'), wrapOriginal);
  const scrollOriginal = '.line 1\n'.repeat(5000);
  fs.writeFileSync(path.join(folder, 'scroll.smali'), scrollOriginal);
  fs.writeFileSync(path.join(folder, 'sample.XML'), '<manifest><application /></manifest>\n');
  fs.writeFileSync(path.join(folder, 'sample.json'), '{"enabled": true, "count": 3}\n');
  fs.writeFileSync(path.join(folder, 'sample.yaml'), 'name: value\nenabled: true\n');
  fs.writeFileSync(path.join(folder, 'build.gradle'), 'plugins { id "example" }\n');
  fs.writeFileSync(path.join(folder, 'readme.md'), '# Header\nSome **text**\n');
  fs.writeFileSync(path.join(folder, 'custom.unknown'), 'plain text\n');
  fs.writeFileSync(path.join(folder, 'medium.smali'), '.method public test()V\n    return-void\n.end method\n'.repeat(20000));
  fs.writeFileSync(path.join(folder, 'large.smali'), Buffer.alloc(4 * 1024 * 1024 + 1, 65));
  let browser;
  try {
    browser = await chromium.launch({
      headless: true,
      executablePath: process.env.CHROMIUM_PATH || undefined,
      args: ['--no-sandbox', '--no-proxy-server']
    });
    for (const mobile of [true, false]) {
      const context = await browser.newContext({
        viewport: mobile ? { width: 393, height: 850 } : { width: 1280, height: 800 },
        isMobile: mobile, hasTouch: mobile
      });
      const page = await context.newPage();
      const errors = [];
      page.on('pageerror', error => errors.push(error.message));
      await page.goto(url, { waitUntil: 'networkidle' });
      assert.equal(page.url(), root + '/'); // Token is removed after automatic sign-in.
      const tree = page.locator('#sidebar');
      const activate = locator => mobile ? locator.tap() : locator.click();
      const back = page.getByRole('button', { name: 'Назад / Back' });
      assert(await back.isDisabled());
      assert.equal(await page.locator('#files').getAttribute('aria-pressed'), 'true');
      assert.equal(await page.locator('#editor').getAttribute('aria-pressed'), 'false');
      assert.equal(await page.locator('#current-path').innerText(), 'Проект / Project');
      await activate(tree.getByText(dirName, { exact: true }));
      await activate(tree.getByText('empty-folder', { exact: true }));
      await tree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
      assert(!page.frames().some(frame => frame.url().includes('/readFile?')));
      assert(await back.isEnabled());
      await activate(back);
      await activate(tree.getByText(fileName, { exact: true }));
      await page.locator('.ace_content').waitFor();
      await page.locator('#file-status').getByText(relativePath, { exact: true }).waitFor();
      assert.equal(await page.locator('#current-path').innerText(), dirName);
      assert.equal(await tree.getByText(fileName, { exact: true }).locator('..').getAttribute('aria-current'), 'true');
      assert.equal(await page.locator('#editor').getAttribute('aria-pressed'), 'true');
      assert.equal(await page.evaluate(() => webEditor.getTheme()), 'ace/theme/tomorrow_night');
      await page.locator('.ace-tomorrow-night').waitFor();
      assert.equal(await page.locator('#sidebar').evaluate(el => getComputedStyle(el).backgroundColor), 'rgb(17, 26, 36)');
      assert(!page.frames().some(frame => frame.url().includes('/readFile?')));
      assert.equal(await page.evaluate(() => webEditor.session.getMode().$id), 'ace/mode/smali');
      assert(await page.evaluate(() => webEditor.session.getTokens(0).some(t => t.type !== 'text')));
      assert.equal(await page.locator('#font-size').innerText(), '16 px');
      await activate(page.locator('#font-smaller'));
      await activate(page.locator('#font-smaller'));
      assert.equal(await page.locator('#font-size').innerText(), '12 px');
      assert.equal(await page.evaluate(() => webEditor.getFontSize()), '12px');
      assert(await page.locator('#btn_save').isDisabled());
      await activate(page.locator('#font-larger'));
      assert.equal(await page.locator('#font-size').innerText(), '14 px');
      assert.equal(await page.evaluate(() => localStorage.getItem('apkeditor-font-size')), '14');
      await page.evaluate(() => { for (let i = 0; i < 20; i++) document.getElementById('font-smaller').click(); });
      assert.equal(await page.locator('#font-size').innerText(), '8 px');
      assert(await page.locator('#font-smaller').isDisabled());
      await page.evaluate(() => { for (let i = 0; i < 20; i++) document.getElementById('font-larger').click(); });
      assert.equal(await page.locator('#font-size').innerText(), '32 px');
      assert(await page.locator('#font-larger').isDisabled());
      await page.evaluate(() => { for (let i = 0; i < 9; i++) document.getElementById('font-smaller').click(); });
      assert.equal(await page.locator('#font-size').innerText(), '14 px');
      await page.reload();
      await activate(tree.getByText(fileName, { exact: true }));
      await page.locator('#file-status').getByText(relativePath, { exact: true }).waitFor();
      assert.equal(await page.locator('#font-size').innerText(), '14 px');
      assert.equal(await page.evaluate(() => webEditor.getFontSize()), '14px');
      const text = '.class public Lexample/Test;\n# сохранено ' + (mobile ? 'mobile' : 'desktop') + '\n';
      await page.evaluate(value => webEditor.session.setValue(value), text);
      if (mobile) {
        await activate(back); // Editor → files, without discarding the edit.
        await tree.getByText(fileName, { exact: true }).waitFor();
        await activate(back); // Folder → parent.
        await page.locator('#current-path').getByText('Проект / Project', { exact: true }).waitFor();
        assert(await back.isDisabled());
        await activate(page.getByRole('button', { name: 'Редактор / Editor' }));
        assert(await back.isEnabled());
        assert.equal(await page.evaluate(() => webEditor.session.getValue()), text);
      }
      // Failed and oversized loads must retain dirty edits and allow navigation.
      if (mobile) {
        await activate(page.getByRole('button', { name: 'Файлы / Files' }));
        await activate(tree.getByText(dirName, { exact: true }));
      }
      page.once('dialog', dialog => dialog.accept());
      await activate(tree.getByText('large.smali', { exact: true }));
      await page.locator('#file-status').getByText(/слишком большой/).waitFor();
      assert.equal(await page.evaluate(() => webEditor.session.getValue()), text);
      if (mobile) await activate(page.getByRole('button', { name: 'Файлы / Files' }));
      await activate(tree.getByText('second-folder', { exact: true }));
      await tree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
      await activate(tree.getByText('Назад / Up', { exact: true }));
      if (mobile) await activate(page.getByRole('button', { name: 'Редактор / Editor' }));
      const saving = page.waitForResponse(response => response.url() === root + '/saveFile' && response.request().method() === 'POST');
      await activate(page.locator('#btn_save'));
      assert.equal((await saving).status(), 200);
      assert.equal(fs.readFileSync(fullPath, 'utf8'), text);
      if (mobile) {
        await activate(page.getByRole('button', { name: 'Файлы / Files' }));
      }
      await activate(tree.getByText('Назад / Up', { exact: true }));
      await tree.getByText(dirName, { exact: true }).waitFor();
      assert.deepEqual(errors, []);
      console.log((mobile ? 'Mobile' : 'Desktop') + ': automatic sign-in, navigation, edit and save OK');
      await context.close();
    }
    // The three top controls fit a narrow mobile viewport and return to root one level at a time.
    const narrowContext = await browser.newContext({ viewport: { width: 320, height: 700 }, isMobile: true, hasTouch: true });
    const narrowPage = await narrowContext.newPage();
    await narrowPage.goto(url);
    const controls = await narrowPage.locator('header button').evaluateAll(buttons => buttons.map(button => {
      const rect = button.getBoundingClientRect(); return { left: rect.left, right: rect.right, top: rect.top, bottom: rect.bottom };
    }));
    assert(controls.every(rect => rect.left >= 0 && rect.right <= 320));
    for (let i = 0; i < controls.length; i++) for (let j = i + 1; j < controls.length; j++) {
      const a = controls[i], b = controls[j];
      assert(a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top);
    }
    const narrowTree = narrowPage.locator('#sidebar');
    await narrowTree.locator('a[data-tree-url]').filter({ hasText: dirName }).locator('svg').tap();
    await narrowTree.getByText('empty-folder', { exact: true }).tap();
    await narrowTree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
    const narrowBack = narrowPage.getByRole('button', { name: 'Назад / Back' });
    await narrowBack.tap();
    await narrowTree.getByText(fileName, { exact: true }).waitFor();
    await narrowBack.tap();
    await narrowPage.locator('#current-path').getByText('Проект / Project', { exact: true }).waitFor();
    assert(await narrowBack.isDisabled());
    await narrowContext.close();
    console.log('Back button, nested folders and narrow mobile header OK');

    // Soft wrap uses the available viewport width, never modifies the file,
    // and recalculates when the screen width or font size changes.
    const wrapContext = await browser.newContext({ viewport: { width: 320, height: 750 }, isMobile: true, hasTouch: true });
    const wrapPage = await wrapContext.newPage();
    await wrapPage.goto(url);
    await wrapPage.locator('#sidebar').getByText(dirName, { exact: true }).tap();
    await wrapPage.locator('#sidebar').getByText('wrap.smali', { exact: true }).tap();
    await wrapPage.locator('#file-status').getByText(dirName + '/wrap.smali', { exact: true }).waitFor();
    const wrapInfo = () => wrapPage.evaluate(() => ({
      enabled: webEditor.session.getUseWrapMode(), rows: webEditor.session.getRowLength(0),
      text: webEditor.session.getValue(), limit: webEditor.session.getWrapLimit()
    }));
    let narrow = await wrapInfo();
    assert(narrow.enabled && narrow.rows > 1);
    assert.equal(narrow.text, wrapOriginal);
    await wrapPage.setViewportSize({ width: 650, height: 750 });
    await wrapPage.waitForFunction(limit => webEditor.session.getWrapLimit() > limit, narrow.limit);
    const wider = await wrapInfo();
    assert(wider.rows < narrow.rows);
    assert.equal(wider.text, wrapOriginal);
    await wrapPage.locator('#font-larger').tap();
    await wrapPage.waitForFunction(limit => webEditor.session.getWrapLimit() < limit, wider.limit);
    assert.equal((await wrapInfo()).text, wrapOriginal);
    const wrapEdited = wrapOriginal.replace('Example;', 'Edited;');
    await wrapPage.evaluate(value => webEditor.session.setValue(value), wrapEdited);
    const wrapSave = wrapPage.waitForResponse(response => response.url() === root + '/saveFile' && response.request().method() === 'POST');
    await wrapPage.locator('#btn_save').tap();
    assert.equal((await wrapSave).status(), 200);
    assert.equal(fs.readFileSync(path.join(folder, 'wrap.smali'), 'utf8'), wrapEdited);
    await wrapContext.close();
    console.log('Soft wrap, resizing and unchanged saved line breaks OK');

    // Use CDP touch events, not synthetic DOM events, so Ace receives a real
    // mobile drag. A quick release should continue scrolling; another touch
    // and touch cancellation must stop it without changing the document.
    const flingContext = await browser.newContext({ viewport: { width: 393, height: 800 }, isMobile: true, hasTouch: true });
    const flingPage = await flingContext.newPage();
    await flingPage.goto(url);
    await flingPage.locator('#sidebar').getByText(dirName, { exact: true }).tap();
    await flingPage.locator('#sidebar').getByText('scroll.smali', { exact: true }).tap();
    await flingPage.waitForFunction(() => window.webEditor && webEditor.$apkTouchInertia);
    const client = await flingContext.newCDPSession(flingPage);
    const box = await flingPage.locator('#web-editor').boundingBox();
    const x = box.x + box.width / 2, y = box.y + box.height * .75;
    const sendTouch = async (type, position) => client.send('Input.dispatchTouchEvent', {
      type, touchPoints: position === null ? [] : [{ x, y: position, radiusX: 2, radiusY: 2, force: 1, id: 0 }]
    });
    const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
    await sendTouch('touchStart', y);
    for (const distance of [60, 120, 180]) { await delay(30); await sendTouch('touchMove', y - distance); }
    const during = await flingPage.evaluate(() => webEditor.session.getScrollTop());
    await sendTouch('touchEnd', null);
    await flingPage.waitForFunction(value => webEditor.session.getScrollTop() > value + 20, during);
    assert.equal(await flingPage.evaluate(() => webEditor.session.getValue()), scrollOriginal);
    assert(await flingPage.locator('#btn_save').isDisabled());
    await sendTouch('touchStart', y); // Holding a new touch stops momentum immediately.
    const stopped = await flingPage.evaluate(() => webEditor.session.getScrollTop());
    await delay(150);
    assert(Math.abs((await flingPage.evaluate(() => webEditor.session.getScrollTop())) - stopped) < 1);
    await sendTouch('touchEnd', null);
    await sendTouch('touchStart', y);
    for (const distance of [50, 100]) { await delay(30); await sendTouch('touchMove', y - distance); }
    await sendTouch('touchCancel', null);
    const cancelled = await flingPage.evaluate(() => webEditor.session.getScrollTop());
    await delay(150);
    assert(Math.abs((await flingPage.evaluate(() => webEditor.session.getScrollTop())) - cancelled) < 1);
    // A long press followed by a drag is left to selection rather than inertia.
    await sendTouch('touchStart', y);
    await delay(400);
    for (const distance of [50, 100]) { await delay(30); await sendTouch('touchMove', y - distance); }
    await sendTouch('touchEnd', null);
    const longPress = await flingPage.evaluate(() => webEditor.session.getScrollTop());
    await delay(150);
    assert(Math.abs((await flingPage.evaluate(() => webEditor.session.getScrollTop())) - longPress) < 1);
    await flingPage.locator('#web-editor').tap({ position: { x: box.width / 2, y: box.height / 2 } });
    await flingPage.keyboard.insertText('# edited');
    assert(await flingPage.locator('#btn_save').isEnabled());
    assert((await flingPage.evaluate(() => webEditor.session.getValue())).includes('# edited'));
    // The direct (standalone) editor receives the same enhancement.
    flingPage.once('dialog', dialog => dialog.accept());
    await flingPage.goto(root + '/readFile?path=' + encodeURIComponent(dirName + '/scroll.smali'));
    await flingPage.waitForFunction(() => window.editor && editor.$apkTouchInertia);
    const directBox = await flingPage.locator('#editor').boundingBox();
    const directY = directBox.y + directBox.height * .75;
    await sendTouch('touchStart', directY);
    for (const distance of [60, 120, 180]) { await delay(30); await sendTouch('touchMove', directY - distance); }
    const directDuring = await flingPage.evaluate(() => editor.session.getScrollTop());
    await sendTouch('touchEnd', null);
    await flingPage.waitForFunction(value => editor.session.getScrollTop() > value + 20, directDuring);
    assert.equal(await flingPage.evaluate(() => editor.session.getValue()), scrollOriginal);
    await flingContext.close();
    console.log('Touch fling inertia, stop/cancel, long press, editing and standalone OK');

    // Real Ace modules and tokenizers are used for representative text formats.
    const syntaxContext = await browser.newContext();
    const syntaxPage = await syntaxContext.newPage();
    await syntaxPage.goto(url);
    const syntaxTree = syntaxPage.locator('#sidebar');
    await syntaxTree.getByText(dirName, { exact: true }).click();
    for (const [name, mode] of [['sample.XML', 'xml'], ['sample.json', 'json'], ['sample.yaml', 'yaml'],
      ['build.gradle', 'groovy'], ['readme.md', 'markdown'], ['custom.unknown', 'text']]) {
      await syntaxTree.getByText(name, { exact: true }).click();
      await syntaxPage.locator('#file-status').getByText(dirName + '/' + name, { exact: true }).waitFor();
      assert.equal(await syntaxPage.evaluate(() => webEditor.session.getMode().$id), 'ace/mode/' + mode, name);
      if (mode !== 'text') assert(await syntaxPage.evaluate(() => webEditor.session.getTokens(0).some(t => t.type !== 'text')), name);
    }
    assert((await syntaxPage.locator('#syntax-status').innerText()).includes('синтаксис не определён'));
    await syntaxTree.getByText('syntax.smali', { exact: true }).click();
    await syntaxPage.locator('#file-status').getByText(dirName + '/syntax.smali', { exact: true }).waitFor();
    const smaliTokens = await syntaxPage.evaluate(() => Array.from({length: 9}, (_, i) => webEditor.session.getTokens(i)));
    const hasToken = (line, value, type) => smaliTokens[line].some(token => token.value.includes(value) && token.type.includes(type));
    assert(hasToken(0, '.class', 'keyword'));
    assert(hasToken(0, 'public', 'storage'));
    assert(hasToken(0, 'Lexample/Test;', 'support'));
    assert(hasToken(1, '# comment', 'comment'));
    assert(hasToken(3, 'const-string', 'keyword'));
    assert(hasToken(3, 'v0', 'variable'));
    assert(hasToken(3, '"Hello"', 'string'));
    assert(hasToken(4, 'go', 'entity'));
    assert(hasToken(5, ':cond_0', 'entity'));
    assert(hasToken(7, '0x1', 'numeric'));
    const longLine = 'L'.repeat(100000);
    await syntaxPage.evaluate(value => webEditor.session.setValue(value), longLine);
    const longTokens = await syntaxPage.evaluate(() => webEditor.session.getTokens(0));
    assert.equal(longTokens.length, 1);
    assert.equal(longTokens[0].type, 'text');
    assert.equal(longTokens[0].value, longLine);
    // Discard only this disposable fixture before testing standalone navigation.
    syntaxPage.once('dialog', dialog => dialog.accept());
    // Standalone links also retain the font control and detect JSON syntax.
    await syntaxPage.goto(root + '/readFile?path=' + encodeURIComponent(dirName + '/sample.json'));
    await syntaxPage.waitForFunction(() => editor.session.getMode().$id === 'ace/mode/json' && editor.$apkTouchInertia);
    await syntaxPage.locator('#font-smaller').click();
    assert.equal(await syntaxPage.locator('#font-size').innerText(), '14 px');
    const directText = '{"saved":"' + 'x'.repeat(500) + '"}\n';
    await syntaxPage.evaluate(value => editor.session.setValue(value), directText);
    assert(await syntaxPage.evaluate(() => editor.session.getUseWrapMode() && editor.session.getRowLength(0) > 1));
    assert.equal(await syntaxPage.evaluate(() => editor.session.getValue()), directText);
    const directSave = syntaxPage.waitForResponse(response => response.url() === root + '/saveFile' && response.request().method() === 'POST');
    await syntaxPage.locator('#btn_save').click();
    assert.equal((await directSave).status(), 200);
    assert.equal(fs.readFileSync(path.join(folder, 'sample.json'), 'utf8'), directText);
    await syntaxContext.close();
    console.log('Syntax modes and highlighted tokens for XML, JSON, YAML, Gradle, Markdown and Smali OK');

    const noTouchContext = await browser.newContext({ viewport: { width: 393, height: 850 }, isMobile: true, hasTouch: true });
    const noTouchPage = await noTouchContext.newPage();
    await noTouchPage.route('**/touch-scroll.js', route => route.abort());
    await noTouchPage.goto(url);
    await noTouchPage.locator('#sidebar').getByText(dirName, { exact: true }).tap();
    await noTouchPage.locator('#sidebar').getByText('scroll.smali', { exact: true }).tap();
    await noTouchPage.locator('.ace_content').waitFor();
    await noTouchPage.evaluate(() => webEditor.insert('# test\n'));
    assert(await noTouchPage.locator('#btn_save').isEnabled());
    await noTouchContext.close();
    console.log('Editor still works if touch enhancement fails to load OK');

    // Navigation and mobile controls must not depend on loading Ace. If the
    // editor library fails, the user can return to files and retry.
    const noAce = await browser.newContext({ viewport: { width: 393, height: 850 }, isMobile: true, hasTouch: true });
    const noAcePage = await noAce.newPage();
    let aceRequests = 0;
    await noAcePage.route('**/src-min-noconflict/ace.js', route => { aceRequests++; return route.abort(); });
    await noAcePage.goto(url);
    const noAceTree = noAcePage.locator('#sidebar');
    await noAceTree.getByText(dirName, { exact: true }).tap();
    await noAceTree.getByText('empty-folder', { exact: true }).tap();
    await noAceTree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
    await noAcePage.getByRole('button', { name: 'Редактор / Editor' }).tap();
    assert(await noAcePage.locator('#file-status').isVisible());
    await noAcePage.getByRole('button', { name: 'Файлы / Files' }).tap();
    await noAceTree.getByText('Назад / Up', { exact: true }).tap();
    await noAceTree.getByText(fileName, { exact: true }).waitFor();
    assert.equal(aceRequests, 0);
    await noAceTree.getByText(fileName, { exact: true }).tap();
    await noAcePage.locator('#file-status').getByText(/Не удалось загрузить редактор/).waitFor();
    assert.equal(aceRequests, 1);
    await noAcePage.getByRole('button', { name: 'Файлы / Files' }).tap();
    await noAcePage.unroute('**/src-min-noconflict/ace.js');
    await noAceTree.getByText(fileName, { exact: true }).tap();
    await noAcePage.locator('.ace_content').waitFor();
    await noAcePage.locator('#file-status').getByText(relativePath, { exact: true }).waitFor();
    await noAce.close();
    console.log('Folders and controls work without Ace; editor load can be retried OK');

    // A failing fragment request explains the error without destroying edits;
    // the native link is available explicitly instead of forcing navigation.
    const fallback = await browser.newContext();
    const fallbackPage = await fallback.newPage();
    await fallbackPage.goto(url);
    const fallbackTree = fallbackPage.locator('#sidebar');
    await fallbackTree.getByText(dirName, { exact: true }).click();
    await fallbackTree.getByText(fileName, { exact: true }).click();
    await fallbackPage.locator('.ace_content').waitFor();
    await fallbackPage.evaluate(() => webEditor.session.setValue('# несохранённые изменения'));
    await fallbackPage.route('**/filetree.htm*', route => route.abort());
    await fallbackTree.getByText('empty-folder', { exact: true }).click();
    await fallbackTree.locator('#folder-status').getByText(/Не удалось открыть папку/).waitFor();
    assert.equal(await fallbackPage.evaluate(() => webEditor.session.getValue()), '# несохранённые изменения');
    assert(await fallbackTree.getByText('empty-folder', { exact: true }).isVisible());
    assert(await fallbackTree.getByRole('link', { name: 'Открыть обычным переходом' }).isVisible());
    await fallbackPage.unroute('**/filetree.htm*');
    await fallbackTree.getByText('empty-folder', { exact: true }).click();
    await fallbackTree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
    assert.equal(await fallbackTree.locator('#folder-status').innerText(), '');
    assert.equal(await fallbackPage.evaluate(() => webEditor.session.getValue()), '# несохранённые изменения');
    console.log('Folder request failure, retry and preservation of edits OK');
    await fallback.close();

    // A request which never completes must time out and leave the UI responsive.
    const stalled = await browser.newContext();
    const stalledPage = await stalled.newPage();
    await stalledPage.goto(url);
    let releaseStalled;
    const heldFolder = new Promise(resolve => { releaseStalled = resolve; });
    await stalledPage.route('**/filetree.htm*', async route => { await heldFolder; await route.abort().catch(() => {}); });
    const stalledTree = stalledPage.locator('#sidebar');
    await stalledTree.getByText(dirName, { exact: true }).click();
    await stalledTree.locator('#folder-status').getByText(/Открываем папку/).waitFor();
    await stalledTree.locator('#folder-status').getByText(/Время ожидания истекло/).waitFor({ timeout: 12000 });
    assert(await stalledTree.getByText(dirName, { exact: true }).isVisible());
    releaseStalled();
    await stalled.close();
    console.log('Stalled folder request times out and retains navigation OK');

    // Block an individual file request; an existing dirty document stays intact.
    const failure = await browser.newContext();
    const failurePage = await failure.newPage();
    await failurePage.goto(url);
    const failureTree = failurePage.locator('#sidebar');
    await failureTree.getByText(dirName, { exact: true }).click();
    await failureTree.getByText(fileName, { exact: true }).click();
    await failurePage.locator('.ace_content').waitFor();
    const dirtyText = '# несохранённый текст\n';
    await failurePage.evaluate(value => webEditor.session.setValue(value), dirtyText);
    await failurePage.route('**/fileData?*second.smali', route => route.abort());
    failurePage.once('dialog', dialog => dialog.accept());
    await failureTree.getByText('second.smali', { exact: true }).click();
    await failurePage.locator('#file-status').getByText(/Не удалось открыть файл/).waitFor();
    assert.equal(await failurePage.evaluate(() => webEditor.session.getValue()), dirtyText);
    await failurePage.route('**/saveFile', route => route.fulfill({ status: 500, body: 'Save failed' }));
    await failurePage.locator('#btn_save').click();
    await failurePage.locator('#file-status').getByText(/Не удалось сохранить/).waitFor();
    assert.equal(await failurePage.evaluate(() => webEditor.session.getValue()), dirtyText);
    assert(await failurePage.locator('#btn_save').isEnabled());
    await failureTree.getByText('second-folder', { exact: true }).click();
    await failureTree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
    await failureTree.getByText('Назад / Up', { exact: true }).click();
    await failureTree.getByText('medium.smali', { exact: true }).waitFor();
    failurePage.once('dialog', dialog => dialog.accept());
    await failureTree.getByText('medium.smali', { exact: true }).click();
    await failurePage.locator('#file-status').getByText(dirName + '/medium.smali', { exact: true }).waitFor();
    assert((await failurePage.evaluate(() => webEditor.session.getValue())).length > 900000);
    await failure.close();
    console.log('File request failure, navigation and approximately 1 MiB smali OK');

    // Edits made while a different file is loading must not be overwritten.
    const race = await browser.newContext();
    const racePage = await race.newPage();
    await racePage.goto(url);
    const raceTree = racePage.locator('#sidebar');
    await raceTree.getByText(dirName, { exact: true }).click();
    await raceTree.getByText(fileName, { exact: true }).click();
    await racePage.locator('.ace_content').waitFor();
    let releaseRequest;
    const held = new Promise(resolve => { releaseRequest = resolve; });
    let requestStarted;
    const started = new Promise(resolve => { requestStarted = resolve; });
    await racePage.route('**/fileData?*second.smali', async route => {
      requestStarted();
      await held;
      await route.continue();
    });
    await raceTree.getByText('second.smali', { exact: true }).click();
    await started;
    await racePage.evaluate(value => webEditor.session.setValue(value), dirtyText);
    releaseRequest();
    await racePage.locator('#file-status').getByText(/Текст изменился во время загрузки/).waitFor();
    assert.equal(await racePage.evaluate(() => webEditor.session.getValue()), dirtyText);
    await race.close();
    console.log('Editing during a pending open preserves changes OK');

    // Directory and file links still navigate when scripts are disabled.
    // On a phone the user can switch to the editor after re-enabling scripts.
    const noJs = await browser.newContext({ javaScriptEnabled: false });
    const noJsPage = await noJs.newPage();
    await noJsPage.goto(url);
    const noJsTree = noJsPage.locator('#sidebar');
    await noJsTree.getByText(dirName, { exact: true }).click();
    await noJsTree.getByText('empty-folder', { exact: true }).click();
    await noJsTree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
    await noJsTree.getByText('Назад / Up', { exact: true }).click();
    await noJsTree.getByText(fileName, { exact: true }).click();
    assert.equal(new URL(noJsPage.url()).pathname, '/readFile');
    assert(await noJsPage.getByRole('link', { name: '← Файлы / Files' }).isVisible());
    await noJsPage.getByRole('link', { name: '← Файлы / Files' }).click();
    await noJsPage.locator('#sidebar').getByText(fileName, { exact: true }).waitFor();
    console.log('Native file and folder navigation without scripts OK');
    await noJs.close();

    // App/browser links can be cross-site navigations. Strict cookies are not
    // sent on the redirect, causing a spurious login page despite a valid URL.
    const crossContext = await browser.newContext();
    const crossPage = await crossContext.newPage();
    await crossPage.goto('data:text/html,<html><body>External</body></html>');
    await crossPage.evaluate(privateUrl => {
      const link = document.createElement('a');
      link.href = privateUrl;
      link.textContent = 'Open editor';
      document.body.appendChild(link);
    }, url);
    await crossPage.getByText('Open editor', { exact: true }).click();
    await crossPage.locator('#sidebar').getByText(dirName, { exact: true }).waitFor();
    assert.equal(crossPage.url(), root + '/');
    console.log('Cross-site automatic sign-in OK');
    await crossContext.close();

    const context = await browser.newContext();
    const page = await context.newPage();
    await page.goto(root + '/');
    assert(await page.locator('input[name="token"]').isVisible());
    await page.locator('input[name="token"]').fill(url);
    const login = page.waitForResponse(response => response.url() === root + '/login' && response.request().method() === 'POST');
    await page.getByRole('button', { name: 'Войти / Sign in' }).click();
    assert.equal((await login).status(), 303);
    await page.locator('#sidebar').getByText(dirName, { exact: true }).waitFor();
    console.log('Manual sign-in OK');
    await context.close();
  } finally {
    if (browser) await browser.close();
    fs.rmSync(folder, { recursive: true, force: true });
  }
}
main().catch(error => { console.error(error); process.exitCode = 1; });
