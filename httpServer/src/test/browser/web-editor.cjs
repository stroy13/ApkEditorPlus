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
      const editor = page.frameLocator('#content');
      await editor.locator('.ace_content').waitFor();
      assert.equal(await editor.locator('#path').inputValue(), relativePath);
      const editorFrame = page.frames().find(frame => frame.url().includes('/readFile?'));
      const text = '.class public Lexample/Test;\n# сохранено ' + (mobile ? 'mobile' : 'desktop') + '\n';
      await editorFrame.evaluate(value => editor.session.setValue(value), text);
      if (mobile) {
        await activate(page.getByRole('button', { name: 'Файлы / Files' }));
        await activate(tree.getByText('Назад / Up', { exact: true }));
        await tree.getByText(dirName, { exact: true }).waitFor();
        await activate(page.getByRole('button', { name: 'Редактор / Editor' }));
        assert.equal(await editorFrame.evaluate(() => editor.session.getValue()), text);
      }
      const saving = page.waitForResponse(response => response.url() === root + '/saveFile' && response.request().method() === 'POST');
      await activate(editor.locator('#btn_save'));
      assert.equal((await saving).status(), 200);
      assert.equal(fs.readFileSync(fullPath, 'utf8'), text);
      if (mobile) {
        await activate(page.getByRole('button', { name: 'Файлы / Files' }));
        await activate(tree.getByText(dirName, { exact: true }));
      }
      await activate(tree.getByText('Назад / Up', { exact: true }));
      await tree.getByText(dirName, { exact: true }).waitFor();
      assert.deepEqual(errors, []);
      console.log((mobile ? 'Mobile' : 'Desktop') + ': automatic sign-in, navigation, edit and save OK');
      await context.close();
    }
    // If fragment fetch fails, native top-level links still show the folder
    // rather than leaving a blank frame.
    const fallback = await browser.newContext();
    const fallbackPage = await fallback.newPage();
    await fallbackPage.route('**/filetree.htm*', route => route.abort());
    await fallbackPage.goto(url);
    const fallbackTree = fallbackPage.locator('#sidebar');
    await fallbackTree.getByText(dirName, { exact: true }).click();
    await fallbackTree.getByText('empty-folder', { exact: true }).waitFor();
    assert(fallbackPage.url().includes('?node='));
    await fallbackTree.getByText('empty-folder', { exact: true }).click();
    await fallbackTree.getByText('Папка пуста / Empty folder', { exact: true }).waitFor();
    await fallbackTree.getByText('Назад / Up', { exact: true }).click();
    await fallbackTree.getByText(fileName, { exact: true }).waitFor();
    assert(await fallbackTree.locator('nav').isVisible());
    console.log('Folder navigation with blocked fragment requests OK');
    await fallback.close();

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
    await noJsPage.waitForFunction(() => {
      const frame = document.getElementById('content');
      return frame.contentWindow.location.pathname === '/readFile';
    });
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
