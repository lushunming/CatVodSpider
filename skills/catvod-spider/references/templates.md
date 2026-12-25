# 代码模板

以下模板仅作骨架，实际选择器/接口以第 1 步分析结果为准。

## 模板 A：HTML 站点（Jsoup）

`src/main/java/com/github/catvod/spider/Xxx.java`

```java
package com.github.catvod.spider;

import com.github.catvod.bean.Class;
import com.github.catvod.bean.Result;
import com.github.catvod.bean.Vod;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Util;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Xxx extends Spider {

    private String siteUrl = "https://example.com/";

    @Override
    public void init(String extend) throws Exception {
        super.init(extend);
        if (extend != null && !extend.isEmpty()) {
            // 如 ext 为 JSON：Json.parse(extend).getAsJsonObject().get("site").getAsString()
            siteUrl = extend.trim();
        }
        if (!siteUrl.endsWith("/")) siteUrl += "/";
    }

    private Map<String, String> getHeaders(String url) {
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/117.0.0.0 Safari/537.36");
        headers.put("Referer", siteUrl);
        return headers;
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        try {
            Document doc = Jsoup.parse(OkHttp.string(siteUrl, getHeaders(siteUrl)));
            List<Class> classes = new ArrayList<>();
            for (Element a : doc.select("nav a[href*=type], .nav a[href*=type]")) {
                String id = a.attr("href");
                String name = a.text().trim();
                if (!name.isEmpty()) classes.add(new Class(id, name));
            }
            return Result.string(classes, new ArrayList<>());
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.string(new ArrayList<Class>(), new ArrayList<Vod>());
        }
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
        try {
            String url = tid + (tid.contains("?") ? "&" : "?") + "page=" + pg;
            Document doc = Jsoup.parse(OkHttp.string(url, getHeaders(url)));
            List<Vod> list = new ArrayList<>();
            for (Element item : doc.select(".module-item, .vod-item")) {
                Element link = item.selectFirst("a");
                if (link == null) continue;
                String href = Util.fixUrl(siteUrl, link.attr("href"));
                Vod vod = new Vod();
                vod.setVodId(href);
                vod.setVodName(link.attr("title").isEmpty() ? link.text().trim() : link.attr("title"));
                Element pic = item.selectFirst("img");
                if (pic != null) vod.setVodPic(Util.fixUrl(siteUrl, pic.attr("data-src").isEmpty() ? pic.attr("src") : pic.attr("data-src")));
                Element remark = item.selectFirst(".module-item-note, .pic-text");
                if (remark != null) vod.setVodRemarks(remark.text().trim());
                list.add(vod);
            }
            return Result.string(list);
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.string(new ArrayList<Vod>());
        }
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        try {
            String id = ids.get(0);
            String url = id.startsWith("http") ? id : siteUrl + id;
            Document doc = Jsoup.parse(OkHttp.string(url, getHeaders(url)));
            Vod vod = new Vod();
            vod.setVodId(id);
            vod.setVodName(doc.title());
            vod.setVodPic(doc.select("meta[property=og:image]").attr("content"));
            vod.setVodContent(doc.select(".desc, .content").text());

            List<String> froms = new ArrayList<>();
            List<String> urls = new ArrayList<>();
            for (Element source : doc.select(".play-source")) {
                String flag = source.select("h3, .title").text().trim();
                List<String> episodes = new ArrayList<>();
                for (Element a : source.select(".play-list a, ul a")) {
                    episodes.add(a.text().trim() + "$" + Util.fixUrl(siteUrl, a.attr("href")));
                }
                if (episodes.isEmpty()) continue;
                froms.add(flag);
                urls.add(String.join("#", episodes));
            }
            vod.setVodPlayFrom(String.join("$$$", froms));
            vod.setVodPlayUrl(String.join("$$$", urls));
            return Result.string(List.of(vod));
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.string(new ArrayList<Vod>());
        }
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        try {
            String url = siteUrl + "search.html?wd=" + URLEncoder.encode(key, StandardCharsets.UTF_8);
            Document doc = Jsoup.parse(OkHttp.string(url, getHeaders(url)));
            List<Vod> list = new ArrayList<>();
            for (Element item : doc.select(".search-item, .module-search-item")) {
                Element link = item.selectFirst("a[href]");
                if (link == null) continue;
                Vod vod = new Vod();
                vod.setVodId(Util.fixUrl(siteUrl, link.attr("href")));
                vod.setVodName(link.text().trim());
                list.add(vod);
            }
            return Result.string(list);
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.string(new ArrayList<Vod>());
        }
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        // 若 id 是详情页/播放页地址而非直链，可先请求解析
        return Result.get().url(id).string();
    }
}
```

