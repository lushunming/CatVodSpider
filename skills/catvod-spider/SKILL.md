---
name: catvod-spider
description: 在本项目（CatVodSpider，Java 11 / Kotlin，无 Android 依赖）中分析目标影视或网盘站点，并编写、注册、测试一个 CatVod Spider。适用于新增 csp_ 爬虫、修复失效爬虫、分析站点接口（HTML/Jsoup、JSON API、网盘分享、AppYsV2 配置）、编写 JUnit 测试与更新 config.json。
metadata:
  short-description: 分析站点并编写 CatVod Spider
---

# CatVod Spider 分析与编写

## 适用范围

当用户要求“新增/适配某个站点”“分析某网站并写 spider”“修复某个爬虫”“把这个接口接进 CatVodSpider”时使用本 skill。

开始前先读：
- `references/contract.md`：Spider 生命周期、返回值 JSON 结构、可用工具类、配置字段。
- `references/templates.md`：HTML 站点、JSON API、网盘类、测试类的最小可运行模板。
- `references/anti-debug.md`：JS 渲染站点的 Playwright 抓包分析、常见反 F12 / 反调试手段的定位与应对、接口加密签名定位。

## 项目硬约束（先核对，避免返工）

1. **JDK 11，无 Android 依赖**：不得引入 `android.*`、`androidx.*`。原 CatVod 的 `TextUtils.join(delimiter, list)` 已替换为 `StringUtils.join(list, delimiter)`（分隔符在最后）；`init(Context)` 已移除，统一用 `init(String extend)`。
2. **包名与类名**：爬虫放在 `src/main/java/com/github/catvod/spider/`，包名 `com.github.catvod.spider`；类名 `Xxx` 对应配置里的 `"api": "csp_Xxx"`（`csp_` 前缀由框架拼接，类名本身不带 `csp_`）。Java/Kotlin 均可，新爬虫优先 Java。
3. **继承 `com.github.catvod.crawler.Spider`**，按需重写 `init(String extend)`、`homeContent`、`categoryContent`、`detailContent`、`searchContent`、`playerContent`，返回 **JSON 字符串**（用 `Result`/`Vod`/`Class`/`Filter` 组装，不要手拼字符串）。
4. **只改必要文件**：新增 `spider/Xxx.java`、`src/test/java/XxxTest.java`、在 `json/config.json` 的 `sites` 中注册（如需同时维护 `json/config1.json`/`configAll.json` 先与用户确认）。
5. **构建产物**：`./gradlew jar` 生成 `jar/spider.jar`；`json/config.json` 顶部的 `"spider": "../jar/spider.jar;md5;..."` 需同步为新的 jar MD5（构建脚本若已自动写入则以实际为准）。

## 工作流程

### 第 1 步：分析目标站点（先证据，后代码）

用 `web_search` 或直接抓取（`curl`/PowerShell/浏览器）确认：
- 站点是否可访问、是否需要代理/UA/Referer/Cookie、是否有反爬（Cloudflare、签名、加密参数）。
- 首页分类与分页 URL 规律（如 `/vodshow/1--------2---.html`、`?page=2`、`/type/xx/page/2`）。
- 列表页数据结构：HTML 选择器（`Jsoup`）还是 JSON 接口（Gson/`org.json`）。
- 详情页：`vod_id` 用什么（URL、slug、数字 id、`key/path`），播放线路与剧集如何解析（`vod_play_from` / `vod_play_url`）。
- 搜索接口：`?wd=`/`?s=`/POST 表单/JSON；是否支持分页。
- 播放地址：直链 m3u8/mp4、需要 `parse` 的网页、还是网盘分享链接（夸克/UC/阿里/天翼/百度/123 等，参考 `Cloud`、`Ali`、`Quark`、`UC`、`TianYi`、`BaiduDrive`、`Pan123`）。
- 页面是否依赖 JS 渲染、是否屏蔽 F12/右键、是否有 `debugger` 死循环或 devtools 检测、请求是否带签名/加密参数：遇到这些情况先读 `references/anti-debug.md`，用 Playwright（仅开发期分析工具，不加入运行时依赖）抓包定位真实接口，再回到 Java 实现。

