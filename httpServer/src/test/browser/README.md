# Browser smoke test

Run this against a local **disposable test project** served by `HttpServer` with
the HTML templates in `src/main/assets/web` overlaid onto the extracted `http.zip` assets.
Extract `web/ace-extra-modes.zip` into `src-min-noconflict/` and copy
`web/mode-smali.js` there as well, just as `HttpServiceManager` does. Copy
`web/touch-scroll.js` to the web root alongside the HTML files.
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
phone touch navigation and inertial touch swipes (including cancellation and editing), soft wrapping at different widths and font sizes without changing saved line breaks,
the Back button and returning to parent folders, preservation of
unsaved edits while browsing folders, script-independent links, blocked fragment
requests, font controls and persistence, actual syntax tokens for multiple file types,
navigation with the editor library blocked, timed-out folder loads, retries, bounded file loading, errors with unsaved edits, editing and saving. The private URL grants access to the project: use
a test token and do not share it. This tests mobile viewport/touch emulation and desktop Chromium,
not an Android device or Firefox.
