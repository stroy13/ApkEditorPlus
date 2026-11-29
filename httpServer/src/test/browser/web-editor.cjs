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
      const tree = page.frameLocator('#sidebar');
      const activate = locator => mobile ? locator.tap() : locator.click();
      await activate(tree.getByText(dirName, { exact: true }));
      await activate(tree.getByText('empty-folder', { exact: true }));
      await page.waitForTimeout(250);
      await activate(tree.getByText('empty-folder', { exact: true }));
      assert(!page.frames().some(frame => frame.url().includes('/readFile?')));
      await activate(tree.getByText(fileName, { exact: true }));
      const editor = page.frameLocator('#content');
      await editor.locator('.ace_content').waitFor();
      assert.equal(await editor.locator('#path').inputValue(), relativePath);
      const editorFrame = page.frames().find(frame => frame.url().includes('/readFile?'));
      const text = '.class public Lexample/Test;\n# сохранено ' + (mobile ? 'mobile' : 'desktop') + '\n';
      await editorFrame.evaluate(value => editor.session.setValue(value), text);
      const saving = page.waitForResponse(response => response.url() === root + '/saveFile' && response.request().method() === 'POST');
      await activate(editor.locator('#btn_save'));
      assert.equal((await saving).status(), 200);
      assert.equal(fs.readFileSync(fullPath, 'utf8'), text);
      if (mobile) await activate(page.getByRole('button', { name: 'Файлы / Files' }));
      await activate(tree.getByText(dirName, { exact: true }));
      assert.deepEqual(errors, []);
      console.log((mobile ? 'Mobile' : 'Desktop') + ': automatic sign-in, navigation, edit and save OK');
      await context.close();
    }
    const context = await browser.newContext();
    const page = await context.newPage();
    await page.goto(root + '/');
    assert(await page.locator('input[name="token"]').isVisible());
    await page.locator('input[name="token"]').fill(url);
    const login = page.waitForResponse(response => response.url() === root + '/login' && response.request().method() === 'POST');
    await page.getByRole('button', { name: 'Войти / Sign in' }).click();
    assert.equal((await login).status(), 303);
    await page.frameLocator('#sidebar').getByText(dirName, { exact: true }).waitFor();
    console.log('Manual sign-in OK');
    await context.close();
  } finally {
    if (browser) await browser.close();
    fs.rmSync(folder, { recursive: true, force: true });
  }
}
main().catch(error => { console.error(error); process.exitCode = 1; });
