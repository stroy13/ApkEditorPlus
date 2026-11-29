# Browser smoke test

Run this against a local **disposable test project** served by `HttpServer` with
all files in `src/main/assets/web` overlaid onto the extracted `http.zip` assets.
The test creates, modifies and removes a temporary subdirectory of the project.
It requires Node.js, `playwright-core` and a compatible Chromium installation.
For example:

```sh
WEB_EDITOR_TEST_URL='http://127.0.0.1:8000/?token=…' \
WEB_EDITOR_TEST_PROJECT='/path/to/disposable/test/project' \
CHROMIUM_PATH='/path/to/chromium' \
node httpServer/src/test/browser/web-editor.cjs
```

The test covers direct and cross-site link opening, the fallback login form,
phone touch navigation, returning to parent folders, preservation of
unsaved edits while browsing folders, script-independent links, blocked fragment
requests, navigation with the editor library blocked, timed-out folder loads, retries, bounded file loading, errors with unsaved edits, editing and saving. The private URL grants access to the project: use
a test token and do not share it. This tests mobile viewport/touch emulation and desktop Chromium,
not an Android device or Firefox.