> `Result.get().url(...)` / `vod(...)` 等链式 API 以 `Result.java` 实际方法为准；没有对应方法时用 `Vod` 或直接构造 JSON 对象。

## 模板 B：JSON API 站点

```java
@Override
public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
    try {
        String url = siteUrl + "/api/list?type=" + tid + "&page=" + pg;
        JsonObject obj = Json.parse(OkHttp.string(url, getHeaders(url))).getAsJsonObject();
        List<Vod> list = new ArrayList<>();
        for (JsonElement el : obj.getAsJsonArray("data")) {
            JsonObject item = el.getAsJsonObject();
            Vod vod = new Vod();
            vod.setVodId(item.get("id").getAsString());
            vod.setVodName(item.get("name").getAsString());
            if (item.has("pic")) vod.setVodPic(item.get("pic").getAsString());
            if (item.has("remarks")) vod.setVodRemarks(item.get("remarks").getAsString());
            list.add(vod);
        }
        return Result.string(list);
    } catch (Exception e) {
        SpiderDebug.log(e);
        return Result.string(new ArrayList<Vod>());
    }
}
```

- POST 接口：`OkHttp.post(url, jsonBody, headers)` 返回 `OkResult`，用 `getBody()` 取响应；表单：用 `okhttp3.FormBody` + `OkHttp.newCall(new Request.Builder()...)`。
- 接口带签名/加密时，先在浏览器/抓包中确认参数生成规则，再在 Java 中复现；不要把无法验证的签名逻辑当成已完成。

## 模板 C：网盘类

- 继承 `Cloud`（或 `Ali`/`Quark`/`UC` 等已有基类），先阅读 `Cloud.java` 的 `detailContent` 与 `init` 约定。
- 通常只需实现 `homeContent`/`categoryContent`/`searchContent`，把分享链接放入 `vod_play_from`/`vod_play_url`（格式 `名称$链接`，多线路 `$$$`），转存与播放解析交给 `Cloud`。
- 参考：`Wogg.java`、`Quark.java`、`Pan123.java`、`TianYi.java`、`BaiduPan.kt`。

## 模板 D：测试类

`src/test/java/XxxTest.java`

```java
import com.github.catvod.spider.Xxx;
import common.AssertUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class XxxTest {

    private static Xxx spider;

    @BeforeAll
    public static void init() throws Exception {
        spider = new Xxx();
        spider.init("{\"site\":\"https://example.com/\"}");
    }

    @Test
    public void homeTest() throws Exception {
        String s = spider.homeContent(true);
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s); // AssertUtil 是 Kotlin object，Java 侧需通过 INSTANCE 调用
    }

    @Test
    public void cateTest() throws Exception {
        String s = spider.categoryContent("1", "1", false, new java.util.HashMap<>());
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s); // AssertUtil 是 Kotlin object，Java 侧需通过 INSTANCE 调用
    }

    @Test
    public void detailTest() throws Exception {
        String s = spider.detailContent(java.util.List.of("替换为真实 vod_id"));
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s); // AssertUtil 是 Kotlin object，Java 侧需通过 INSTANCE 调用
    }

    @Test
    public void searchTest() throws Exception {
        String s = spider.searchContent("测试", false);
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s); // AssertUtil 是 Kotlin object，Java 侧需通过 INSTANCE 调用
    }

    @Test
    public void playTest() throws Exception {
        String s = spider.playerContent("线路A", "替换为真实播放地址", java.util.Collections.emptyList());
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s); // AssertUtil 是 Kotlin object，Java 侧需通过 INSTANCE 调用
    }
}
```

- 运行：`gradlew.bat test --tests XxxTest`（Linux/macOS：`./gradlew test --tests XxxTest`）。
- `common.AssertUtil` 是 Kotlin `object`，Java 测试中必须写 `AssertUtil.INSTANCE.assertResult(s)`。
- 也可以实现 `common.TestInterface<Xxx>`（见 `DdrkTest.kt`），但需实现全部抽象方法。
- 网络不稳定时，为解析逻辑增加离线样例测试：把响应 HTML/JSON 放 `src/test/resources/`，在测试中读取并验证解析结果。
