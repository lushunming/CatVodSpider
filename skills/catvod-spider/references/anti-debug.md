# Playwright 动态分析与反调试（反 F12）参考

## 0. 使用边界

- 仅用于分析**你有权访问**的公开页面，目的是定位接口、编写只读爬虫；遵守站点条款、robots 与当地法律。
- 不用于绕过付费墙、DRM、登录鉴权、验证码，不进行高频或批量抓取。
- 优先级：**公开 API / RSS / 移动端接口 > Playwright 抓包定位接口 > 解析渲染后 HTML**。若接口能直接用 `OkHttp` 请求，不要为了“绕过”而绕过。
- Playwright 只作为**开发期分析工具**，不要把 Playwright / Chromium 加入 `build.gradle.kts` 运行时依赖，也不要嵌入 `spider.jar`；爬虫运行时仍用 `OkHttp` 直接请求接口。

## 1. 安装

Python（推荐，脚本简单）：

```bash
pip install playwright
playwright install chromium
```

Node：

```bash
npm i -D playwright
npx playwright install chromium
```

## 2. 基础抓包：定位列表 / 详情 / 播放接口

```python
from playwright.sync_api import sync_playwright

with sync_playwright() as p:
    browser = p.chromium.launch(
        headless=True,
        args=["--disable-blink-features=AutomationControlled"],
        ignore_default_args=["--enable-automation"],
    )
    ctx = browser.new_context(
        user_agent="Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/117.0.0.0 Safari/537.36",
        locale="zh-CN",
        viewport={"width": 1440, "height": 900},
    )
    page = ctx.new_page()

    def on_request(req):
        if any(k in req.url for k in ("/api/", "search", "detail", "play", "list")):
            print("REQ", req.method, req.url, req.headers, req.post_data)

    def on_response(res):
        if res.request.resource_type in ("xhr", "fetch"):
            print("RES", res.status, res.url, res.headers)

    page.on("request", on_request)
    page.on("response", on_response)

    page.goto("https://example.com/", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(3000)

    # 交互触发搜索/播放，观察新请求
    page.fill("input[name=wd]", "测试")
    page.press("input[name=wd]", "Enter")
    page.wait_for_selector(".result-item", timeout=15000)

    print(page.content())            # 渲染后的 HTML
    print(ctx.cookies())             # Cookie
    print(page.evaluate("Object.keys(window).filter(k => k.startsWith('__'))"))
    ctx.storage_state(path="state.json")  # 仅本地分析用，勿提交仓库
    page.screenshot(path="debug.png", full_page=True)
    browser.close()
```

常用技巧：

- `page.route("**/*", handler)`：拦截/改写请求、mock 响应、导出 HAR。
- `page.evaluate("...")`：读取 `window.__INITIAL_STATE__` / `__NUXT__` / `__NEXT_DATA__` / `localStorage`，很多站点可直接取 JSON，无需解析 DOM。
- `page.on("response")` 抓取所有 `.js` 文件，保存后格式化分析。
- `context.request.get(url)`：复用浏览器 Cookie 验证接口是否可独立复现。
- 移动端接口：`browser.new_context(**p.devices["iPhone 13"])` 观察 H5 接口；播放页重点监听 `.m3u8` / `.mp4` 请求。
- 页面白屏/跳转时先截图，确认是否被风控页或 JS 挑战替换。

## 3. 常见反 F12 / 反调试手段与应对

> Playwright 通过程序控制页面，本身不受页面键盘/右键屏蔽影响；页面检测的核心是“是否打开了 devtools”或“是否处于自动化环境”。headless 模式下多数检测不会触发。以下 hook 仅用于分析期定位接口。

### 3.1 键盘、右键、复制屏蔽

- 现象：F12、Ctrl+Shift+I/J/C、Ctrl+U 无效；右键菜单/选择/复制被禁。
- 页面实现：`keydown` 监听 `keyCode 123/73/74/67`、`contextmenu` preventDefault、CSS `user-select:none`。
- 应对：直接用 Playwright 的 `page.on("request")`、`page.evaluate` 取数据，不依赖 UI；若需恢复页面交互，在页面脚本执行前注入：

