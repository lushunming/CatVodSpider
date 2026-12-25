package com.github.catvod.spider;

import com.github.catvod.bean.Class;
import com.github.catvod.bean.Result;
import com.github.catvod.bean.Vod;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Util;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 锅巴鱼影院 https://www.guobayu.com/
 * MacCMS 模板（baikelol），HTML 服务端渲染，播放页内嵌 player_aaaa 直链。
 */
public class Guobayu extends Spider {

    private static final String DEFAULT_SITE = "https://www.guobayu.com/";
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
    private static final Pattern TYPE_PATTERN = Pattern.compile("/vodtype/(\\d+)");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("(\\d+)");
    private static final Pattern PLAYER_PATTERN = Pattern.compile("player_aaaa\\s*=\\s*(\\{.*?\\})\\s*;?\\s*</script>", Pattern.DOTALL);

    private String siteUrl = DEFAULT_SITE;

    @Override
    public void init(String extend) throws Exception {
        super.init(extend);
        String ext = extend == null ? "" : extend.trim();
        if (ext.startsWith("{")) {
            try {
                JSONObject obj = new JSONObject(ext);
                if (obj.has("site")) {
                    Object site = obj.get("site");
                    if (site instanceof JSONArray && ((JSONArray) site).length() > 0) {
                        ext = ((JSONArray) site).getString(0);
                    } else {
                        ext = String.valueOf(site);
                    }
                }
            } catch (Exception e) {
                SpiderDebug.log(e);
            }
        }
        if (ext.startsWith("http://") || ext.startsWith("https://")) {
            siteUrl = ext.trim();
        }
        if (!siteUrl.endsWith("/")) siteUrl += "/";
    }

