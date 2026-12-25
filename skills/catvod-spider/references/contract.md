# Spider 契约与项目参考

## 1. 基类 `com.github.catvod.crawler.Spider`

```java
public class Spider {
    public void init() throws Exception;
    public void init(String extend) throws Exception; // 默认调用 init()
    public String homeContent(boolean filter) throws Exception;
    public String homeVideoContent() throws Exception;
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception;
    public String detailContent(List<String> ids) throws Exception;
    public String searchContent(String key, boolean quick) throws Exception;
    public String searchContent(String key, boolean quick, String pg) throws Exception;
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception;
    public boolean manualVideoCheck() throws Exception;
    public boolean isVideoFormat(String url) throws Exception;
    public Object[] proxyLocal(Map<String, String> params) throws Exception;
    public void destroy();
    public static Dns safeDns();
    public OkHttpClient client();
}
```

所有 `*Content` 方法返回 **JSON 字符串**，由 `Result` 序列化生成（`Result.string(...)`）。

## 2. 返回 JSON 结构（由 `com.github.catvod.bean.Result` / `Vod` / `Class` / `Filter` 生成）

### 首页 `homeContent`
```json
{
  "class": [
    {"type_id": "1", "type_name": "电影"},
    {"type_id": "2", "type_name": "剧集"}
  ],
  "filters": {
    "1": [
      {"key": "area", "name": "地区", "value": [{"n": "全部", "v": ""}, {"n": "大陆", "v": "大陆"}]}
    ]
  },
  "list": []
}
```
- `class` 必填；`filters` 仅 `filter=true` 时需要，key 为 `type_id`。
- 可用 `Class.parseFromFormatStr("电影=1&剧集=2")` 快速生成分类。

### 分类/搜索 `categoryContent` / `searchContent`
```json
{
  "page": 1,
  "pagecount": 10,
  "limit": 20,
  "total": 200,
  "list": [
    {
      "vod_id": "123",
      "vod_name": "片名",
      "vod_pic": "https://...",
      "vod_remarks": "更新至01集",
      "type_name": "电影"
    }
  ]
}
```
- `page`、`pagecount`、`limit`、`total` 用整数；搜索可只返回 `list`（`Result.string(List<Vod>)`）。
- 列表项至少 `vod_id`、`vod_name`；`vod_pic`、`vod_remarks` 尽量提供。

### 详情 `detailContent`
```json
{
  "list": [
    {
      "vod_id": "123",
      "vod_name": "片名",
      "vod_pic": "https://...",
      "type_name": "电影",
      "vod_year": "2024",
      "vod_area": "大陆",
      "vod_actor": "...",
      "vod_director": "...",
      "vod_remarks": "...",
      "vod_content": "简介",
      "vod_play_from": "线路A$$$线路B",
      "vod_play_url": "第1集$https://a/1.m3u8#第2集$https://a/2.m3u8$$$第1集$https://b/1.m3u8"
    }
  ]
}
```
- `vod_play_from` 线路间用 `$$$` 分隔；`vod_play_url` 同样用 `$$$` 对应线路，线路内剧集用 `#`，每集 `名称$地址`。
- 网盘类站点：`vod_play_from` 常用 `夸克$$$UC$$$阿里` 等，`vod_play_url` 填分享链接，由 `Cloud` 统一转存解析。

### 播放 `playerContent`
```json
{"parse": 0, "playUrl": "", "url": "https://.../index.m3u8", "header": {"User-Agent": "..."}}
```
- `parse: 0` 直链播放；`parse: 1` 需要解析 `url` 页面（`playUrl` 可指定解析器）。
- 需要带 Cookie/Referer 时放 `header`；需要代理/解密时配合 `ProxyVideo`、`proxyLocal`。

## 3. 常用工具

| 工具 | 说明 |
| --- | --- |
| `com.github.catvod.net.OkHttp` | `OkHttp.string(url)`、`OkHttp.string(url, headers)` 返回字符串；`OkHttp.post(url, json, headers)`、`OkHttp.get(url, params, headers)` 返回 `OkResult`（用 `getCode()`/`getBody()`）；`OkHttp.newCall(...)`、`OkHttp.getLocation(...)` |
| `com.github.catvod.crawler.SpiderDebug` | `SpiderDebug.log(String)`、`SpiderDebug.log(Throwable)` |
| `com.github.catvod.utils.Json` | `Json.parse(str)` 返回 Gson `JsonElement`；`Json.toJson(obj)` |
| `com.github.catvod.utils.Util` | `Util.fixUrl(base, src)`、`Util.MD5`、`Util.base64Decode`、`Util.proxyImage`、正则 `patternAli`/`patternQuark`/`patternUC` 等 |
| `com.github.catvod.utils.ProxyVideo` | 播放地址代理（解决 403/跨域/解密） |
| `com.github.catvod.spider.Cloud` | 网盘类基类，统一处理分享链接解析与播放线路 |
| `org.jsoup.Jsoup` | HTML 解析：`Jsoup.parse(html)`、`doc.select(...)`、`Element.text()/attr()/html()` |
| `com.google.gson` / `org.json` | JSON 解析（Gson、JSONObject/JSONArray 均可用） |
| `org.apache.commons.lang3.StringUtils` | 字符串工具（替代原 `TextUtils`） |

## 4. 项目约定与差异（来自 README）

- 基于 Java JDK 11，Kotlin JVM 插件同时可用；**不能包含 Android 相关包**（已移除）。
- `TextUtils.join(delimiter, list)` 已替换为 `StringUtils.join(list, delimiter)`，注意分隔符在最后。
- `init(Context)` 参数已去除，改为 `init(String extend)`。
- 配置位于 `json/config.json`（另有 `config1.json`、`configAll.json`）。
- 测试位于 `src/test/java/`，默认包，JUnit 5；公共断言 `common.AssertUtil.assertResult(json)`，接口 `common.TestInterface<T>`。
- 构建：Gradle（`gradlew` / `gradlew.bat`）；产物 `jar/spider.jar`，配置中记录 `md5`。
- 参考实现：HTML 类 `Ddrk.java`、`Dida.java`、`Xb6v.java`；JSON/配置类 `AList.java`、`AppYsV2.java`；网盘类 `Cloud.java`、`Ali.java`、`Quark.java`、`UC.java`、`TianYi.java`、`Pan123.java`、`BaiduPan.kt`。

## 5. `config.json` 站点条目字段

| 字段 | 含义 |
| --- | --- |
| `key` | 站点唯一标识 |
| `name` | 显示名称 |
| `type` | `3` 表示 Spider 类型 |
| `api` | `csp_` + 爬虫类名 |
| `searchable` | 是否可搜索（0/1） |
| `changeable` | 是否允许修改配置（0/1） |
| `ext` | 传给 `init(String extend)` 的扩展配置（字符串、数组或对象） |

顶层 `"spider": "../jar/spider.jar;md5;<hash>"` 需要与构建产物一致。