```python
page.add_init_script("""
window.addEventListener('contextmenu', e => e.stopImmediatePropagation(), true);
window.addEventListener('keydown', e => {
  const k = (e.key || '').toUpperCase();
  if (k === 'F12' || (e.ctrlKey && e.shiftKey && ['I','J','C'].includes(k)) || (e.ctrlKey && k === 'U')) {
    e.stopImmediatePropagation();
  }
}, true);
""")
```

### 3.2 `debugger` 死循环 / 定时器陷阱

- 现象：打开开发者工具后卡在 `debugger`；代码含 `setInterval(() => { debugger; }, 100)`、`Function("debugger")()`、`eval("debugger")`。
- 定位：抓取全部 JS，搜索 `debugger`、`setInterval`、`Function(`、`eval(`；或 CDP 监听 `Debugger.paused` 打印调用栈。
- 分析应对（按优先级）：

```python
# 1) CDP 跳过所有断点暂停（最稳妥）
client = ctx.new_cdp_session(page)
client.send("Debugger.enable")
client.send("Debugger.setSkipAllPauses", {"skip": True})

# 2) 如必须执行页面 JS，可在页面脚本前去除字符串中的 debugger（谨慎，可能影响正常逻辑）
page.add_init_script("""
(() => {
  const rawEval = window.eval;
  window.eval = function (code) {
    return rawEval(typeof code === 'string' ? code.replace(/\\bdebugger\\b/g, '') : code);
  };
})();
""")
```

- 更推荐：用 `page.route` 直接读取接口响应，或直接解析 `window.__INITIAL_STATE__`，不执行可疑脚本。

### 3.3 devtools 检测（窗口尺寸 / console / 时间差）

- 现象：打开 devtools 后页面跳转、白屏、控制台提示“请关闭开发者工具”、无限 `debugger`。
- 常见实现：
  - `outerWidth - innerWidth > 160` / `outerHeight - innerHeight > 160`（停靠式 devtools）
  - `console.log` 打印带自定义 `toString`/getter 的对象，devtools 展开即触发
  - `console.profile` / `console.clear` / `console.table` 计时差
  - `const t = Date.now(); debugger; if (Date.now() - t > 100) ...`
  - `Error.stack`、`Function.prototype.toString` 自检、`window.__devtools__` / `firebug` 检测
- 分析应对：

```python
page.add_init_script("""
Object.defineProperty(window, 'outerWidth', { get: () => window.innerWidth });
Object.defineProperty(window, 'outerHeight', { get: () => window.innerHeight });
const noop = () => {};
['log','debug','info','warn','error','table','clear','profile','profileEnd','time','timeEnd']
  .forEach(k => { try { console[k] = noop; } catch (e) {} });
""")
```

- 优先用 headless + CDP `Debugger.setSkipAllPauses`，不要轻易全局改写 `Date.now` / `performance.now`（会破坏页面正常逻辑）。
- 也可用 `page.route` 把检测脚本替换为空脚本：先抓 JS 列表 → 定位检测脚本 URL → `route` 返回 `200` 空 body，再确认核心功能是否仍可用。

### 3.4 自动化环境特征

- 启动参数：`--disable-blink-features=AutomationControlled`、`ignore_default_args=["--enable-automation"]`。
- 注入脚本隐藏 `navigator.webdriver`，并按需补齐语言/平台：

```python
page.add_init_script("""
Object.defineProperty(navigator, 'webdriver', { get: () => undefined });
Object.defineProperty(navigator, 'languages', { get: () => ['zh-CN', 'zh'] });
""")
```

- 复用 `storage_state`、控制访问频率、使用真实 UA。
- 遇到验证码、滑块、JS 挑战、登录墙：停止绕过，改用公开接口或记录原因放弃该源（本 skill 不提供验证码破解）。

### 3.5 接口加密 / 签名定位

