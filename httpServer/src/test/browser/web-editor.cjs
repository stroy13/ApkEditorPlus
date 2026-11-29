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
      await activate(tree.getByText(dirName, { exact: true }));
      await activate(tree.getByText('empty-folder', { exact: true }));
      await tree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
      assert(!page.frames().some(frame => frame.url().includes('/readFile?')));
      await activate(tree.getByText('Назад / Up', { exact: true }));
      await activate(tree.getByText(fileName, { exact: true }));
      await page.locator('.ace_content').waitFor();
      await page.locator('#file-status').getByText(relativePath, { exact: true }).waitFor();
      assert(!page.frames().some(frame => frame.url().includes('/readFile?')));
      const text = '.class public Lexample/Test;\n# сохранено ' + (mobile ? 'mobile' : 'desktop') + '\n';
      await page.evaluate(value => webEditor.session.setValue(value), text);
      if (mobile) {
        await activate(page.getByRole('button', { name: 'Файлы / Files' }));
        await activate(tree.getByText('Назад / Up', { exact: true }));
        await tree.getByText(dirName, { exact: true }).waitFor();
        await activate(page.getByRole('button', { name: 'Редактор / Editor' }));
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