> 分析结论先落成一段简短记录（接口 URL、参数、选择器/字段映射），再动手写代码。不要在未验证接口的情况下堆代码。
>
> 合规底线：仅分析有权访问的公开页面，遵守站点条款/robots，不绕过付费/DRM/登录鉴权，不提供验证码破解；遇强风控优先改用公开接口或放弃该源。

### 第 2 步：选择实现模板

| 站点形态 | 参考实现 | 模板 |
| --- | --- | --- |
| HTML 服务端渲染（影视站） | `Ddrk.java`、`Xb6v.java`、`Dida.java` | `references/templates.md` 模板 A |
| JSON API / 加密接口 | `AppYsV2.java`、`AList.java` | 模板 B |
| 网盘分享/转存 | `Cloud.java` + `Ali.java`/`Quark.java`/`UC.java`/`TianYi.java`/`BaiduDrive.kt`/`Pan123.kt` | 模板 C（先读 `Cloud` 的 `detailContent` 约定） |
| 配置驱动（ext 为 JSON） | `AList.java`（`ext` 含 `drive` 列表） | 在 `init(extend)` 中用 `Json.parse(extend)` 读取 |
| 搜索聚合 | `PanSou.java`、`TgSearchQuark.java` | 模板 B 的搜索部分 |
| JS 渲染 / 反 F12 / 接口加密 | 先用 Playwright 抓包定位，再按实际接口归入模板 A/B | 见 `references/anti-debug.md` |

### 第 3 步：编写爬虫

- `init(String extend)`：解析 `ext`（可能是 JSON 字符串、URL 列表或空），做站点 URL、UA/Header、Cookie 的初始化；不要在此做耗时网络请求，除非站点域名需要动态发现（参考 `Ddrk`）。
- `homeContent(boolean filter)`：返回 `class`（分类）与可选 `filters`（筛选）；`filter=true` 时带上 `filters`。
- `categoryContent(tid, pg, filter, extend)`：返回 `list`、`page`、`pagecount`、`limit`、`total`；`extend` 是筛选参数 map，做 URL 拼接时注意 URLEncoder。
- `detailContent(List<String> ids)`：返回 `list` 中单条 `Vod`，必须带 `vod_play_from` 与 `vod_play_url`；多线路用 `$$$` 分隔，线路内剧集用 `#`，每集 `名称$URL`。
- `searchContent(key, quick)`（以及需要分页时重写 `searchContent(key, quick, pg)`）：返回 `list`；`quick=true` 时只返回少量结果或直接返回首页数据也可接受。
- `playerContent(flag, id, vipFlags)`：直链直接返回 `{"parse":0,"playUrl":"","url":"...","header":...}`；需要解析页时返回 `parse:1` 与 `url`；需要代理/解密时用 `ProxyVideo`/`proxyLocal`。
- 网络请求统一走 `com.github.catvod.net.OkHttp`（`OkHttp.string(url, headers)`、`OkHttp.post`、`newCall` 等），不要自己 new OkHttpClient；需要自定义客户端时重写 `client()`。
- 日志用 `SpiderDebug.log(...)`，异常要捕获并返回合法空结果（`Result.string(Collections.emptyList())` 等），避免整个爬虫崩溃。
- 编码处理：非 UTF-8 页面用 `new String(bytes, charset)` 或 `Jsoup.parse(new ByteArrayInputStream(bytes), charset, baseUri)`；URL 参数用 `URLEncoder.encode(x, StandardCharsets.UTF_8)`。
- 图片/相对链接用 `Util.fixUrl(base, src)` 或 `new URL(base, src)` 补全；过滤广告/无效条目。
- 去重：同一 `vod_id` 只保留一条；`vod_remarks` 放更新集数/状态。

### 第 4 步：注册配置