- 现象：请求带 `sign`、`token`、`nonce`、`t`、`encrypt`，或响应为密文。
- 定位步骤：
  1. `page.on("request")` 记录 URL、headers、postData；多次请求对比，确认哪些字段变化。
  2. 注入 hook 定位调用栈：

```python
page.add_init_script("""
(() => {
  const origOpen = XMLHttpRequest.prototype.open;
  const origSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function (m, u) { this.__u = u; return origOpen.apply(this, arguments); };
  XMLHttpRequest.prototype.send = function (body) {
    if (this.__u && /search|detail|play/.test(this.__u)) {
      console.log('[XHR]', this.__u, body, new Error().stack);
    }
    return origSend.apply(this, arguments);
  };
  const origFetch = window.fetch;
  window.fetch = function (input, init) {
    console.log('[FETCH]', typeof input === 'string' ? input : input.url, init && init.body, new Error().stack);
    return origFetch.apply(this, arguments);
  };
})();
""")
```

  3. 保存并格式化 JS（`npx js-beautify`），搜索 `sign`、`encrypt`、`CryptoJS`、`md5`、`sha1`、`btoa`、`atob`、`fromCharCode`、`WASM`。
  4. 若加密函数在全局作用域，可用 `page.evaluate` 直接调用并打印结果；记录输入输出用于比对。
  5. 先验证：Python/Node 侧用相同输入算出与浏览器一致的签名，再移植到 Java（`Util.MD5`、`com.github.catvod.utils.Crypto`、`MessageDigest`）。
  6. 若逻辑过于复杂（WASM/重度混淆/环境绑定），优先寻找其他公开入口或放弃该源，不要把整页浏览器塞进生产爬虫。

### 3.6 抓取 JS 与响应

```python
def on_response(res):
    if res.url.endswith(".js") or res.request.resource_type in ("xhr", "fetch"):
        try:
            body = res.text()
            name = res.url.split("/")[-1].split("?")[0] or "index"
            open(f"capture/{name}", "w", encoding="utf-8").write(body)
        except Exception as e:
            print("save fail", res.url, e)
```

- `page.evaluate("performance.getEntriesByType('resource').map(e => e.name)")` 可列出已加载的 JS/接口。
- 抓包结果只保存在本地临时目录，提交前清理。

## 4. 从 Playwright 结论回到 Java Spider

1. 把定位到的接口用 `OkHttp` 复现：URL、method、headers（`User-Agent`/`Referer`/`Cookie`/`Origin`）、query/body 字段、签名计算。
2. 先用 `context.request.get/post`（与浏览器同 Cookie）验证请求可独立复现，再写 Java。
3. Cookie 来源：`ctx.cookies()` / `storage_state.json`；**不要提交个人 Cookie**，改为 `init(extend)` 读取或通过配置注入。
4. 页面数据若在 `window.__INITIAL_STATE__` 等变量中，可尝试 `OkHttp.string` 抓 HTML 后用正则/JSON 解析，省去 Playwright。
5. 将 Playwright 分析脚本放独立目录（如 `tools/` 或本地临时目录），不要放进 `src/main`，不要改 `build.gradle.kts` 引入浏览器依赖。

## 5. 合规与交付

- 仅分析有权访问的站点，遵守 robots / ToS，控制请求频率，不采集隐私数据。
- 不提供验证码破解、不绕过登录/付费/DRM；遇到强风控时记录原因并放弃或改用公开接口。
- 提交前清理分析脚本、HAR、Cookie/Token、截图等临时产物；爬虫代码中不保留反调试绕过逻辑。

## 6. 自检清单

- [ ] 是否确认接口可直接用 `OkHttp` 复现，而不是依赖浏览器执行？
- [ ] 签名/加密参数是否用相同输入比对验证过？
- [ ] 是否避免了全局改写 `Date.now`/`performance.now` 等破坏页面逻辑的做法？
- [ ] 是否未把 Cookie/Token/分析脚本提交进仓库？
- [ ] 是否遵守站点条款，未绕过付费/DRM/验证码/登录？
- [ ] Playwright 仅用于开发分析，未加入 spider 运行时依赖？