    private Map<String, String> getHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", UA);
        headers.put("Referer", siteUrl);
        headers.put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        headers.put("Accept-Language", "zh-CN,zh;q=0.9");
        return headers;
    }

    private String fixUrl(String url) {
        if (url == null) return "";
        url = url.trim();
        if (url.isEmpty()) return "";
        if (url.startsWith("http://") || url.startsWith("https://")) return url;
        if (url.startsWith("//")) return "https:" + url;
        String base = siteUrl.endsWith("/") ? siteUrl.substring(0, siteUrl.length() - 1) : siteUrl;
        if (url.startsWith("/")) return base + url;
        return base + "/" + url;
    }

    private int parseInt(String value, int defaultValue) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private int parsePageCount(Document doc) {
        Element tail = doc.selectFirst("ul.stui-page a[title=尾页]");
        if (tail != null) {
            Matcher matcher = Pattern.compile("-(\\d+)\\.html").matcher(tail.attr("href"));
            if (matcher.find()) return parseInt(matcher.group(1), 1);
        }
        Element num = doc.selectFirst("ul.stui-page span.num");
        if (num != null) {
            String text = num.text();
            int index = text.indexOf('/');
            if (index >= 0 && index + 1 < text.length()) {
                return parseInt(text.substring(index + 1), 1);
            }
        }
        return 1;
    }

    private List<Vod> parseList(Document doc) {
        Map<String, Vod> map = new LinkedHashMap<>();
        Elements items = doc.select("ul.stui-vodlist__bd li, ul.stui-vodlist.clearfix li, ul.stui-vodlist__media li");
        for (Element item : items) {
            Element link = item.selectFirst("a.stui-vodlist__thumb");
            if (link == null) link = item.selectFirst("a[href*=/seo/]");
            if (link == null) continue;
            String href = link.attr("href").trim();
            if (href.isEmpty() || !href.contains("/seo/")) continue;
            String id = fixUrl(href);

            String name = link.attr("title").trim();
            if (name.isEmpty()) {
                Element title = item.selectFirst("h4.title a, .detail h3.title a, .title a");
                if (title != null) name = title.text().trim();
            }
            if (name.isEmpty()) name = link.text().trim();

            String pic = link.attr("data-original").trim();
            if (pic.isEmpty()) pic = link.attr("data-src").trim();
            if (pic.isEmpty()) pic = link.attr("src").trim();

            Element remark = item.selectFirst(".pic-text");
            Vod vod = new Vod();
            vod.setVodId(id);
            vod.setVodName(name);
            vod.setVodPic(fixUrl(pic));
            if (remark != null) vod.setVodRemarks(remark.text().trim());
            map.putIfAbsent(id, vod);
        }
        return new ArrayList<>(map.values());
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        try {
            Document doc = Jsoup.parse(OkHttp.string(siteUrl, getHeaders()));
            List<Class> classes = new ArrayList<>();
            for (Element a : doc.select("ul.stui-header__menu li a[href*=vodtype]")) {
                String name = a.text().trim();
                Matcher matcher = TYPE_PATTERN.matcher(a.attr("href"));
                if (name.isEmpty() || !matcher.find()) continue;
                classes.add(new Class(matcher.group(1), name));
            }
            List<Vod> list = parseList(doc);
            return Result.string(classes, list);
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.string(new ArrayList<Class>(), new ArrayList<Vod>());
        }
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
        int page = Math.max(parseInt(pg, 1), 1);
        try {
            String type = tid == null ? "" : tid.trim();
            Matcher matcher = TYPE_PATTERN.matcher(type);
            if (matcher.find()) {
                type = matcher.group(1);
            } else {
                Matcher digits = DIGITS_PATTERN.matcher(type);
                if (digits.find()) type = digits.group(1);
            }
            String url = siteUrl + "vodtype/" + type + (page > 1 ? "-" + page : "") + ".html";
            Document doc = Jsoup.parse(OkHttp.string(url, getHeaders()));
            List<Vod> list = parseList(doc);
            int pageCount = parsePageCount(doc);
            int limit = list.isEmpty() ? 12 : list.size();
            return Result.get().vod(list).page(page, pageCount, limit, pageCount * limit).string();
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.get().vod(new ArrayList<Vod>()).page(page, 1, 12, 0).string();
        }
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        try {
            String id = ids.get(0);
            String url = fixUrl(id);
            Document doc = Jsoup.parse(OkHttp.string(url, getHeaders()));

            Map<String, String> fields = new HashMap<>();
            for (Element p : doc.select(".stui-content__detail p.data")) {
                String text = p.text();
                int index = text.indexOf('：');
                if (index <= 0) index = text.indexOf(':');
                if (index > 0) {
                    fields.putIfAbsent(text.substring(0, index).trim(), text.substring(index + 1).trim());
                }
            }

            Vod vod = new Vod();
            vod.setVodId(id);

            Element h1 = doc.selectFirst(".stui-content__detail h1.title, h1.title");
            String name = h1 == null ? "" : h1.ownText().trim();
            if (name.isEmpty() && h1 != null) name = h1.text().trim();
            vod.setVodName(name);

            String pic = metaContent(doc, "og:image");
            if (pic.isEmpty()) {
                Element img = doc.selectFirst(".stui-content__thumb img");
                if (img != null) pic = img.attr("data-original").isEmpty() ? img.attr("src") : img.attr("data-original");
            }
            vod.setVodPic(fixUrl(pic));

            String typeName = metaContent(doc, "og:video:class");
            if (typeName.isEmpty()) typeName = fields.getOrDefault("类型", "");
            vod.setTypeName(typeName);

            String area = metaContent(doc, "og:video:area");
            if (area.isEmpty()) area = fields.getOrDefault("地区", "");
            vod.setVodArea(area);

            String year = fields.getOrDefault("年份", "");
            if (year.isEmpty()) {
                String release = metaContent(doc, "og:video:release_date");
                if (release.length() >= 4) year = release.substring(0, 4);
            }
            vod.setVodYear(year);

            vod.setVodActor(fields.getOrDefault("主演", ""));
            vod.setVodDirector(fields.getOrDefault("导演", ""));

            String remarks = metaContent(doc, "og:video:update_new");
            if (remarks.isEmpty()) remarks = fields.getOrDefault("更新", "");
            vod.setVodRemarks(remarks);

            Element desc = doc.selectFirst(".stui-content__detail p.desc");
            String content = desc == null ? "" : desc.text().trim();
            content = content.replaceFirst("^简介[：:]\\s*", "").replaceFirst("\\s*详情$", "").trim();
            if (content.isEmpty()) content = metaContent(doc, "og:description");
            vod.setVodContent(content);

            List<String> tabs = new ArrayList<>();
            for (Element tab : doc.select(".playlist .nav-tabs li a, .stui-pannel .nav-tabs li a")) {
                String text = tab.text().trim();
                if (!text.isEmpty()) tabs.add(text);
            }
            Elements panes = doc.select(".playlist .tab-content .tab-pane");
            if (panes.isEmpty()) panes = doc.select("ul.stui-content__playlist");

            List<String> froms = new ArrayList<>();
            List<String> urls = new ArrayList<>();
            for (int i = 0; i < panes.size(); i++) {
                Element pane = panes.get(i);
                Elements links = pane.select("ul.stui-content__playlist li a");
                if (links.isEmpty() && "ul".equals(pane.tagName())) links = pane.select("li a");
                List<String> episodes = new ArrayList<>();
                for (Element a : links) {
                    String epName = a.text().trim();
                    String epUrl = a.attr("href").trim();
                    if (epName.isEmpty() || epUrl.isEmpty()) continue;
                    episodes.add(epName + "$" + fixUrl(epUrl));
                }
                if (episodes.isEmpty()) continue;
                String from = i < tabs.size() && !tabs.get(i).isEmpty() ? tabs.get(i) : "线路" + (i + 1);
                froms.add(from);
                urls.add(String.join("#", episodes));
            }
            vod.setVodPlayFrom(String.join("$$$", froms));
            vod.setVodPlayUrl(String.join("$$$", urls));
            return Result.string(vod);
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.string(new ArrayList<Vod>());
        }
    }

    private String metaContent(Document doc, String property) {
        Element meta = doc.selectFirst("meta[property=" + property + "]");
        return meta == null ? "" : meta.attr("content").trim();
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        return searchContent(key, quick, "1");
    }

    @Override
    public String searchContent(String key, boolean quick, String pg) throws Exception {
        int page = Math.max(parseInt(pg, 1), 1);
        try {
            String encoded = URLEncoder.encode(key == null ? "" : key, StandardCharsets.UTF_8).replace("+", "%20");
            String url = siteUrl + "vodsearch/" + encoded + "----------" + page + "---.html";
            Document doc = Jsoup.parse(OkHttp.string(url, getHeaders()));
            List<Vod> list = parseList(doc);
            int pageCount = parsePageCount(doc);
            int limit = list.isEmpty() ? 10 : list.size();
            return Result.get().vod(list).page(page, pageCount, limit, pageCount * limit).string();
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.get().vod(new ArrayList<Vod>()).page(page, 1, 10, 0).string();
        }
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        try {
            String url = fixUrl(id);
            String html = OkHttp.string(url, getHeaders());
            Matcher matcher = PLAYER_PATTERN.matcher(html);
            if (!matcher.find()) {
                return Result.get().url(url).header(getHeaders()).string();
            }
            JSONObject player = new JSONObject(matcher.group(1));
            String playUrl = player.optString("url", "");
            int encrypt = player.optInt("encrypt", 0);
            if (encrypt == 1) {
                playUrl = unescape(playUrl);
            } else if (encrypt == 2) {
                playUrl = unescape(Util.base64Decode(playUrl));
            }
            playUrl = fixUrl(playUrl);
            if (playUrl.isEmpty()) return Result.error("播放地址为空");
            Map<String, String> headers = getHeaders();
            headers.put("Referer", siteUrl);
            return Result.get().url(playUrl).header(headers).string();
        } catch (Exception e) {
            SpiderDebug.log(e);
            return Result.error("解析播放地址失败");
        }
    }

    private String unescape(String value) {
        if (value == null) return "";
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '%' && i + 5 < value.length() && (value.charAt(i + 1) == 'u' || value.charAt(i + 1) == 'U')) {
                try {
                    builder.append((char) Integer.parseInt(value.substring(i + 2, i + 6), 16));
                    i += 5;
                    continue;
                } catch (Exception ignored) {
                }
            } else if (c == '%' && i + 2 < value.length()) {
                try {
                    builder.append((char) Integer.parseInt(value.substring(i + 1, i + 3), 16));
                    i += 2;
                    continue;
                } catch (Exception ignored) {
                }
            }
            builder.append(c);
        }
        return builder.toString();
    }
}