在 `json/config.json` 的 `sites` 数组追加（字段与现有条目保持一致）：

```json
{
  "key": "Xxx",
  "name": "站点名称",
  "type": 3,
  "api": "csp_Xxx",
  "searchable": 1,
  "changeable": 1,
  "ext": { "site": "https://example.com/" }
}
```

- `searchable`：是否支持搜索；`changeable`：是否允许用户改配置；`ext` 按爬虫 `init(extend)` 实际需要填写。
- 如果 `ext` 是字符串/数组，按现有站点（如 `Wogg`、`SeedHub`）的写法保持一致。
- 不要把测试用的临时域名写进正式配置。

### 第 5 步：编写并运行测试

在 `src/test/java/` 新建 `XxxTest.java`（默认包，JUnit 5），参考 `references/templates.md` 模板 D：
- 覆盖 `homeContent`、`categoryContent`、`detailContent`、`searchContent`、`playerContent`（至少各一个用例）。
- 用 `common.AssertUtil.assertResult(json)` 校验返回结构非空且合法。
- 运行：`./gradlew test --tests XxxTest`（Windows 用 `gradlew.bat test --tests XxxTest`）。
- 测试依赖真实站点，网络失败时先确认站点可达/是否需要代理，不要把网络错误当成爬虫逻辑通过；必要时用固定样例 HTML/JSON 做离线解析单测（把样例放 `src/test/resources/`）。
- 最后执行 `./gradlew jar`（或项目既有构建命令）确认编译通过，并核对 `jar/spider.jar` 已更新。

### 第 6 步：交付前自检

- [ ] 无 `android.*`/`androidx.*` 引用；`TextUtils` 未出现；`init(Context)` 未使用。
- [ ] 类名、包名、`csp_Xxx` 与 `config.json` 一致。
- [ ] 五个核心方法均返回合法 JSON，空结果不会抛异常。
- [ ] `vod_play_from` / `vod_play_url` 的 `$$$`、`#`、`$` 分隔正确，且线路数量一致。
- [ ] 分页 `page`/`pagecount`/`limit`/`total` 类型正确（数字而非字符串）。
- [ ] 搜索关键词已 URL 编码；Header 含必要 UA/Referer。
- [ ] 测试通过、`gradlew jar` 成功、`json/config.json` 已注册。
- [ ] 没有把调试输出、硬编码 Cookie/Token 留在代码中。
- [ ] 未把 Playwright/Chromium 或反调试绕过脚本引入 `spider.jar` 运行时依赖；分析脚本与 Cookie/Token 未提交仓库。

## 常见问题

- **返回空列表**：先用 `OkHttp.string` 打印原始响应，确认是 HTML 结构变化、接口加密、还是被 403/验证码拦截。
- **搜索 404/无结果**：确认搜索路径、参数名（`wd`/`s`/`keyword`）、是否 POST、是否需要 `Referer`。
- **播放地址 403**：给 `playerContent` 的 `header` 带上 `User-Agent`/`Referer`，或改用 `ProxyVideo` 代理。
- **网盘链接**：不要重复实现转存逻辑，复用 `Cloud` 与 `api/` 下的 Handler；`detailContent` 的 `vod_play_url` 使用分享链接格式，由 `Cloud` 统一解析。
- **F12/右键被禁用、`debugger` 死循环、devtools 检测**：不要硬啃混淆后的整页 JS，改用 Playwright 抓包拿接口/响应（CDP `Debugger.setSkipAllPauses`、`page.add_init_script`、`page.route` 等），详见 `references/anti-debug.md`。
- **接口带 sign/token/加密**：先对比多次请求确认变化字段，hook `XHR`/`fetch`/`JSON.stringify` 拿调用栈，格式化 JS 定位算法，用同输入比对验证后再移植 Java。
- **Kotlin 爬虫**：可直接在 `spider/` 下写 `.kt`，同样继承 `Spider`；注意 Kotlin 类与 `csp_Xxx` 的类名一致。
